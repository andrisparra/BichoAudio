#include <jni.h>
#include <android/log.h>
#include <linux/usbdevice_fs.h>
#include <sys/ioctl.h>
#include <algorithm>
#include <atomic>
#include <cerrno>
#include <cstdint>
#include <cstring>
#include <initializer_list>
#include <thread>
#include <vector>

#define TAG "FidelidacUsb"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

namespace {

constexpr int kPacketsPerUrb = 8;       // 8 microframes = 1 ms
constexpr int kUrbs = 8;                // 8 ms en vuelo
constexpr int kBytesPerFrame = 4;       // 16 bits x 2 canales
constexpr int kMaxFramesPerMicro = 13;  // hasta 96 kHz

struct UrbBuf {
    std::vector<uint8_t> mem;    // usbdevfs_urb + descriptores de paquetes
    std::vector<uint8_t> audio;  // datos de los paquetes del URB
    usbdevfs_urb* urb() { return reinterpret_cast<usbdevfs_urb*>(mem.data()); }
};

struct UsbOut {
    int fd = -1;
    int ep = 0;
    int rate = 48000;
    std::vector<uint8_t> ring;
    size_t cap = 0;
    std::atomic<uint64_t> wpos{0};
    std::atomic<uint64_t> rpos{0};
    std::atomic<bool> flushPending{false};
    std::atomic<bool> paused{false};
    std::atomic<bool> running{false};
    std::thread th;
    uint64_t micro = 0;
};

UsbOut gUsb;

// Frames del microframe k. El promedio es exacto: rate / 8000 (44.1 kHz alterna 5 y 6 frames)
int framesFor(uint64_t k, int rate) {
    return static_cast<int>((static_cast<uint64_t>(rate) * (k + 1)) / 8000 -
                            (static_cast<uint64_t>(rate) * k) / 8000);
}

// Copia bytes del búfer circular; si faltan, rellena con silencio
void leerRing(uint8_t* dst, size_t bytes) {
    const uint64_t r = gUsb.rpos.load(std::memory_order_relaxed);
    const uint64_t w = gUsb.wpos.load(std::memory_order_acquire);
    const size_t n = std::min(static_cast<size_t>(w - r), bytes);
    const size_t idx = static_cast<size_t>(r % gUsb.cap);
    const size_t first = std::min(n, gUsb.cap - idx);
    std::memcpy(dst, gUsb.ring.data() + idx, first);
    std::memcpy(dst + first, gUsb.ring.data(), n - first);
    if (n < bytes) std::memset(dst + n, 0, bytes - n);
    gUsb.rpos.store(r + n, std::memory_order_release);
}

bool llenarYEnviar(UrbBuf& b) {
    if (gUsb.flushPending.exchange(false)) {
        gUsb.rpos.store(gUsb.wpos.load(std::memory_order_acquire), std::memory_order_release);
    }
    usbdevfs_urb* u = b.urb();
    size_t off = 0;
    for (int i = 0; i < kPacketsPerUrb; ++i) {
        const int frames = framesFor(gUsb.micro++, gUsb.rate);
        const size_t bytes = static_cast<size_t>(frames) * kBytesPerFrame;
        if (gUsb.paused.load()) {
            std::memset(b.audio.data() + off, 0, bytes);  // en pausa: silencio, sin consumir el búfer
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
    return ioctl(gUsb.fd, USBDEVFS_SUBMITURB, u) == 0;
}

void bucle() {
    std::vector<UrbBuf> bufs(kUrbs);
    for (auto& b : bufs) {
        b.mem.assign(sizeof(usbdevfs_urb) + kPacketsPerUrb * sizeof(usbdevfs_iso_packet_desc), 0);
        b.audio.assign(kPacketsPerUrb * kMaxFramesPerMicro * kBytesPerFrame, 0);
    }
    int enVuelo = 0;
    for (auto& b : bufs) {
        if (llenarYEnviar(b)) ++enVuelo;
        else LOGE("SUBMITURB falló: %s", strerror(errno));
    }
    while (enVuelo > 0) {
        usbdevfs_urb* hecho = nullptr;
        if (ioctl(gUsb.fd, USBDEVFS_REAPURB, &hecho) != 0) {
            LOGE("REAPURB falló: %s", strerror(errno));
            break;
        }
        --enVuelo;
        UrbBuf* b = static_cast<UrbBuf*>(hecho->usercontext);
        if (hecho->status != 0) LOGE("estado URB %d", hecho->status);
        if (gUsb.running.load() && llenarYEnviar(*b)) ++enVuelo;
    }
    LOGI("flujo USB detenido");
}

// Pide al DAC la frecuencia del archivo en sus dos relojes programables (IDs 9 y 12)
bool fijarReloj(int fd, int rate) {
    bool alguno = false;
    for (int clockId : {9, 12}) {
        uint8_t data[4] = {
            static_cast<uint8_t>(rate & 0xFF),
            static_cast<uint8_t>((rate >> 8) & 0xFF),
            static_cast<uint8_t>((rate >> 16) & 0xFF),
            static_cast<uint8_t>((rate >> 24) & 0xFF),
        };
        usbdevfs_ctrltransfer ct{};
        ct.bRequestType = 0x21;  // host -> dispositivo, clase, interfaz
        ct.bRequest = 0x01;      // SET_CUR
        ct.wValue = 0x0100;      // CS_SAMPLING_FREQ_CONTROL
        ct.wIndex = static_cast<__u16>((clockId << 8) | 0);
        ct.wLength = 4;
        ct.timeout = 1000;
        ct.data = data;
        const int r = ioctl(fd, USBDEVFS_CONTROL, &ct);
        LOGI("reloj %d a %d Hz: %s", clockId, rate, r >= 0 ? "ok" : strerror(errno));
        if (r >= 0) alguno = true;
    }
    return alguno;
}

}  // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_parraanimation_parraamp_NativeEngine_usbOpen(JNIEnv*, jobject, jint fd, jint endpoint, jint rate) {
    if (gUsb.running.load()) return JNI_FALSE;
    gUsb.fd = fd;
    gUsb.ep = endpoint;
    gUsb.rate = rate;
    gUsb.cap = static_cast<size_t>(rate) * kBytesPerFrame * 2;  // 2 segundos
    gUsb.ring.assign(gUsb.cap, 0);
    gUsb.wpos.store(0);
    gUsb.rpos.store(0);
    gUsb.flushPending.store(false);
    gUsb.paused.store(false);
    gUsb.micro = 0;
    if (!fijarReloj(fd, rate)) LOGE("no se pudo fijar el reloj a %d Hz", rate);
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

}  // extern "C"
