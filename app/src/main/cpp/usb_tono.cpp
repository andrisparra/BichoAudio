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

constexpr int kPaquetes = 8;                    // 8 paquetes por URB = 8 ms
constexpr int kFrames = 48;                     // 48 muestras por ms a 48 kHz
constexpr int kBytesPaquete = kFrames * 2 * 4;  // estéreo, 32 bits = 384 bytes
constexpr double kPi2 = 6.283185307179586;
constexpr unsigned char kEndpoint = 0x07;

struct Urb {
    std::vector<unsigned char> mem;
    std::vector<unsigned char> datos;
    usbdevfs_urb* u = nullptr;
};

void preparar(Urb& x) {
    const size_t cab = offsetof(usbdevfs_urb, iso_frame_desc);
    x.mem.assign(cab + kPaquetes * sizeof(usbdevfs_iso_packet_desc), 0);
    x.u = reinterpret_cast<usbdevfs_urb*>(x.mem.data());
    x.datos.assign(kPaquetes * kBytesPaquete, 0);
}

void llenar(Urb& x, double& fase, double paso) {
    auto* s = reinterpret_cast<int32_t*>(x.datos.data());
    for (int i = 0; i < kPaquetes * kFrames; ++i) {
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
        desc[k].length = kBytesPaquete;
        desc[k].actual_length = 0;
        desc[k].status = 0;
    }
    return ioctl(fd, USBDEVFS_SUBMITURB, u) == 0;
}

std::string tono(int fd, int segundos) {
    Urb a, b;
    preparar(a);
    preparar(b);
    double fase = 0.0;
    const double paso = kPi2 * 1000.0 / 48000.0;
    const int total = segundos * 1000 / 8;
    llenar(a, fase, paso);
    llenar(b, fase, paso);

    int enviadas = 0;
    int completadas = 0;
    int errores = 0;
    if (!enviar(fd, a)) return "no se pudo enviar (errno " + std::to_string(errno) + ")";
    enviadas++;
    if (total > 1) {
        if (!enviar(fd, b)) return "no se pudo enviar el segundo bloque (errno " + std::to_string(errno) + ")";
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
            llenar(*x, fase, paso);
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
Java_com_parraanimation_parraamp_NativeMotor_tonoUsb(JNIEnv* env, jobject, jint fd, jint segundos) {
    const std::string r = tono(fd, segundos);
    return env->NewStringUTF(r.c_str());
}
