package com.livekeys.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.midi.MidiDeviceService
import android.media.midi.MidiReceiver

/** Teclado MIDI virtual, solo en debug. Usa la misma ruta AMidi que uno físico. */
class VirtualKeyboard : MidiDeviceService() {
    override fun onCreate() { super.onCreate(); instance = this }
    override fun onDestroy() { instance = null; super.onDestroy() }
    override fun onGetInputPortReceivers(): Array<MidiReceiver> = emptyArray()

    companion object {
        @Volatile private var instance: VirtualKeyboard? = null

        fun send(vararg bytes: Int): Boolean {
            val port = instance?.outputPortReceivers?.firstOrNull() ?: return false
            port.send(ByteArray(bytes.size) { bytes[it].toByte() }, 0, bytes.size)
            return true
        }
    }
}

/** adb shell am broadcast -n com.livekeys.app/.MidiCommand --es hex "90 3C 64" — o `--ez cortar true` para detener la salida. */
class MidiCommand : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra("cortar", false)) return NativeEngine.stopAudio()
        val hex = intent.getStringExtra("hex") ?: return
        val bytes = hex.trim().split(" ").map { it.toInt(16) }.toIntArray()
        resultData = if (VirtualKeyboard.send(*bytes)) "enviado" else "sin conexión"
    }
}
