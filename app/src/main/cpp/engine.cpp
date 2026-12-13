#include <jni.h>
#include <aaudio/AAudio.h>
#include <android/log.h>
#include <media/NdkMediaCodec.h>
#include <media/NdkMediaExtractor.h>
#include <media/NdkMediaFormat.h>
#include <atomic>
#include <cstdint>
#include <cstring>
#include <fstream>
#include <string>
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

// Decodifica cualquier audio comprimido (MP3, FLAC, AAC, OGG...) usando el decodificador del sistema.
static bool decodeCompressed(const char* path, Engine* e) {
    AMediaExtractor* ex = AMediaExtractor_new();
    if (!ex) return false;
    if (AMediaExtractor_setDataSource(ex, path) != AMEDIA_OK) {
        AMediaExtractor_delete(ex);
        return false;
    }

    // Buscar la primera pista de audio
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

// AAudio pide audio aquí. Llena el buffer con muestras del archivo o con silencio.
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

// Carga el archivo (WAV o comprimido) y prepara la salida de audio.
// Decodifica todo al abrir, así que conviene llamarlo desde un hilo de fondo.
JNIEXPORT jboolean JNICALL
Java_com_parraanimation_parraamp_NativeEngine_load(JNIEnv* env, jobject, jlong handle, jstring jpath) {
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
