package com.parraanimation.parraamp

/** Perfil AutoEq: corrección de 10 bandas (31 Hz a 16 kHz) para un modelo concreto. */
class AutoEqProfile(val name: String, val device: String, val gains: FloatArray)

/**
 * Catálogo de ejemplo. Los valores son APROXIMADOS, estimados a partir de las curvas de la referencia;
 * no son mediciones oficiales. Para el catálogo completo, reemplaza esta lista con los perfiles de AutoEq.
 */
val AUTOEQ_PROFILES = listOf(
    AutoEqProfile("1Custom SA02", "Crinacle 711 in-ear", floatArrayOf(0f, 0f, -1f, -1f, -1f, 0f, 1f, 2f, 2f, -3f)),
    AutoEqProfile("1Custom SA03", "Crinacle 711 in-ear", floatArrayOf(-2f, -1f, 0f, 1f, 2f, 2f, 1f, 0f, -1f, -1f)),
    AutoEqProfile("1Custom SA05", "Crinacle 711 in-ear", floatArrayOf(0f, 0f, 0f, 1f, 1f, 2f, 2f, 0f, -1f, -4f)),
    AutoEqProfile("1MORE Aero (ANC Off)", "HypetheSonics GRAS RA0045 in-ear", floatArrayOf(-1f, -1f, -1f, 0f, 0f, 1f, 1f, 2f, 3f, 3f)),
)
