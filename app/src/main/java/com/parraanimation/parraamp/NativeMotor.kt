package com.parraanimation.parraamp

// Puente hacia el código C++ (solo versión). Si la librería no carga, la app sigue funcionando.
object NativeMotor {
    private val cargada: Boolean = try {
        System.loadLibrary("fidelidac_native")
        true
    } catch (e: UnsatisfiedLinkError) {
        false
    }

    external fun versionNativa(): String

    fun versionSegura(): String {
        if (!cargada) return "no cargó"
        return try {
            versionNativa()
        } catch (e: Throwable) {
            "error"
        }
    }
}
