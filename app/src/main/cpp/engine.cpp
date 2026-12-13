#include <jni.h>
#include <aaudio/AAudio.h>
#include <android/log.h>
#include <atomic>
#include <cstdint>
#include <cstring>
#include <fstream>
#include <vector>

#define LOG_TAG "FidelidacEngine"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

struct Engine {
    std::vector<int16_t> pcm;          // muestras intercaladas
    int32_t sampleRate = 44100;
    int32_t channels = 2;
    std::atomic<int64_t> framePos{0};  // posición actual en frames
    std::atomic<bool> playing{false};
    AAudioStream* stream = nullptr;
};

static uint32_t rd32(const uint8_t* p) { return p[0] | (p[1] << 8) | (p[2] << 16) | (p[3] << 24); }
static uint16_t rd16(const uint8_t* p) { return p[0] | (p[1] << 8); }

// Lee un WAV PCM 16 bits. Devuelve false si el formato no es soportado.
static bool parseWav(const char* path, Engine* e) {
    std::ifstream f(path, std::ios::binary);
    if (!f) { LOGE("No se pudo abrir %s", path); return false; }
    std::vector<uint8_t> buf((std::istreambuf_iterator<char>(f)), std::istreambuf_iterator<char>());
    if (buf.size() < 12 || std::memcmp(buf.data(), "RIFF", 4) != 0 ||
        std::memcmp(buf.data() + 8, "WAVE", 4) != 0) {
        LOGE("No es un WAV"); return false;
    }
    size_t pos = 12;
    bool haveFmt = false;
    while (pos + 8 <= buf.size()) {
        const uint8_t* id = buf.data() + pos;
        uint32_t size = rd32(buf.data() + pos + 4);
        size_t body = pos + 8;
        if (std::memcmp(id, "fmt ", 4) == 0) {
            uint16_t audioFmt = rd16(buf.data() + body);
            e->channels = rd16(buf.data() + body + 2);
            e->sampleRate = rd32(buf.data() + body + 4);
            uint16_t bits = rd16(buf.data() + body + 14);
            if (audioFmt != 1 || bits != 16) {
                LOGE("Solo PCM 16 bits (formato %d, %d bits)", audioFmt, bits);
                return false;
            }
            haveFmt = true;
        } else if (std::memcmp(id, "data", 4) == 0) {
            if (!haveFmt) return false;
            size_t avail = buf.size() - body;
            size_t n = size < avail ? size : avail;
            e->pcm.resize(n / 2);
            std::memcpy(e->pcm.data(), buf.data() + body, (n / 2) * 2);
            return true;
        }
        pos = body + size + (size & 1);  // los chunks van alineados a 2 bytes
    }
    return false;
}

// AAudio pide audio aquí. Llena el buffer con muestras del WAV o con silencio.
static aaudio_data_callback_result_t onData(AAudioStream*, void* userData, void* audioData, int32_t numFrames) {
    Engine* e = static_cast<Engine*>(userData);
    int16_t* out = static_cast<int16_t*>(audioData);
    const int32_t ch = e->channels;
    const int64_t total = static_cast<int64_t>(e->pcm.size()) / ch;
    int64_t pos = e->framePos.load();
    for (int32_t f = 0; f < numFrames; ++f) {
        if (!e->playing.load() || pos >= total) {
            for (int32_t c = 0; c < ch; ++c) out[f * ch + c] = 0;
            continue;
        }
        for (int32_t c = 0; c < ch; ++c) out[f * ch + c] = e->pcm[pos * ch + c];
        ++pos;
    }
    e->framePos.store(pos);
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_parraanimation_parraamp_NativeEngine_create(JNIEnv*, jobject) {
    return reinterpret_cast<jlong>(new Engine());
}

JNIEXPORT jboolean JNICALL
Java_com_parraanimation_parraamp_NativeEngine_load(JNIEnv* env, jobject, jlong handle, jstring jpath) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    const char* path = env->GetStringUTFChars(jpath, nullptr);
    bool ok = parseWav(path, e);
    env->ReleaseStringUTFChars(jpath, path);
    if (!ok) return JNI_FALSE;

    AAudioStreamBuilder* builder = nullptr;
    if (AAudio_createStreamBuilder(&builder) != AAUDIO_OK) return JNI_FALSE;
    AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setChannelCount(builder, e->channels);
    AAudioStreamBuilder_setSampleRate(builder, e->sampleRate);
    AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setDataCallback(builder, onData, e);
    aaudio_result_t r = AAudioStreamBuilder_openStream(builder, &e->stream);
    AAudioStreamBuilder_delete(builder);
    if (r != AAUDIO_OK) { LOGE("openStream: %s", AAudio_convertResultToText(r)); return JNI_FALSE; }
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_parraanimation_parraamp_NativeEngine_play(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    e->playing.store(true);
    if (e->stream) AAudioStream_requestStart(e->stream);
}

JNIEXPORT void JNICALL
Java_com_parraanimation_parraamp_NativeEngine_pause(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    e->playing.store(false);
    if (e->stream) AAudioStream_requestPause(e->stream);
}

JNIEXPORT void JNICALL
Java_com_parraanimation_parraamp_NativeEngine_stop(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    e->playing.store(false);
    e->framePos.store(0);
    if (e->stream) AAudioStream_requestPause(e->stream);
}

JNIEXPORT jlong JNICALL
Java_com_parraanimation_parraamp_NativeEngine_positionMs(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    return e->framePos.load() * 1000 / e->sampleRate;
}

JNIEXPORT void JNICALL
Java_com_parraanimation_parraamp_NativeEngine_release(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    if (e->stream) {
        AAudioStream_requestStop(e->stream);
        AAudioStream_close(e->stream);
    }
    delete e;
}

}  // extern "C"
