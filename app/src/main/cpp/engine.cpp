#include <jni.h>
#include <aaudio/AAudio.h>
#include <android/log.h>
#include <media/NdkMediaCodec.h>
#include <media/NdkMediaExtractor.h>
#include <media/NdkMediaFormat.h>
#include <algorithm>
#include <atomic>
#include <cstdint>
#include <cstring>
#include <fstream>
#include <iterator>
#include <string>
#include <vector>

#define LOG_TAG "BichoAudioEngine"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

struct Engine {
    // Modo archivo (prueba y reproducción directa)
    std::vector<int16_t> pcm;
    int32_t sampleRate = 44100;
    int32_t channels = 2;
    std::atomic<int64_t> framePos{0};
    std::atomic<bool> playing{false};
    AAudioStream* stream = nullptr;

    // Modo puente: recibe audio en tiempo real desde Media3 por un búfer circular
    bool ringMode = false;
    bool ringFloat = false;
    int bytesPerSample = 2;
    std::vector<uint8_t> ring;
    size_t ringCap = 0;
    std::atomic<uint64_t> wpos{0};
    std::atomic<uint64_t> rpos{0};
    std::atomic<float> volume{1.0f};
    std::atomic<bool> flushPending{false};
    std::atomic<bool> exclusiveOk{false};
};

static uint32_t rd32(const uint8_t* p) { return p[0] | (p[1] << 8) | (p[2] << 16) | (p[3] << 24); }
static uint16_t rd16(const uint8_t* p) { return p[0] | (p[1] << 8); }

// Lee un WAV PCM 16 bits directamente.
static bool parseWav(const char* path, Engine* e) {
    std::ifstream f(path, std::ios::binary);
    if (!f) return false;
    std::vector<uint8_t> buf((std::istreambuf_iterator<char>(f)), std::istreambuf_iterator<char>());
    if (buf.size() < 12 || std::memcmp(buf.data(), "RIFF", 4) != 0 ||
        std::memcmp(buf.data() + 8, "WAVE", 4) != 0) {
        return false;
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
            if (audioFmt != 1 || bits != 16) return false;
            haveFmt = true;
        } else if (std::memcmp(id, "data", 4) == 0) {
            if (!haveFmt) return false;
            size_t avail = buf.size() - body;
            size_t n = size < avail ? size : avail;
            e->pcm.resize(n / 2);
            std::memcpy(e->pcm.data(), buf.data() + body, (n / 2) * 2);
            return true;
        }
        pos = body + size + (size & 1);
    }
    return false;
}

