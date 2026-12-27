// Thin JNI bridge to whisper.cpp: load a model file, transcribe 16 kHz mono float audio, free.
#include <jni.h>
#include <string>
#include "whisper.h"

extern "C" JNIEXPORT jlong JNICALL
Java_com_hardyfinn_todotxt_Whisper_nativeInit(JNIEnv *env, jclass, jstring path) {
    const char *p = env->GetStringUTFChars(path, nullptr);
    whisper_context_params cp = whisper_context_default_params();
    whisper_context *ctx = whisper_init_from_file_with_params(p, cp);
    env->ReleaseStringUTFChars(path, p);
    return reinterpret_cast<jlong>(ctx);
}

// Returns UTF-8 bytes (decoded in Kotlin; avoids JNI's modified-UTF-8 pitfalls).
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_hardyfinn_todotxt_Whisper_nativeTranscribe(JNIEnv *env, jclass, jlong handle, jfloatArray audio, jint threads) {
    auto *ctx = reinterpret_cast<whisper_context *>(handle);
    std::string out;
    if (ctx != nullptr) {
        jsize n = env->GetArrayLength(audio);
        jfloat *data = env->GetFloatArrayElements(audio, nullptr);
        whisper_full_params wp = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
        wp.n_threads = threads;
        wp.language = "en";
        wp.translate = false;
        wp.no_context = true;
        wp.print_progress = false;
        wp.print_realtime = false;
        wp.print_timestamps = false;
        wp.print_special = false;
        wp.suppress_blank = true;
        if (whisper_full(ctx, wp, data, n) == 0) {
            int segments = whisper_full_n_segments(ctx);
            for (int i = 0; i < segments; i++) out += whisper_full_get_segment_text(ctx, i);
        }
        env->ReleaseFloatArrayElements(audio, data, JNI_ABORT);
    }
    jbyteArray result = env->NewByteArray(static_cast<jsize>(out.size()));
    env->SetByteArrayRegion(result, 0, static_cast<jsize>(out.size()), reinterpret_cast<const jbyte *>(out.data()));
    return result;
}

extern "C" JNIEXPORT void JNICALL
Java_com_hardyfinn_todotxt_Whisper_nativeFree(JNIEnv *, jclass, jlong handle) {
    auto *ctx = reinterpret_cast<whisper_context *>(handle);
    if (ctx != nullptr) whisper_free(ctx);
}
