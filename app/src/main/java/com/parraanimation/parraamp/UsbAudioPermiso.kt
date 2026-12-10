package com.parraanimation.parraamp

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import androidx.core.content.ContextCompat

// Etapa B: permiso, apertura y reclamo breve de la interfaz de audio. No envía audio.
object UsbAudioPermiso {
    private const val ACCION = "PKG.USB_PERMISO"
    // Equivale a PendingIntent.FLAG_MUTABLE (exigido por el sistema para permisos USB)
    private const val FLAG_MUTABLE = 33554432

    fun probar(ctx: Context, alTerminar: (String) -> Unit) {
        val um = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        val dispositivo = um.deviceList.values.firstOrNull { d ->
            (0 until d.interfaceCount).any { d.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_AUDIO }
        }
        if (dispositivo == null) {
            alTerminar("No hay DAC USB de audio conectado.")
            return
        }
        if (um.hasPermission(dispositivo)) {
            abrirYProbar(um, dispositivo, alTerminar)
            return
        }

        val receptor = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                if (intent.action != ACCION) return
                try {
                    c.unregisterReceiver(this)
                } catch (e: Exception) {
                }
                if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                    abrirYProbar(um, dispositivo, alTerminar)
                } else {
                    alTerminar("Permiso USB denegado.")
                }
            }
        }
        ContextCompat.registerReceiver(
            ctx, receptor, IntentFilter(ACCION), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        val intent = Intent(ACCION).setPackage(ctx.packageName)
        val pi = PendingIntent.getBroadcast(ctx, 0, intent, FLAG_MUTABLE)
        um.requestPermission(dispositivo, pi)
    }

    private fun abrirYProbar(um: UsbManager, d: UsbDevice, alTerminar: (String) -> Unit) {
        val con = um.openDevice(d)
        if (con == null) {
            alTerminar("No se pudo abrir el DAC.")
            return
        }
        try {
            val descriptores = con.rawDescriptors?.size ?: 0
            val interfaz = (0 until d.interfaceCount)
                .map { d.getInterface(it) }
                .firstOrNull {
                    it.interfaceClass == UsbConstants.USB_CLASS_AUDIO &&
                        it.interfaceSubclass == 2 && it.endpointCount > 0
                }
            if (interfaz == null) {
                alTerminar("Permiso concedido, pero no hay interfaz de salida de audio.")
                return
            }
            val tomada = con.claimInterface(interfaz, true)
            if (tomada) con.releaseInterface(interfaz)
            val estado = if (tomada) {
                "interfaz " + interfaz.id + " reclamada y liberada"
            } else {
                "no se pudo reclamar la interfaz " + interfaz.id
            }
            alTerminar("Permiso concedido · descriptores: " + descriptores + " bytes · " + estado)
        } finally {
            con.close()
        }
    }
}
