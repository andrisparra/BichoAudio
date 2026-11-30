# Reglas para la versión release (R8 reduce y optimiza el código)
-keepattributes SourceFile,LineNumberTable,*Annotation*

# Avisos de clases opcionales que no están en la app (no son errores)
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
