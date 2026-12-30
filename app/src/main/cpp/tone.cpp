#include <jni.h>
#include <android/log.h>
#include <linux/usbdevice_fs.h>
#include <sys/ioctl.h>
#include <atomic>
#include <cerrno>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <initializer_list>
#include <thread>
#include <vector>

#define TAG "BichoAudioTone"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

namespace {

constexpr int kRate = 48000;
constexpr int kFramesPerMicroframe = 6;                 // 48000 / 8000
constexpr int kBytesPerFrame = 4;                       // 16 bits x 2 canales
constexpr int kPacketBytes = kFramesPerMicroframe * kBytesPerFrame;  // 24
constexpr int kPacketsPerUrb = 8;                       // 8 microframes = 1 ms
constexpr int kUrbs = 8;                                // colchón de 8 ms
constexpr int kTonoHz = 1000;
constexpr double kPi = 3.14159265358979323846;

std::atomic<bool> gRunning{false};

struct Buf {
    std::vector<uint8_t> mem;    // usbdevfs_urb + descriptores de paquetes
    std::vector<uint8_t> audio;  // muestras de cada URB
    usbdevfs_urb* urb() { return reinterpret_cast<usbdevfs_urb*>(mem.data()); }
};

// Llena un URB con muestras de la onda senoidal
void llenar(uint8_t* out, uint64_t& n) {
    for (int f = 0; f < kPacketsPerUrb * kFramesPerMicroframe; ++f) {
        const double s = 8000.0 * std::sin(2.0 * kPi * kTonoHz * static_cast<double>(n) / kRate);
        const int16_t v = static_cast<int16_t>(std::lround(s));
        std::memcpy(out + f * kBytesPerFrame, &v, 2);
        std::memcpy(out + f * kBytesPerFrame + 2, &v, 2);
        ++n;
    }
}

bool enviar(int fd, Buf& b, int ep) {
    usbdevfs_urb* u = b.urb();
    u->type = USBDEVFS_URB_TYPE_ISO;
    u->endpoint = static_cast<unsigned char>(ep);
    u->flags = USBDEVFS_URB_ISO_ASAP;
    u->buffer = b.audio.data();
    u->buffer_length = static_cast<int>(b.audio.size());
    u->number_of_packets = kPacketsPerUrb;
    u->usercontext = &b;
    for (int i = 0; i < kPacketsPerUrb; ++i) {
        u->iso_frame_desc[i].length = kPacketBytes;
        u->iso_frame_desc[i].actual_length = 0;
        u->iso_frame_desc[i].status = 0;
    }
    return ioctl(fd, USBDEVFS_SUBMITURB, u) == 0;
}

void trabajar(int fd, int ep) {
    std::vector<Buf> bufs(kUrbs);
    for (auto& b : bufs) {
        b.mem.assign(sizeof(usbdevfs_urb) + kPacketsPerUrb * sizeof(usbdevfs_iso_packet_desc), 0);
        b.audio.assign(kPacketsPerUrb * kPacketBytes, 0);
    }
    const uint64_t total = static_cast<uint64_t>(kRate) * 3;  // 3 segundos
    uint64_t n = 0;
    int enVuelo = 0;
    for (auto& b : bufs) {
        llenar(b.audio.data(), n);
        if (enviar(fd, b, ep)) ++enVuelo;
        else LOGE("SUBMITURB falló: %s", strerror(errno));
    }
    while (enVuelo > 0) {
        usbdevfs_urb* hecho = nullptr;
        if (ioctl(fd, USBDEVFS_REAPURB, &hecho) != 0) {
            LOGE("REAPURB falló: %s", strerror(errno));
            break;
        }
        --enVuelo;
        Buf* b = static_cast<Buf*>(hecho->usercontext);
        if (hecho->status != 0) LOGE("estado del URB: %d", hecho->status);
        if (gRunning.load() && n < total) {
            llenar(b->audio.data(), n);
            if (enviar(fd, *b, ep)) ++enVuelo;
        }
    }
    gRunning.store(false);
    LOGI("tono terminado, %llu muestras", static_cast<unsigned long long>(n));
}

}  // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_startTone(JNIEnv*, jobject, jint fd, jint endpoint, jint maxPacket) {
    if (gRunning.load()) return JNI_FALSE;
    LOGI("inicio: punto 0x%02X, paquete máx %d", endpoint, maxPacket);

    // Fijar 48 kHz en uno de los dos relojes programables del DAC (IDs 9 y 12)
    bool reloj = false;
    for (int clockId : {9, 12}) {
        uint8_t data[4] = {0x80, 0xBB, 0x00, 0x00};  // 48000 Hz, little endian
        usbdevfs_ctrltransfer ct{};
        ct.bRequestType = 0x21;  // host -> dispositivo, clase, interfaz
        ct.bRequest = 0x01;      // SET_CUR
        ct.wValue = 0x0100;      // CS_SAMPLING_FREQ_CONTROL
        ct.wIndex = static_cast<__u16>((clockId << 8) | 0);
        ct.wLength = 4;
        ct.timeout = 1000;
        ct.data = data;
        const int r = ioctl(fd, USBDEVFS_CONTROL, &ct);
        LOGI("reloj %d a 48000 Hz: %s", clockId, r >= 0 ? "ok" : strerror(errno));
        if (r >= 0) reloj = true;  // ajustar ambos relojes, igual que la música
    }
    if (!reloj) LOGE("no se pudo fijar 48 kHz, se intenta de todos modos");

    gRunning.store(true);
    std::thread(trabajar, static_cast<int>(fd), static_cast<int>(endpoint)).detach();
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_stopTone(JNIEnv*, jobject) {
    gRunning.store(false);
}

}  // extern "C"
