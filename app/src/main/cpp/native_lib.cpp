#include <aaudio/AAudio.h>
#include <aaudio/AAudioTesting.h>
#include <jni.h>
#include <chrono>
#include <cmath>
#include <cstdint>
#include <string>
#include <thread>

namespace {

constexpr float kTwoPi = 6.283185307f;

struct Tono {
    float fase = 0.0f;
    float paso = 0.0f;
    int canales = 2;
    bool enteros = false;
};

aaudio_data_callback_result_t alDatos(AAudioStream*, void* usuario, void* audio, int32_t frames) {
    auto* t = static_cast<Tono*>(usuario);
    for (int32_t i = 0; i < frames; ++i) {
        const float muestra = 0.2f * std::sin(t->fase);
        for (int c = 0; c < t->canales; ++c) {
            const int32_t idx = i * t->canales + c;
            if (t->enteros) {
                static_cast<int32_t*>(audio)[idx] = static_cast<int32_t>(muestra * 2147483647.0f);
            } else {
                static_cast<float*>(audio)[idx] = muestra;
            }
        }
        t->fase += t->paso;
        if (t->fase > kTwoPi) t->fase -= kTwoPi;
    }
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

std::string probar(int32_t tasaPedida, bool exclusivo) {
    AAudioStreamBuilder* b = nullptr;
    if (AAudio_createStreamBuilder(&b) != AAUDIO_OK) {
        return "no se creó el constructor";
    }
    AAudioStreamBuilder_setDirection(b, AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setSharingMode(
        b, exclusivo ? AAUDIO_SHARING_MODE_EXCLUSIVE : AAUDIO_SHARING_MODE_SHARED);
    AAudioStreamBuilder_setPerformanceMode(
        b, exclusivo ? AAUDIO_PERFORMANCE_MODE_LOW_LATENCY : AAUDIO_PERFORMANCE_MODE_NONE);
    AAudioStreamBuilder_setSampleRate(b, tasaPedida);
    AAudioStreamBuilder_setChannelCount(b, 2);
    AAudioStreamBuilder_setFormat(b, exclusivo ? AAUDIO_FORMAT_PCM_I32 : AAUDIO_FORMAT_PCM_FLOAT);

    Tono tono;
    AAudioStreamBuilder_setDataCallback(b, alDatos, &tono);

    AAudioStream* s = nullptr;
    const aaudio_result_t r = AAudioStreamBuilder_openStream(b, &s);
    AAudioStreamBuilder_delete(b);
    if (r != AAUDIO_OK) {
        return std::string("no abrió (") + AAudio_convertResultToText(r) + ")";
    }

    const int32_t tasa = AAudioStream_getSampleRate(s);
    const bool enExclusivo = AAudioStream_getSharingMode(s) == AAUDIO_SHARING_MODE_EXCLUSIVE;
    const bool mmap = AAudioStream_isMMapUsed(s);
    const bool enteros = AAudioStream_getFormat(s) == AAUDIO_FORMAT_PCM_I32;
    tono.canales = AAudioStream_getChannelCount(s);
    tono.enteros = enteros;
    tono.paso = kTwoPi * 1000.0f / static_cast<float>(tasa);

    AAudioStream_requestStart(s);
    std::this_thread::sleep_for(std::chrono::seconds(2));
    AAudioStream_requestStop(s);
    AAudioStream_close(s);

    return "pedido " + std::to_string(tasaPedida) + " Hz, obtenido " + std::to_string(tasa) +
           " Hz, " + (enExclusivo ? "modo exclusivo" : "modo compartido") +
           (mmap ? ", ruta MMAP" : ", ruta normal") +
           (enteros ? ", 32 bits enteros" : ", float");
}

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_parraanimation_parraamp_NativeMotor_versionNativa(JNIEnv* env, jobject) {
    return env->NewStringUTF("motor nativo 1.0");
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_parraanimation_parraamp_NativeMotor_probarSalida(JNIEnv* env, jobject, jint tasa) {
    std::string resultado = probar(tasa, true);
    if (resultado.rfind("no abrió", 0) == 0) {
        resultado += " · reintento compartido: " + probar(tasa, false);
    }
    return env->NewStringUTF(resultado.c_str());
}
