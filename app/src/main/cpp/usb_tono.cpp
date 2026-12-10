#include <jni.h>
#include <linux/usbdevice_fs.h>
#include <sys/ioctl.h>
#include <cerrno>
#include <cmath>
#include <cstddef>
#include <cstdint>
#include <cstring>
#include <string>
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
    x.bytesPaquete = frames * 2 * 4;   // estéreo, 32 bits
    x.mem.assign(cab + kPaquetes * sizeof(usbdevfs_iso_packet_desc), 0);
    x.u = reinterpret_cast<usbdevfs_urb*>(x.mem.data());
    x.datos.assign(kPaquetes * x.bytesPaquete, 0);
}

void llenar(Urb& x, int frames, double& fase, double paso) {
    auto* s = reinterpret_cast<int32_t*>(x.datos.data());
    for (int i = 0; i < kPaquetes * frames; ++i) {
        const auto m = static_cast<int32_t>(0.2 * std::sin(fase) * 2147483647.0);
        s[i * 2] = m;
        s[i * 2 + 1] = m;
        fase += paso;
        if (fase > kPi2) fase -= kPi2;
    }
}

bool enviar(int fd, Urb& x) {
    const size_t cab = offsetof(usbdevfs_urb, iso_frame_desc);
    usbdevfs_urb* u = x.u;
    std::memset(u, 0, cab);
    u->type = USBDEVFS_URB_TYPE_ISO;
    u->endpoint = kEndpoint;
    u->flags = USBDEVFS_URB_ISO_ASAP;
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
    const int n = ioctl(fd, USBDEVFS_CONTROL, &ct);
    if (n < 0) {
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
    const int frames = tasa / 1000;              // muestras por milisegundo
    Urb a, b;
    preparar(a, frames);
    preparar(b, frames);
    double fase = 0.0;
    const double paso = kPi2 * 1000.0 / tasa;
    const int total = segundos * 1000 / kPaquetes;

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
