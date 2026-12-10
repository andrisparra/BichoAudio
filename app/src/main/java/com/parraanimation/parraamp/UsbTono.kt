package com.parraanimation.parraamp

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import java.nio.ByteBuffer
import java.nio.ByteOrder

// Etapa 2a: prueba de transmisión continua por USB a 96 kHz.
object UsbTono {
    private fun abrirDac(ctx: Context): Pair<android.hardware.usb.UsbDeviceConnection?, String?> {
        val um = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        val d = um.deviceList.values.firstOrNull { dev ->
            (0 until dev.interfaceCount).any { dev.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_AUDIO }
        } ?: return Pair(null, "No hay DAC USB de audio conectado.")
        if (!um.hasPermission(d)) return Pair(null, "Primero toca 'Probar USB directo' y acepta el permiso.")
        val con = um.openDevice(d) ?: return Pair(null, "No se pudo abrir el DAC.")
        return Pair(con, null)
    }

    fun reproducir(ctx: Context): String {
        val (con, error) = abrirDac(ctx)
        if (con == null) return error ?: "Error desconocido."
        try {
            val fd = con.fileDescriptor
            val tasa = 96000
            val cfg = NativeMotor.configurarUsb(fd, 9, tasa, 1, 3)
            val tono = NativeMotor.tonoUsb(fd, 3, tasa)
            val lib = NativeMotor.liberarUsb(fd, 1)
            return "configurar: " + cfg + "\ntono: " + tono + "\nliberar: " + lib
        } finally {
            con.close()
        }
    }

    fun streamPrueba(ctx: Context): String {
        val (con, error) = abrirDac(ctx)
        if (con == null) return error ?: "Error desconocido."
        try {
            val fd = con.fileDescriptor
            val tasa = 96000
            val cfg = NativeMotor.configurarUsb(fd, 9, tasa, 1, 3)
            val ini = NativeMotor.iniciarStream(fd, tasa)
            val paso = 2.0 * Math.PI * 1000.0 / tasa
            var fase = 0.0
            var escritos = 0L
            val fin = System.currentTimeMillis() + 3000L
            val buf = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)
            while (System.currentTimeMillis() < fin) {
                if (NativeMotor.espacioStream() < 4096) {
                    Thread.sleep(2)
                    continue
                }
                buf.clear()
                while (buf.remaining() >= 8) {
                    val m = (0.2 * Math.sin(fase) * 2147483647.0).toInt()
                    buf.putInt(m)
                    buf.putInt(m)
                    fase += paso
                    if (fase > 2.0 * Math.PI) fase -= 2.0 * Math.PI
                }
                val arr = buf.array().copyOf(buf.position())
                escritos += NativeMotor.escribirStream(arr, arr.size)
            }
            val det = NativeMotor.detenerStream()
            val lib = NativeMotor.liberarUsb(fd, 1)
            return "configurar: " + cfg + "\n" + ini + " · bytes escritos: " + escritos +
                "\n" + det + "\nliberar: " + lib
        } finally {
            con.close()
        }
    }
}
