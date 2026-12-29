package com.parrasoftware.bichoaudio

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Handler
import android.os.Looper

// Conexión directa con el DAC: permiso, interfaz de audio, tono y sesión para la música.
object DacUsb {
    private const val ACTION = "com.parrasoftware.bichoaudio.USB_PERMISSION"
    private const val AUDIO_CLASS = 1
    private const val STREAMING_SUBCLASS = 2

    // Sesión abierta para el USB directo (se mantiene entre canciones)
    private var sesion: UsbDeviceConnection? = null
    private var sesionIntf: UsbInterface? = null
    private var sesionEp: UsbEndpoint? = null
    private var sesionCtrl: UsbInterface? = null

    fun probar(ctx: Context, onResultado: (String) -> Unit) {
        val um = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        val dev = buscarDac(um) ?: return onResultado("No hay ningún DAC USB de audio conectado")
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

    // Tono de 1 kHz durante 3 segundos, a 48 kHz, 16 bits estéreo
    fun tono(ctx: Context, onResultado: (String) -> Unit) {
        val um = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        val dev = buscarDac(um) ?: return onResultado("No hay ningún DAC USB de audio conectado")
        if (!um.hasPermission(dev)) {
            return onResultado("Primero toca 'Probar conexión con el DAC' y acepta el permiso")
        }
        val conn = um.openDevice(dev) ?: return onResultado("No se pudo abrir el DAC")
        val intf = elegirInterfaz(dev) ?: run {
            conn.close()
            return onResultado("El DAC no tiene salida de audio isócrona")
        }
        val ctrl = controlDe(dev)
        ctrl?.let { conn.claimInterface(it, true) }
        if (!(conn.claimInterface(intf, true) && conn.setInterface(intf))) {
            conn.close()
            return onResultado("Android no nos dejó reclamar la interfaz del DAC")
        }
        val ep = isoSalida(intf) ?: run {
            conn.releaseInterface(intf)
            conn.close()
            return onResultado("No se encontró el punto de salida")
        }
        if (!NativeEngine.startTone(conn.fileDescriptor, ep.address, ep.maxPacketSize)) {
            conn.releaseInterface(intf)
            conn.close()
            return onResultado("No se pudo iniciar el tono")
        }
        onResultado("Tono de 1 kHz en curso (3 segundos)")
        Handler(Looper.getMainLooper()).postDelayed({
            NativeEngine.stopTone()
            ctrl?.let { conn.releaseInterface(it) }
            conn.releaseInterface(intf)
            conn.close()
            onResultado("Tono terminado")
        }, 4000)
    }

    // Abre (o reutiliza) la sesión del DAC para el USB directo. Devuelve descriptor y punto de salida.
    fun abrirSesion(ctx: Context): Pair<Int, Int>? {
        val c = sesion
        val e = sesionEp
        if (c != null && e != null) return Pair(c.fileDescriptor, e.address)
        val um = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        val dev = buscarDac(um) ?: return null
        if (!um.hasPermission(dev)) return null
        val conn = um.openDevice(dev) ?: return null
        val intf = elegirInterfaz(dev)
        val ep = intf?.let { isoSalida(it) }
        val ctrl = controlDe(dev)
        ctrl?.let { conn.claimInterface(it, true) }
        sesionCtrl = ctrl
        if (intf == null || ep == null || !(conn.claimInterface(intf, true) && conn.setInterface(intf))) {
            conn.close()
            return null
        }
        sesion = conn
        sesionIntf = intf
        sesionEp = ep
        return Pair(conn.fileDescriptor, ep.address)
    }

    // Vuelve a seleccionar la configuración de audio del DAC, para que no se pierda el canal
    fun reactivarSesion(ctx: Context): Pair<Int, Int>? {
        val c = sesion ?: return abrirSesion(ctx)
        val intf = sesionIntf ?: return null
        val ep = sesionEp ?: return null
        val ok = c.setInterface(intf)
        NativeAudioBridge.log("setInterface alt=${intf.alternateSetting}: $ok")
        return if (ok) Pair(c.fileDescriptor, ep.address) else null
    }

    // Devuelve la sesión abierta; solo la abre si no existe (sin volver a seleccionar la configuración)
    fun obtenerSesion(ctx: Context): Pair<Int, Int>? {
        val c = sesion
        val e = sesionEp
        if (c != null && e != null) return Pair(c.fileDescriptor, e.address)
        return abrirSesion(ctx)
    }

    // Número y configuración de la interfaz de audio en uso
    fun infoInterfaz(): Pair<Int, Int> = Pair(sesionIntf?.id ?: 1, sesionIntf?.alternateSetting ?: 1)

    // Cierra la sesión solo cuando ya no hay flujo activo
    fun cerrarSesion() {
        val c = sesion ?: return
        sesionIntf?.let { c.releaseInterface(it) }
        sesionCtrl?.let { c.releaseInterface(it) }
        sesionCtrl = null
        c.close()
        sesion = null
        sesionIntf = null
        sesionEp = null
    }

    private fun abrir(um: UsbManager, dev: UsbDevice, onResultado: (String) -> Unit) {
        val conn = um.openDevice(dev) ?: return onResultado("No se pudo abrir el DAC")
        val intf = elegirInterfaz(dev) ?: run {
            conn.close()
            return onResultado("El DAC no tiene salida de audio isócrona")
        }
        val ok = conn.claimInterface(intf, true) && conn.setInterface(intf)
        val ep = isoSalida(intf)
        val msg = if (ok && ep != null) {
            "DAC listo: interfaz ${intf.id}, alt ${intf.alternateSetting}, " +
                "salida 0x${"%02X".format(ep.address)}, paquete máx ${ep.maxPacketSize} bytes"
        } else {
            "Android no nos dejó reclamar la interfaz del DAC"
        }
        conn.releaseInterface(intf)
        conn.close()
        onResultado(msg)
    }

    // Interfaz de control de audio (la 0): por ahí se ajusta el reloj del DAC
    private fun controlDe(dev: UsbDevice): UsbInterface? =
        (0 until dev.interfaceCount).map { dev.getInterface(it) }.firstOrNull { i ->
            i.interfaceClass == AUDIO_CLASS && i.interfaceSubclass == 1
        }

    private fun buscarDac(um: UsbManager): UsbDevice? =
        um.deviceList.values.firstOrNull { d ->
            (0 until d.interfaceCount).any { d.getInterface(it).interfaceClass == AUDIO_CLASS }
        }

    private fun elegirInterfaz(dev: UsbDevice): UsbInterface? =
        (0 until dev.interfaceCount).map { dev.getInterface(it) }.firstOrNull { i ->
            i.interfaceClass == AUDIO_CLASS && i.interfaceSubclass == STREAMING_SUBCLASS && isoSalida(i) != null
        }

    private fun isoSalida(i: UsbInterface): UsbEndpoint? =
        (0 until i.endpointCount).map { i.getEndpoint(it) }.firstOrNull { ep ->
            ep.type == UsbConstants.USB_ENDPOINT_XFER_ISOC && ep.direction == UsbConstants.USB_DIR_OUT
        }
}
