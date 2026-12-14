#include <jni.h>
#include <android/log.h>
#include <linux/usbdevice_fs.h>
#include <sys/ioctl.h>
#include <algorithm>
#include <atomic>
#include <cerrno>
#include <chrono>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <initializer_list>
#include <mutex>
#include <string>
#include <thread>
#include <vector>
#include <sys/resource.h>
#include <sys/syscall.h>
#include <unistd.h>

#define TAG "FidelidacUsb"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

namespace {

constexpr int kPacketsPerUrb = 8;       // 8 microframes = 1 ms
constexpr int kUrbs = 32;               // 32 ms en cola: tolera atrasos del sistema                // 8 ms en vuelo
constexpr int kBytesPerFrame = 4;       // 16 bits x 2 canales
constexpr int kMaxFramesPerMicro = 64;  // hasta 512 kHz (176.4 kHz necesita 23)

struct UrbBuf {
    std::vector<uint8_t> mem;
    std::vector<uint8_t> audio;
    usbdevfs_urb* urb() { return reinterpret_cast<usbdevfs_urb*>(mem.data()); }
};

struct UsbOut {
    int fd = -1;
    int ep = 0;
    int rate = 48000;
    int intf = 1;
    int alt = 1;
    std::vector<uint8_t> ring;
    size_t cap = 0;
    std::atomic<uint64_t> wpos{0};
    std::atomic<uint64_t> rpos{0};
    std::atomic<bool> flushPending{false};
    std::atomic<bool> paused{false};
    std::atomic<bool> running{false};
    std::atomic<bool> relojOk{false};
    std::atomic<bool> necesitaAlt{false};
    std::atomic<uint64_t> subcargas{0};
    std::atomic<uint64_t> enviados{0};
    std::atomic<uint64_t> recibidos{0};
    std::atomic<uint64_t> reselecciones{0};
    std::thread th;
    uint64_t micro = 0;
    std::vector<UrbBuf> bufs;
    std::vector<bool> inflight;
};

UsbOut gUsb;
int gRelojRate = 0;  // frecuencia que el DAC tiene configurada ahora
std::string gRelojInfo;  // resultado de los relojes del DAC
std::mutex gErrMu;
std::string gError;

void setError(const std::string& s) {
    {
        std::lock_guard<std::mutex> lk(gErrMu);
        gError = s;
    }
    LOGE("%s", s.c_str());
}

int framesFor(uint64_t k, int rate) {
    return static_cast<int>((static_cast<uint64_t>(rate) * (k + 1)) / 8000 -
                            (static_cast<uint64_t>(rate) * k) / 8000);
}

void leerRing(uint8_t* dst, size_t bytes) {
    const uint64_t r = gUsb.rpos.load(std::memory_order_relaxed);
    const uint64_t w = gUsb.wpos.load(std::memory_order_acquire);
    const size_t n = std::min(static_cast<size_t>(w - r), bytes);
    const size_t idx = static_cast<size_t>(r % gUsb.cap);
    const size_t first = std::min(n, gUsb.cap - idx);
    std::memcpy(dst, gUsb.ring.data() + idx, first);
    std::memcpy(dst + first, gUsb.ring.data(), n - first);
    if (n < bytes) {
        std::memset(dst + n, 0, bytes - n);
        gUsb.subcargas++;  // el audio no llegó a tiempo: se rellenó con silencio
    }
    gUsb.rpos.store(r + n, std::memory_order_release);
}

bool llenarYEnviar(size_t idx) {
    UrbBuf& b = gUsb.bufs[idx];
    if (gUsb.flushPending.exchange(false)) {
        gUsb.rpos.store(gUsb.wpos.load(std::memory_order_acquire), std::memory_order_release);
    }
    usbdevfs_urb* u = b.urb();
    size_t off = 0;
    for (int i = 0; i < kPacketsPerUrb; ++i) {
        const int frames = framesFor(gUsb.micro++, gUsb.rate);
        const size_t bytes = static_cast<size_t>(frames) * kBytesPerFrame;
        if (gUsb.paused.load()) {
            std::memset(b.audio.data() + off, 0, bytes);
        } else {
            leerRing(b.audio.data() + off, bytes);
        }
        u->iso_frame_desc[i].length = static_cast<unsigned int>(bytes);
        u->iso_frame_desc[i].actual_length = 0;
        u->iso_frame_desc[i].status = 0;
        off += bytes;
    }
    u->type = USBDEVFS_URB_TYPE_ISO;
    u->endpoint = static_cast<unsigned char>(gUsb.ep);
    u->flags = USBDEVFS_URB_ISO_ASAP;
    u->buffer = b.audio.data();
    u->buffer_length = static_cast<int>(off);
    u->number_of_packets = kPacketsPerUrb;
    u->usercontext = &b;
    if (ioctl(gUsb.fd, USBDEVFS_SUBMITURB, u) != 0) {
        const int err = errno;
        if (err == ENOENT) gUsb.necesitaAlt.store(true);
        if (err == ENODEV) {  // el DAC ya no está conectado
            gUsb.running.store(false);
            gRelojRate = 0;
        }
        setError(std::string("SUBMITURB: ") + strerror(err));
        return false;
    }
    gUsb.enviados++;
    return true;
}

bool fijarReloj(int fd, int rate) {
    bool alguno = false;
    gRelojInfo.clear();
    for (int clockId : {9, 12}) {
        uint8_t data[4] = {
            static_cast<uint8_t>(rate & 0xFF),
            static_cast<uint8_t>((rate >> 8) & 0xFF),
            static_cast<uint8_t>((rate >> 16) & 0xFF),
            static_cast<uint8_t>((rate >> 24) & 0xFF),
        };
        usbdevfs_ctrltransfer ct{};
        ct.bRequestType = 0x21;
        ct.bRequest = 0x01;
        ct.wValue = 0x0100;
        ct.wIndex = static_cast<__u16>((clockId << 8) | 0);
        ct.wLength = 4;
        ct.timeout = 1000;
        ct.data = data;
        const int r = ioctl(fd, USBDEVFS_CONTROL, &ct);
        LOGI("reloj %d a %d Hz: %s", clockId, rate, r >= 0 ? "ok" : strerror(errno));
        if (r >= 0) alguno = true;
        gRelojInfo += std::to_string(clockId) + (r >= 0 ? ":ok " : ":error ");
    }
    return alguno;
}

// Vuelve a seleccionar la configuración del DAC (sin tocar el búfer de audio)
void reseleccionar() {
    usbdevfs_setinterface si{};
    si.interface = static_cast<unsigned int>(gUsb.intf);
    si.altsetting = static_cast<unsigned int>(gUsb.alt);
    const int r = ioctl(gUsb.fd, USBDEVFS_SETINTERFACE, &si);
    gUsb.reselecciones++;
    if (r != 0) setError(std::string("SETINTERFACE: ") + strerror(errno));
}

// Cancela lo que quedó en vuelo y espera a que el kernel lo devuelva
void descartarTodos() {
    for (size_t i = 0; i < gUsb.bufs.size(); ++i) {
        if (gUsb.inflight[i]) ioctl(gUsb.fd, USBDEVFS_DISCARDURB, gUsb.bufs[i].urb());
    }
    for (int intento = 0; intento < 300; ++intento) {
        bool quedan = false;
        for (size_t i = 0; i < gUsb.bufs.size(); ++i) quedan = quedan || gUsb.inflight[i];
        if (!quedan) break;
        usbdevfs_urb* h = nullptr;
        if (ioctl(gUsb.fd, USBDEVFS_REAPURBNDELAY, &h) == 0) {
            const size_t idx = static_cast<size_t>(static_cast<UrbBuf*>(h->usercontext) - gUsb.bufs.data());
            gUsb.inflight[idx] = false;
            gUsb.recibidos++;
        } else {
            std::this_thread::sleep_for(std::chrono::milliseconds(1));
        }
    }
}

void bucle() {
    // Prioridad alta para el hilo que envía el audio, así otras apps no lo retrasan
    const int tid = static_cast<int>(syscall(SYS_gettid));
    if (setpriority(PRIO_PROCESS, tid, -19) != 0) LOGE("prioridad alta no concedida: %s", strerror(errno));
    else LOGI("prioridad alta concedida");
    int enVuelo = 0;
    int espera = 0;
    // Llenar 300 ms de audio antes de empezar (como máximo 1 s de espera)
    const uint64_t minimo = static_cast<uint64_t>(gUsb.rate) * kBytesPerFrame;  // 1 segundo
    for (int e = 0; e < 1500 && gUsb.running.load(); ++e) {
        if (gUsb.wpos.load() - gUsb.rpos.load() >= minimo) break;
        std::this_thread::sleep_for(std::chrono::milliseconds(1));
    }
    while (gUsb.running.load()) {
        if (enVuelo == 0) {
            if (gUsb.necesitaAlt.exchange(false)) {
                reseleccionar();
            } else if (gRelojRate != gUsb.rate) {
                if (fijarReloj(gUsb.fd, gUsb.rate)) {
                    gRelojRate = gUsb.rate;
                    reseleccionar();  // el DAC necesita su configuración de nuevo tras cambiar el reloj
                    std::this_thread::sleep_for(std::chrono::milliseconds(300));  // el DAC necesita tiempo tras cambiar de frecuencia
                } else {
                    std::this_thread::sleep_for(std::chrono::milliseconds(100));
                }
            }
            for (size_t i = 0; i < gUsb.bufs.size(); ++i) {
                if (llenarYEnviar(i)) {
                    gUsb.inflight[i] = true;
                    ++enVuelo;
                }
            }
            if (enVuelo == 0) {
                std::this_thread::sleep_for(std::chrono::milliseconds(10));
                continue;
            }
        }
        usbdevfs_urb* hecho = nullptr;
        if (ioctl(gUsb.fd, USBDEVFS_REAPURBNDELAY, &hecho) != 0) {
            if (errno == EAGAIN) {
                if (++espera > 5000) {
                    setError("sin respuesta del DAC durante 1 segundo");
                    descartarTodos();
                    enVuelo = 0;
                    espera = 0;
                    continue;
                }
                std::this_thread::sleep_for(std::chrono::microseconds(200));
                continue;
            }
            setError(std::string("REAPURB: ") + strerror(errno));
            break;
        }
        espera = 0;
        const size_t idx = static_cast<size_t>(static_cast<UrbBuf*>(hecho->usercontext) - gUsb.bufs.data());
        gUsb.inflight[idx] = false;
        --enVuelo;
        gUsb.recibidos++;
        if (hecho->status != 0) setError("estado URB " + std::to_string(hecho->status));
        if (gUsb.running.load() && llenarYEnviar(idx)) {
            gUsb.inflight[idx] = true;
            ++enVuelo;
        }
    }
    descartarTodos();
    gUsb.running.store(false);
    LOGI("flujo USB detenido");
}

}  // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_parraanimation_parraamp_NativeEngine_usbOpen(JNIEnv*, jobject, jint fd, jint endpoint, jint rate,
                                                      jint intf, jint alt) {
    if (gUsb.running.load()) return JNI_FALSE;
    if (gUsb.th.joinable()) gUsb.th.join();
    gUsb.fd = fd;
    gUsb.ep = endpoint;
    gUsb.rate = rate;
    gUsb.intf = intf;
    gUsb.alt = alt;
    gUsb.cap = static_cast<size_t>(rate) * kBytesPerFrame * 3;  // 3 segundos de margen
    gUsb.ring.assign(gUsb.cap, 0);
    gUsb.wpos.store(0);
    gUsb.rpos.store(0);
    gUsb.flushPending.store(false);
    gUsb.paused.store(true);  // empieza en pausa: solo suena al recibir play
    gUsb.relojOk.store(false);
    gUsb.necesitaAlt.store(false);
    gUsb.micro = 0;
    gUsb.enviados.store(0);
    gUsb.recibidos.store(0);
    gUsb.reselecciones.store(0);
    gUsb.subcargas.store(0);
    gUsb.bufs.assign(kUrbs, UrbBuf{});
    for (auto& b : gUsb.bufs) {
        b.mem.assign(sizeof(usbdevfs_urb) + kPacketsPerUrb * sizeof(usbdevfs_iso_packet_desc), 0);
        b.audio.assign(kPacketsPerUrb * kMaxFramesPerMicro * kBytesPerFrame, 0);
    }
    gUsb.inflight.assign(kUrbs, false);
    {
        std::lock_guard<std::mutex> lk(gErrMu);
        gError.clear();
    }
    // Fijar la frecuencia antes de empezar. Si el DAC no la acepta, no se usa USB para esta canción.
    if (gRelojRate != rate) {
        if (!fijarReloj(fd, rate)) {
            setError("el DAC no acepta " + std::to_string(rate) + " Hz en 16 bits");
            return JNI_FALSE;
        }
        gRelojRate = rate;
        usbdevfs_setinterface si{};
        si.interface = static_cast<unsigned int>(intf);
        si.altsetting = static_cast<unsigned int>(alt);
        ioctl(fd, USBDEVFS_SETINTERFACE, &si);
        std::this_thread::sleep_for(std::chrono::milliseconds(300));  // el DAC necesita tiempo tras cambiar de frecuencia
    }
    gUsb.running.store(true);
    gUsb.th = std::thread(bucle);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_parraanimation_parraamp_NativeEngine_usbClose(JNIEnv*, jobject) {
    gUsb.running.store(false);
    if (gUsb.th.joinable()) gUsb.th.join();
}

JNIEXPORT jint JNICALL
Java_com_parraanimation_parraamp_NativeEngine_usbWrite(JNIEnv* env, jobject, jbyteArray data, jint len) {
    if (!gUsb.running.load() || len <= 0) return 0;
    const uint64_t w = gUsb.wpos.load(std::memory_order_relaxed);
    const uint64_t r = gUsb.rpos.load(std::memory_order_acquire);
    const size_t libre = gUsb.cap - static_cast<size_t>(w - r);
    const size_t n = std::min(static_cast<size_t>(len), libre);
    if (n == 0) return 0;
    jbyte* src = env->GetByteArrayElements(data, nullptr);
    if (!src) return 0;
    const size_t idx = static_cast<size_t>(w % gUsb.cap);
    const size_t first = std::min(n, gUsb.cap - idx);
    std::memcpy(gUsb.ring.data() + idx, src, first);
    std::memcpy(gUsb.ring.data(), src + first, n - first);
    env->ReleaseByteArrayElements(data, src, JNI_ABORT);
    gUsb.wpos.store(w + n, std::memory_order_release);
    return static_cast<jint>(n);
}

JNIEXPORT jint JNICALL
Java_com_parraanimation_parraamp_NativeEngine_usbFree(JNIEnv*, jobject) {
    if (!gUsb.running.load()) return 0;
    const uint64_t w = gUsb.wpos.load(std::memory_order_relaxed);
    const uint64_t r = gUsb.rpos.load(std::memory_order_acquire);
    return static_cast<jint>(gUsb.cap - static_cast<size_t>(w - r));
}

JNIEXPORT jint JNICALL
Java_com_parraanimation_parraamp_NativeEngine_usbPending(JNIEnv*, jobject) {
    const uint64_t w = gUsb.wpos.load(std::memory_order_acquire);
    const uint64_t r = gUsb.rpos.load(std::memory_order_acquire);
    return static_cast<jint>(w - r);
}

JNIEXPORT void JNICALL
Java_com_parraanimation_parraamp_NativeEngine_usbFlush(JNIEnv*, jobject) {
    gUsb.flushPending.store(true);
}

JNIEXPORT void JNICALL
Java_com_parraanimation_parraamp_NativeEngine_usbPause(JNIEnv*, jobject, jboolean paused) {
    gUsb.paused.store(paused == JNI_TRUE);
}

JNIEXPORT jboolean JNICALL
Java_com_parraanimation_parraamp_NativeEngine_usbActive(JNIEnv*, jobject) {
    return gUsb.running.load() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_parraanimation_parraamp_NativeEngine_usbStatus(JNIEnv* env, jobject) {
    std::string err;
    {
        std::lock_guard<std::mutex> lk(gErrMu);
        err = gError;
    }
    const uint64_t w = gUsb.wpos.load();
    const uint64_t r = gUsb.rpos.load();
    char buf[512];
    std::snprintf(buf, sizeof(buf),
                  "activo=%d enviados=%llu recibidos=%llu reselecciones=%llu subcargas=%llu reloj=[%s] cola=%llu de %llu pausa=%d error=%s",
                  gUsb.running.load() ? 1 : 0,
                  static_cast<unsigned long long>(gUsb.enviados.load()),
                  static_cast<unsigned long long>(gUsb.recibidos.load()),
                  static_cast<unsigned long long>(gUsb.reselecciones.load()),
                  static_cast<unsigned long long>(gUsb.subcargas.load()),
                  gRelojInfo.c_str(),
                  static_cast<unsigned long long>(w - r),
                  static_cast<unsigned long long>(gUsb.cap),
                  gUsb.paused.load() ? 1 : 0,
                  err.empty() ? "ninguno" : err.c_str());
    return env->NewStringUTF(buf);
}

JNIEXPORT jlong JNICALL
Java_com_parraanimation_parraamp_NativeEngine_usbFrames(JNIEnv*, jobject) {
    return static_cast<jlong>(gUsb.rpos.load() / kBytesPerFrame);
}

}  // extern "C"
