#include <jni.h>
#include <linux/usbdevice_fs.h>
#include <sys/ioctl.h>
#include <algorithm>
#include <atomic>
#include <cerrno>
#include <chrono>
#include <cmath>
#include <cstddef>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <string>
#include <thread>
#include <vector>

namespace {

constexpr int kPaquetes = 8;     // 8 paquetes por URB
constexpr double kPi2 = 6.283185307179586;
constexpr unsigned char kEndpoint = 0x07;

struct Urb {
    std::vector<unsigned char> mem;
    std::vector<unsigned char> datos;
    usbdevfs_urb* u = nullptr;
    int bytesPaquete = 0;
};

void preparar(Urb& x, int frames) {
    const size_t cab = offsetof(usbdevfs_urb, iso_frame_desc);
    x.bytesPaquete = frames * 8 / kPaquetes;   // 1 ms repartido en 8 microcuadros
    x.mem.assign(cab + kPaquetes * sizeof(usbdevfs_iso_packet_desc), 0);
    x.u = reinterpret_cast<usbdevfs_urb*>(x.mem.data());
    x.datos.assign(kPaquetes * x.bytesPaquete, 0);
}

void llenar(Urb& x, int frames, double& fase, double paso) {
    auto* s = reinterpret_cast<int32_t*>(x.datos.data());
    for (int i = 0; i < frames; ++i) {
        const auto m = static_cast<int32_t>(0.2 * std::sin(fase) * 2147483647.0);
        s[i * 2] = m;
        s[i * 2 + 1] = m;
        fase += paso;
        if (fase > kPi2) fase -= kPi2;
    }
}

bool enviar(int fd, Urb& x, int inicioFrame = -1) {
    const size_t cab = offsetof(usbdevfs_urb, iso_frame_desc);
    usbdevfs_urb* u = x.u;
    std::memset(u, 0, cab);
    u->type = USBDEVFS_URB_TYPE_ISO;
    u->endpoint = kEndpoint;
    u->flags = inicioFrame < 0 ? USBDEVFS_URB_ISO_ASAP : 0;
    if (inicioFrame >= 0) u->start_frame = inicioFrame;
    u->buffer = x.datos.data();
    u->buffer_length = static_cast<int>(x.datos.size());
    u->number_of_packets = kPaquetes;
    u->usercontext = &x;
    auto* desc = reinterpret_cast<usbdevfs_iso_packet_desc*>(x.mem.data() + cab);
    for (int k = 0; k < kPaquetes; ++k) {
        desc[k].length = x.bytesPaquete;
        desc[k].actual_length = 0;
        desc[k].status = 0;
    }
    return ioctl(fd, USBDEVFS_SUBMITURB, u) == 0;
}

std::string error(const char* paso) {
    return std::string(paso) + " errno " + std::to_string(errno);
}

std::string configurar(int fd, int reloj, int tasa, int iface, int alt) {
    std::string r;
    usbdevfs_disconnect_claim c0{};
    c0.interface = 0;
    c0.flags = 0;
    if (ioctl(fd, USBDEVFS_DISCONNECT_CLAIM, &c0) < 0) {
        r += error("claim control") + " · ";
    } else {
        r += "claim control ok · ";
    }

    usbdevfs_disconnect_claim dc{};
    dc.interface = static_cast<unsigned int>(iface);
    dc.flags = 0;
    if (ioctl(fd, USBDEVFS_DISCONNECT_CLAIM, &dc) < 0) {
        r += error("claim") + " · ";
    } else {
        r += "claim ok · ";
    }

    unsigned char datos[4] = {
        static_cast<unsigned char>(tasa & 0xFF),
        static_cast<unsigned char>((tasa >> 8) & 0xFF),
        static_cast<unsigned char>((tasa >> 16) & 0xFF),
        static_cast<unsigned char>((tasa >> 24) & 0xFF),
    };
    usbdevfs_ctrltransfer ct{};
    ct.bRequestType = 0x21;
    ct.bRequest = 0x01;
    ct.wValue = 0x0100;
    ct.wIndex = static_cast<unsigned short>((reloj << 8) | 0);
    ct.wLength = 4;
    ct.timeout = 1000;
    ct.data = datos;
    if (ioctl(fd, USBDEVFS_CONTROL, &ct) < 0) {
        r += error("reloj") + " · ";
    } else {
        r += "reloj " + std::to_string(tasa) + " ok · ";
    }

    usbdevfs_setinterface si{};
    si.interface = static_cast<unsigned int>(iface);
    si.altsetting = static_cast<unsigned int>(alt);
    if (ioctl(fd, USBDEVFS_SETINTERFACE, &si) < 0) {
        r += error("configuración");
    } else {
        r += "configuración " + std::to_string(alt) + " ok";
    }
    return r;
}

std::string liberar(int fd, int iface) {
    std::string r;
    usbdevfs_setinterface si{};
    si.interface = static_cast<unsigned int>(iface);
    si.altsetting = 0;
    if (ioctl(fd, USBDEVFS_SETINTERFACE, &si) < 0) {
        r += error("liberar alt") + " · ";
    }
    unsigned int c = 0;
    ioctl(fd, USBDEVFS_RELEASEINTERFACE, &c);
    unsigned int i = static_cast<unsigned int>(iface);
    if (ioctl(fd, USBDEVFS_RELEASEINTERFACE, &i) < 0) {
        r += error("liberar");
    } else {
        r += "liberada";
    }
    return r;
}

std::string tono(int fd, int segundos, int tasa) {
    const int frames = tasa / 1000;
    Urb a, b;
    preparar(a, frames);
    preparar(b, frames);
    double fase = 0.0;
    const double paso = kPi2 * 1000.0 / tasa;
    const int total = segundos * 1000;

    llenar(a, frames, fase, paso);
    llenar(b, frames, fase, paso);

    int enviadas = 0;
    int completadas = 0;
    int errores = 0;
    if (!enviar(fd, a)) return error("envío");
    enviadas++;
    if (total > 1) {
        if (!enviar(fd, b)) return error("envío del segundo bloque");
        enviadas++;
    }
    while (completadas < total) {
        usbdevfs_urb* hecha = nullptr;
        if (ioctl(fd, USBDEVFS_REAPURB, &hecha) < 0) {
            errores++;
            break;
        }
        completadas++;
        if (hecha->status != 0) errores++;
        auto* x = static_cast<Urb*>(hecha->usercontext);
        if (enviadas < total) {
            llenar(*x, frames, fase, paso);
            if (!enviar(fd, *x)) {
                errores++;
                break;
            }
            enviadas++;
        }
    }
    return "bloques: " + std::to_string(completadas) + " · errores: " + std::to_string(errores);
}

// ---------- Motor de transmisión continua (Etapa 2a) ----------

struct Stream {
    int fd = -1;
    int frames = 96;
    std::vector<unsigned char> anillo;
    size_t cabeza = 0;
    size_t cola = 0;
    size_t usados = 0;
    std::mutex mu;
    std::thread hilo;
    std::atomic<bool> activo{false};
    std::atomic<long> bloques{0};
    std::atomic<long> silencios{0};
    std::atomic<long> errores{0};
    std::atomic<long> dCero{0};
    std::atomic<long> dUno{0};
    std::atomic<long> dOcho{0};
    std::atomic<long> dOtro{0};
    std::atomic<long> bytesReales{0};
    std::atomic<long> paqMalos{0};
    std::atomic<unsigned int> ultimoFrame{0};
    std::atomic<bool> hayUltimo{false};
    unsigned int primeros[6] = {0, 0, 0, 0, 0, 0};
    int nPrim = 0;
};

Stream gStream;

void llenarDesdeAnillo(Urb& x) {
    std::lock_guard<std::mutex> lk(gStream.mu);
    const size_t n = x.datos.size();
    const size_t leer = std::min(n, gStream.usados);
    for (size_t i = 0; i < leer; ++i) {
        x.datos[i] = gStream.anillo[gStream.cola];
        gStream.cola = (gStream.cola + 1) % gStream.anillo.size();
    }
    gStream.usados -= leer;
    for (size_t i = leer; i < n; ++i) x.datos[i] = 0;
    if (leer < n) gStream.silencios++;
}

std::string estadisticasFrames() {
    std::string r = "cuadros: d0=" + std::to_string(gStream.dCero.load()) +
        " d1=" + std::to_string(gStream.dUno.load()) +
        " d8=" + std::to_string(gStream.dOcho.load()) +
        " otro=" + std::to_string(gStream.dOtro.load()) +
        " · bytes reales=" + std::to_string(gStream.bytesReales.load()) +
        " · paquetes malos=" + std::to_string(gStream.paqMalos.load()) + " · primeros:";
    for (int k = 0; k < gStream.nPrim; ++k) {
        r += " " + std::to_string(gStream.primeros[k]);
    }
    return r;
}

void hiloStream() {
    Urb a, b;
    preparar(a, gStream.frames);
    preparar(b, gStream.frames);
    int enVuelo = 0;
    llenarDesdeAnillo(a);
    if (enviar(gStream.fd, a)) {
        enVuelo++;
    } else {
        gStream.errores++;
    }
    llenarDesdeAnillo(b);
    if (enviar(gStream.fd, b)) {
        enVuelo++;
    } else {
        gStream.errores++;
    }
    while (true) {
        usbdevfs_urb* hecha = nullptr;
        if (ioctl(gStream.fd, USBDEVFS_REAPURB, &hecha) < 0) break;
        enVuelo--;
        gStream.bloques++;
        if (hecha->status != 0) gStream.errores++;
        auto* x = static_cast<Urb*>(hecha->usercontext);

        const unsigned int f = static_cast<unsigned int>(hecha->start_frame);
        if (gStream.nPrim < 6) {
            gStream.primeros[gStream.nPrim++] = f;
        }
        if (gStream.hayUltimo) {
            const unsigned int d = f - gStream.ultimoFrame;
            if (d == 0) {
                gStream.dCero++;
            } else if (d == 1) {
                gStream.dUno++;
            } else if (d == 8) {
                gStream.dOcho++;
            } else {
                gStream.dOtro++;
            }
        }
        gStream.ultimoFrame = f;
        gStream.hayUltimo = true;

        auto* desc = reinterpret_cast<usbdevfs_iso_packet_desc*>(
            x->mem.data() + offsetof(usbdevfs_urb, iso_frame_desc));
        for (int k = 0; k < kPaquetes; ++k) {
            gStream.bytesReales += desc[k].actual_length;
            if (desc[k].status != 0) gStream.paqMalos++;
        }

        if (!gStream.activo) break;
        llenarDesdeAnillo(*x);
        if (enviar(gStream.fd, *x)) {
            enVuelo++;
        } else {
            gStream.errores++;
            break;
        }
    }
    while (enVuelo > 0) {
        usbdevfs_urb* hecha = nullptr;
        if (ioctl(gStream.fd, USBDEVFS_REAPURB, &hecha) < 0) break;
        enVuelo--;
    }
}

std::string iniciarStream(int fd, int tasa) {
    if (gStream.activo) return "ya estaba activo";
    gStream.fd = fd;
    gStream.frames = tasa / 1000;
    gStream.anillo.assign(static_cast<size_t>(tasa) * 8 * 4, 0);  // 4 segundos de búfer
    gStream.cabeza = 0;
    gStream.cola = 0;
    gStream.usados = 0;
    gStream.bloques = 0;
    gStream.silencios = 0;
    gStream.errores = 0;
    gStream.dCero = 0;
    gStream.dUno = 0;
    gStream.dOcho = 0;
    gStream.dOtro = 0;
    gStream.bytesReales = 0;
    gStream.paqMalos = 0;
    gStream.hayUltimo = false;
    gStream.nPrim = 0;
    gStream.activo = true;
    gStream.hilo = std::thread(hiloStream);
    return "stream iniciado";
}

int escribirStream(const unsigned char* p, int len) {
    std::lock_guard<std::mutex> lk(gStream.mu);
    const size_t libres = gStream.anillo.size() - gStream.usados;
    const size_t n = std::min(static_cast<size_t>(len), libres);
    for (size_t i = 0; i < n; ++i) {
        gStream.anillo[gStream.cabeza] = p[i];
        gStream.cabeza = (gStream.cabeza + 1) % gStream.anillo.size();
    }
    gStream.usados += n;
    return static_cast<int>(n);
}

int espacioStream() {
    std::lock_guard<std::mutex> lk(gStream.mu);
    return static_cast<int>(gStream.anillo.size() - gStream.usados);
}

std::string detenerStream() {
    if (!gStream.activo) return "no estaba activo";
    gStream.activo = false;
    if (gStream.hilo.joinable()) gStream.hilo.join();
    return "stream detenido · bloques " + std::to_string(gStream.bloques.load()) +
           " · silencios " + std::to_string(gStream.silencios.load()) +
           " · errores de paquete " + std::to_string(gStream.errores.load()) +
           " · " + estadisticasFrames();
}

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_parraanimation_parraamp_NativeMotor_configurarUsb(
        JNIEnv* env, jobject, jint fd, jint reloj, jint tasa, jint iface, jint alt) {
    const std::string r = configurar(fd, reloj, tasa, iface, alt);
    return env->NewStringUTF(r.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_parraanimation_parraamp_NativeMotor_liberarUsb(JNIEnv* env, jobject, jint fd, jint iface) {
    const std::string r = liberar(fd, iface);
    return env->NewStringUTF(r.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_parraanimation_parraamp_NativeMotor_tonoUsb(
        JNIEnv* env, jobject, jint fd, jint segundos, jint tasa) {
    const std::string r = tono(fd, segundos, tasa);
    return env->NewStringUTF(r.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_parraanimation_parraamp_NativeMotor_iniciarStream(JNIEnv* env, jobject, jint fd, jint tasa) {
    const std::string r = iniciarStream(fd, tasa);
    return env->NewStringUTF(r.c_str());
}

extern "C" JNIEXPORT jint JNICALL
Java_com_parraanimation_parraamp_NativeMotor_escribirStream(JNIEnv* env, jobject, jbyteArray datos, jint len) {
    jbyte* p = env->GetByteArrayElements(datos, nullptr);
    const int n = escribirStream(reinterpret_cast<const unsigned char*>(p), len);
    env->ReleaseByteArrayElements(datos, p, JNI_ABORT);
    return n;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_parraanimation_parraamp_NativeMotor_espacioStream(JNIEnv*, jobject) {
    return espacioStream();
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_parraanimation_parraamp_NativeMotor_detenerStream(JNIEnv* env, jobject) {
    const std::string r = detenerStream();
    return env->NewStringUTF(r.c_str());
}
