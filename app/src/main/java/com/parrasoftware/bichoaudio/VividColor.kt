package com.parrasoftware.bichoaudio

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap

/**
 * El color más intenso (vivo) de una portada.
 * Reduce la imagen, agrupa los píxeles con color por tono y se queda con el grupo que más color aporta
 * (pesa más lo saturado y brillante). Luego lo sube a un color vivo y brillante para que los
 * visualizadores se vean intensos. Si la portada es gris o casi negra, devuelve blanco.
 */
internal fun vividColorOf(art: ImageBitmap): Color {
    val n = 32
    val pixels = IntArray(n * n)
    try {
        var src = art.asAndroidBitmap()
        if (src.config == Bitmap.Config.HARDWARE) src = src.copy(Bitmap.Config.ARGB_8888, false)
        Bitmap.createScaledBitmap(src, n, n, true).getPixels(pixels, 0, n, 0, 0, n, n)
    } catch (_: Throwable) {
        return Color.White
    }

    val bins = 24
    val weight = FloatArray(bins)
    val hueSum = FloatArray(bins)
    val satSum = FloatArray(bins)
    val valSum = FloatArray(bins)
    val hsv = FloatArray(3)
    for (p in pixels) {
        if ((p ushr 24) < 200) continue
        android.graphics.Color.colorToHSV(p, hsv)
        val s = hsv[1]
        val v = hsv[2]
        if (s < 0.25f || v < 0.25f) continue          // grises y oscuros no cuentan
        val w = s * s * v                              // lo saturado y brillante pesa más
        val b = ((hsv[0] / 360f) * bins).toInt().coerceIn(0, bins - 1)
        weight[b] += w
        hueSum[b] += hsv[0] * w
        satSum[b] += s * w
        valSum[b] += v * w
    }
    var best = -1
    var bestW = 0f
    for (b in 0 until bins) if (weight[b] > bestW) { bestW = weight[b]; best = b }
    if (best < 0 || bestW <= 0f) return Color.White

    val h = hueSum[best] / bestW
    val s = (satSum[best] / bestW * 1.2f).coerceIn(0.75f, 1f)
    val v = (valSum[best] / bestW).coerceAtLeast(0.92f)
    return Color.hsv(h.coerceIn(0f, 359.9f), s, v)
}