// Decodifica cualquier audio comprimido (MP3, FLAC, AAC, OGG...) con el decodificador del sistema.
static bool decodeCompressed(const char* path, Engine* e) {
    AMediaExtractor* ex = AMediaExtractor_new();
    if (!ex) return false;
    if (AMediaExtractor_setDataSource(ex, path) != AMEDIA_OK) {
        AMediaExtractor_delete(ex);
        return false;
    }

    size_t tracks = AMediaExtractor_getTrackCount(ex);
    AMediaFormat* fmt = nullptr;
    std::string mime;
    int track = -1;
    for (size_t i = 0; i < tracks; ++i) {
        AMediaFormat* f = AMediaExtractor_getTrackFormat(ex, i);
        const char* m = nullptr;
        if (f && AMediaFormat_getString(f, AMEDIAFORMAT_KEY_MIME, &m) && m && std::strncmp(m, "audio/", 6) == 0) {
            fmt = f;
            mime = m;
            track = static_cast<int>(i);
            break;
        }
        if (f) AMediaFormat_delete(f);
    }
    if (track < 0) {
        LOGE("No hay pista de audio");
        AMediaExtractor_delete(ex);
        return false;
    }
    AMediaExtractor_selectTrack(ex, track);

    int32_t rate = 44100, chans = 2;
    AMediaFormat_getInt32(fmt, AMEDIAFORMAT_KEY_SAMPLE_RATE, &rate);
    AMediaFormat_getInt32(fmt, AMEDIAFORMAT_KEY_CHANNEL_COUNT, &chans);

    AMediaCodec* codec = AMediaCodec_createDecoderByType(mime.c_str());
    if (!codec || AMediaCodec_configure(codec, fmt, nullptr, nullptr, 0) != AMEDIA_OK ||
        AMediaCodec_start(codec) != AMEDIA_OK) {
        LOGE("No se pudo iniciar el decodificador de %s", mime.c_str());
        if (codec) AMediaCodec_delete(codec);
        AMediaFormat_delete(fmt);
        AMediaExtractor_delete(ex);
        return false;
    }

    std::vector<int16_t> out;
    bool inEos = false, outEos = false;
    while (!outEos) {
        if (!inEos) {
            ssize_t ib = AMediaCodec_dequeueInputBuffer(codec, 10000);
            if (ib >= 0) {
                size_t cap = 0;
                uint8_t* buf = AMediaCodec_getInputBuffer(codec, ib, &cap);
                ssize_t size = AMediaExtractor_readSampleData(ex, buf, cap);
                if (size < 0) {
                    AMediaCodec_queueInputBuffer(codec, ib, 0, 0, 0, AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM);
                    inEos = true;
                } else {
                    AMediaCodec_queueInputBuffer(codec, ib, 0, size, AMediaExtractor_getSampleTime(ex), 0);
                    AMediaExtractor_advance(ex);
                }
            }
        }
        AMediaCodecBufferInfo info;
        ssize_t ob = AMediaCodec_dequeueOutputBuffer(codec, &info, 10000);
        if (ob == AMEDIACODEC_INFO_OUTPUT_FORMAT_CHANGED) {
            AMediaFormat* nf = AMediaCodec_getOutputFormat(codec);
            AMediaFormat_getInt32(nf, AMEDIAFORMAT_KEY_SAMPLE_RATE, &rate);
            AMediaFormat_getInt32(nf, AMEDIAFORMAT_KEY_CHANNEL_COUNT, &chans);
            AMediaFormat_delete(nf);
        } else if (ob >= 0) {
            size_t cap = 0;
            uint8_t* buf = AMediaCodec_getOutputBuffer(codec, ob, &cap);
            if (buf && info.size > 0) {
                size_t n = info.size / 2;
                size_t old = out.size();
                out.resize(old + n);
                std::memcpy(out.data() + old, buf + info.offset, n * 2);
            }
            AMediaCodec_releaseOutputBuffer(codec, ob, false);
            if (info.flags & AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM) outEos = true;
        }
    }

    AMediaCodec_stop(codec);
    AMediaCodec_delete(codec);
    AMediaFormat_delete(fmt);
    AMediaExtractor_delete(ex);

    e->pcm = std::move(out);
    e->sampleRate = rate;
    e->channels = chans;
    return !e->pcm.empty();
}

// Modo archivo: AAudio pide audio aquí y se toma del buffer cargado.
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

