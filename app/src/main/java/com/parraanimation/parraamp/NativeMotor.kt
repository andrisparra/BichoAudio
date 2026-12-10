package com.parraanimation.parraamp

// Puente hacia el código C++. Si la librería no carga, la app sigue funcionando.
object NativeMotor {
    private val cargada: Boolean = try {
        System.loadLibrary("fidelidac_native")
        true
    } catch (e: UnsatisfiedLinkError) {
        false
    }

    external fun versionNativa(): String
    external fun probarSalida(tasa: Int): String
    external fun configurarUsb(fd: Int, reloj: Int, tasa: Int, iface: Int, alt: Int): String
    external fun liberarUsb(fd: Int, iface: Int): String
    external fun tonoUsb(fd: Int, segundos: Int, tasa: Int): String
    external fun iniciarStream(fd: Int, tasa: Int): String
    external fun escribirStream(datos: ByteArray, len: Int): Int
    external fun espacioStream(): Int
    external fun detenerStream(): String

    fun versionSegura(): String {
        if (!cargada) return "no cargó"
        return try {
            versionNativa()
        } catch (e: Throwable) {
            "error"
        }
    }

    fun probarSeguro(tasa: Int): String {
        if (!cargada) return "no cargó"
        return try {
            probarSalida(tasa)
        } catch (e: Throwable) {
            "error: " + e.message
        }
    }
}
