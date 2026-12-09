#include <jni.h>

// Función nativa de prueba del hito 1. Devuelve la versión del motor C++.
extern "C" JNIEXPORT jstring JNICALL
Java_com_parraanimation_parraamp_NativeMotor_versionNativa(JNIEnv* env, jobject) {
    return env->NewStringUTF("motor nativo 1.0");
}