// Modo puente: AAudio toma el audio que Media3 dejó en el búfer circular, con volumen aplicado.
static aaudio_data_callback_result_t onRing(AAudioStream*, void* userData, void* audioData, int32_t numFrames) {
    Engine* e = static_cast<Engine*>(userData);
    uint8_t* out = static_cast<uint8_t*>(audioData);
    static std::atomic<int> cbCalls{0};
    if (cbCalls.fetch_add(1) % 500 == 0) {
        __android_log_print(ANDROID_LOG_INFO, LOG_TAG, "onRing llamadas=%d disponibles=%llu",
            cbCalls.load(), static_cast<unsigned long long>(e->wpos.load() - e->rpos.load()));
    }
    const size_t want = static_cast<size_t>(numFrames) * e->channels * e->bytesPerSample;
    // En pausa: silencio y se descarta lo que llegó, para que no suene el audio precargado al abrir
    if (!e->playing.load()) {
        std::memset(out, 0, want);
        e->rpos.store(e->wpos.load(std::memory_order_acquire), std::memory_order_release);
        return AAUDIO_CALLBACK_RESULT_CONTINUE;
    }
    if (e->flushPending.exchange(false)) {
        e->rpos.store(e->wpos.load(std::memory_order_acquire), std::memory_order_release);
    }
    const uint64_t w = e->wpos.load(std::memory_order_acquire);
    const uint64_t r = e->rpos.load(std::memory_order_relaxed);
    const size_t avail = static_cast<size_t>(w - r);
    const size_t n = std::min(avail, want);
    const size_t idx = static_cast<size_t>(r % e->ringCap);
    const size_t first = std::min(n, e->ringCap - idx);
    std::memcpy(out, e->ring.data() + idx, first);
    std::memcpy(out + first, e->ring.data(), n - first);
    if (n < want) std::memset(out + n, 0, want - n);
    e->rpos.store(r + n, std::memory_order_release);

    const float v = e->volume.load(std::memory_order_relaxed);
    if (v != 1.0f) {
        const size_t samples = static_cast<size_t>(numFrames) * e->channels;
        if (e->ringFloat) {
            float* f = reinterpret_cast<float*>(out);
            for (size_t i = 0; i < samples; ++i) f[i] *= v;
        } else {
            int16_t* s = reinterpret_cast<int16_t*>(out);
            for (size_t i = 0; i < samples; ++i) {
                float x = s[i] * v;
                if (x > 32767.f) x = 32767.f;
                if (x < -32768.f) x = -32768.f;
                s[i] = static_cast<int16_t>(x);
            }
        }
    }
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_create(JNIEnv*, jobject) {
    return reinterpret_cast<jlong>(new Engine());
}

JNIEXPORT jboolean JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_load(JNIEnv* env, jobject, jlong handle, jstring jpath) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    const char* path = env->GetStringUTFChars(jpath, nullptr);
    e->playing.store(false);
    e->framePos.store(0);
    bool ok = parseWav(path, e) || decodeCompressed(path, e);
    env->ReleaseStringUTFChars(jpath, path);
    if (!ok) {
        LOGE("No se pudo leer el archivo");
        return JNI_FALSE;
    }

    AAudioStreamBuilder* builder = nullptr;
    if (AAudio_createStreamBuilder(&builder) != AAUDIO_OK) return JNI_FALSE;
    AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setChannelCount(builder, e->channels);
    AAudioStreamBuilder_setSampleRate(builder, e->sampleRate);
    AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setDataCallback(builder, onData, e);
    if (e->stream) {
        AAudioStream_close(e->stream);
        e->stream = nullptr;
    }
    aaudio_result_t r = AAudioStreamBuilder_openStream(builder, &e->stream);
    AAudioStreamBuilder_delete(builder);
    if (r != AAUDIO_OK) {
        LOGE("openStream: %s", AAudio_convertResultToText(r));
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_play(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    e->playing.store(true);
    if (e->stream) AAudioStream_requestStart(e->stream);
}

JNIEXPORT void JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_pause(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    e->playing.store(false);
    if (e->stream) AAudioStream_requestPause(e->stream);
}

JNIEXPORT void JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_stop(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    e->playing.store(false);
    e->framePos.store(0);
    if (e->stream) AAudioStream_requestPause(e->stream);
}

JNIEXPORT jlong JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_positionMs(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    return e->framePos.load() * 1000 / e->sampleRate;
}

JNIEXPORT void JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_release(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    if (e->stream) {
        AAudioStream_requestStop(e->stream);
        AAudioStream_close(e->stream);
    }
    delete e;
}

// ---- Modo puente ----

JNIEXPORT jboolean JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_openOutput(JNIEnv*, jobject, jlong handle, jint rate, jint chans, jboolean isFloat, jboolean exclusive) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    if (e->stream) {
        AAudioStream_requestStop(e->stream);
        AAudioStream_close(e->stream);
        e->stream = nullptr;
    }
    e->ringMode = true;
    e->ringFloat = isFloat;
    e->bytesPerSample = isFloat ? 4 : 2;
    e->sampleRate = rate;
    e->channels = chans;
    e->ringCap = static_cast<size_t>(rate) * chans * e->bytesPerSample * 2;  // 2 segundos de audio
    e->ring.assign(e->ringCap, 0);
    e->wpos.store(0);
    e->rpos.store(0);
    e->flushPending.store(false);

    AAudioStreamBuilder* builder = nullptr;
    if (AAudio_createStreamBuilder(&builder) != AAUDIO_OK) return JNI_FALSE;
    AAudioStreamBuilder_setFormat(builder, isFloat ? AAUDIO_FORMAT_PCM_FLOAT : AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setSharingMode(builder, exclusive ? AAUDIO_SHARING_MODE_EXCLUSIVE : AAUDIO_SHARING_MODE_SHARED);
    AAudioStreamBuilder_setChannelCount(builder, chans);
    AAudioStreamBuilder_setSampleRate(builder, rate);
    AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setDataCallback(builder, onRing, e);
    aaudio_result_t r = AAudioStreamBuilder_openStream(builder, &e->stream);
    AAudioStreamBuilder_delete(builder);
    if (r != AAUDIO_OK) {
        LOGE("openOutput: %s", AAudio_convertResultToText(r));
        e->ringMode = false;
        return JNI_FALSE;
    }
    e->exclusiveOk.store(AAudioStream_getSharingMode(e->stream) == AAUDIO_SHARING_MODE_EXCLUSIVE);
    AAudioStream_requestStart(e->stream);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_closeOutput(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    if (e->stream) {
        AAudioStream_requestStop(e->stream);
        AAudioStream_close(e->stream);
        e->stream = nullptr;
    }
    e->ringMode = false;
}

JNIEXPORT jint JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_writeOutput(JNIEnv* env, jobject, jlong handle, jbyteArray data, jint len) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    if (!e->ringMode || len <= 0) return 0;
    const uint64_t w = e->wpos.load(std::memory_order_relaxed);
    const uint64_t r = e->rpos.load(std::memory_order_acquire);
    const size_t freeBytes = e->ringCap - static_cast<size_t>(w - r);
    const size_t n = std::min(static_cast<size_t>(len), freeBytes);
    if (n == 0) return 0;
    jbyte* src = env->GetByteArrayElements(data, nullptr);
    if (!src) return 0;
    const size_t idx = static_cast<size_t>(w % e->ringCap);
    const size_t first = std::min(n, e->ringCap - idx);
    std::memcpy(e->ring.data() + idx, src, first);
    std::memcpy(e->ring.data(), src + first, n - first);
    env->ReleaseByteArrayElements(data, src, JNI_ABORT);
    e->wpos.store(w + n, std::memory_order_release);
    return static_cast<jint>(n);
}

JNIEXPORT jint JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_freeOutput(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    if (!e->ringMode) return 0;
    const uint64_t w = e->wpos.load(std::memory_order_relaxed);
    const uint64_t r = e->rpos.load(std::memory_order_acquire);
    return static_cast<jint>(e->ringCap - static_cast<size_t>(w - r));
}

JNIEXPORT jint JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_pendingOutput(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    if (!e->ringMode) return 0;
    const uint64_t w = e->wpos.load(std::memory_order_acquire);
    const uint64_t r = e->rpos.load(std::memory_order_acquire);
    return static_cast<jint>(w - r);
}

JNIEXPORT void JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_flushOutput(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    e->flushPending.store(true);
}

JNIEXPORT void JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_setOutputVolume(JNIEnv*, jobject, jlong handle, jfloat v) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    e->volume.store(v);
}

JNIEXPORT void JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_pauseOutput(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    // El flujo sigue activo (vacía el búfer en silencio); solo se deja de sacar audio
    e->playing.store(false);
}

JNIEXPORT void JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_resumeOutput(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    e->playing.store(true);
    if (e->stream) AAudioStream_requestStart(e->stream);
}

JNIEXPORT jboolean JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_isExclusive(JNIEnv*, jobject, jlong handle) {
    Engine* e = reinterpret_cast<Engine*>(handle);
    return e->exclusiveOk.load() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_parrasoftware_bichoaudio_NativeEngine_probeExclusive(JNIEnv* env, jobject, jint rate, jint chans, jboolean isFloat) {
    AAudioStreamBuilder* b = nullptr;
    if (AAudio_createStreamBuilder(&b) != AAUDIO_OK) return env->NewStringUTF("error: builder");
    AAudioStreamBuilder_setFormat(b, isFloat ? AAUDIO_FORMAT_PCM_FLOAT : AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setChannelCount(b, chans);
    AAudioStreamBuilder_setSampleRate(b, rate);
    AAudioStreamBuilder_setSharingMode(b, AAUDIO_SHARING_MODE_EXCLUSIVE);
    AAudioStreamBuilder_setPerformanceMode(b, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStream* s = nullptr;
    aaudio_result_t r = AAudioStreamBuilder_openStream(b, &s);
    AAudioStreamBuilder_delete(b);
    if (r != AAUDIO_OK || s == nullptr) {
        std::string err = std::string("error: ") + AAudio_convertResultToText(r);
        return env->NewStringUTF(err.c_str());
    }
    const bool excl = AAudioStream_getSharingMode(s) == AAUDIO_SHARING_MODE_EXCLUSIVE;
    const int32_t actual = AAudioStream_getSampleRate(s);
    AAudioStream_close(s);
    std::string out = std::string(excl ? "EXCLUSIVO " : "COMPARTIDO ") + std::to_string(actual) + " Hz";
    return env->NewStringUTF(out.c_str());
}

}  // extern "C"
