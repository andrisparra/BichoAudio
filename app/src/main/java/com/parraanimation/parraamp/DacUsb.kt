package com.parraanimation.parraamp

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbManager
import android.os.Build

// Paso 1 del USB directo: pedir permiso al DAC, abrirlo y reclamar su interfaz de audio.
// No envía sonido todavía: solo confirma que Android nos deja hablarle al DAC.
object DacUsb {
    private const val ACTION = "com.parraanimation.parraamp.USB_PERMISSION"
    private const val AUDIO_CLASS = 1          // clase de audio USB
    private const val STREAMING_SUBCLASS = 2   // subclase de transmisión de audio

    fun probar(ctx: Context, onResultado: (String) -> Unit) {
        val um = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        val dev = um.deviceList.values.firstOrNull { esAudio(it) }
            ?: return onResultado("No hay ningún DAC USB de audio conectado")
        if (um.hasPermission(dev)) return abrir(um, dev, onResultado)

        val receptor = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                c.unregisterReceiver(this)
                if (i.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                    abrir(um, dev, onResultado)
                } else {
                    onResultado("Permiso USB denegado")
                }
            }
        }
        val filtro = IntentFilter(ACTION)
        if (Build.VERSION.SDK_INT >= 33) {
            ctx.registerReceiver(receptor, filtro, Context.RECEIVER_NOT_EXPORTED)
        } else {
            ctx.registerReceiver(receptor, filtro)
        }
        val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val intent = PendingIntent.getBroadcast(ctx, 0, Intent(ACTION).setPackage(ctx.packageName), flags)
        um.requestPermission(dev, intent)
    }

    private fun esAudio(d: UsbDevice): Boolean =
        (0 until d.interfaceCount).any { d.getInterface(it).interfaceClass == AUDIO_CLASS }

    private fun abrir(um: UsbManager, dev: UsbDevice, onResultado: (String) -> Unit) {
        val conn: UsbDeviceConnection = um.openDevice(dev)
            ?: return onResultado("No se pudo abrir el DAC")

        // Interfaz de transmisión con un punto isócrono de salida: por ahí va el audio
        val intf = (0 until dev.interfaceCount).map { dev.getInterface(it) }.firstOrNull { i ->
            i.interfaceClass == AUDIO_CLASS && i.interfaceSubclass == STREAMING_SUBCLASS &&
                (0 until i.endpointCount).any { e ->
                    val ep = i.getEndpoint(e)
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_ISOC && ep.direction == UsbConstants.USB_DIR_OUT
                }
        }
        if (intf == null) {
            conn.close()
            return onResultado("El DAC no tiene salida de audio isócrona")
        }

        val ok = conn.claimInterface(intf, true) && conn.setInterface(intf)
        val ep = (0 until intf.endpointCount).map { intf.getEndpoint(it) }
            .first { it.type == UsbConstants.USB_ENDPOINT_XFER_ISOC && it.direction == UsbConstants.USB_DIR_OUT }
        val msg = if (ok) {
            "DAC listo: interfaz ${intf.id}, alt ${intf.alternateSetting}, " +
                "salida 0x${"%02X".format(ep.address)}, paquete máx ${ep.maxPacketSize} bytes"
        } else {
            "Android no nos dejó reclamar la interfaz del DAC"
        }
        conn.releaseInterface(intf)
        conn.close()
        onResultado(msg)
    }
}
