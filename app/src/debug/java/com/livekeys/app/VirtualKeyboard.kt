package com.livekeys.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.midi.MidiDeviceService
import android.media.midi.MidiDeviceStatus
import android.media.midi.MidiReceiver
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.util.Locale

/** Teclado MIDI virtual, solo en debug. Usa la misma ruta AMidi que uno físico. */
class VirtualKeyboard : MidiDeviceService() {
    override fun onCreate() { super.onCreate(); instance = this }
    override fun onDestroy() { instance = null; super.onDestroy() }
    override fun onDeviceStatusChanged(status: MidiDeviceStatus) { listeners = status.getOutputPortOpenCount(0) }
    override fun onGetInputPortReceivers(): Array<MidiReceiver> = emptyArray()

    companion object {
        @Volatile private var instance: VirtualKeyboard? = null
        /** Cuántas apps leen este teclado, contando a Live Keys. */
        @Volatile var listeners = 0
            private set

        fun send(vararg bytes: Int): Boolean {
            val port = instance?.outputPortReceivers?.firstOrNull() ?: return false
            port.send(ByteArray(bytes.size) { bytes[it].toByte() }, 0, bytes.size)
            return true
        }
    }
}

/**
 * Toca un guion con tiempos exactos y anota en logcat (etiqueta LiveKeysGuion) lo que generó el sinte.
 * Pasos separados por ";": bytes MIDI en hexadecimal, `tono N volumen` (N: 1 a 4, de la canción actual),
 * `sonido banco:programa volumen`, `ganancia N` (para altavoces débiles), `panico`, `espera ms`.
 * No guarda nada: al terminar repone el tono, su volumen y el volumen global.
 */
object Script {
    private const val TAG = "LiveKeysGuion"
    @Volatile private var running = false

    /** En el hilo principal. Devuelve null si empezó, o por qué no. */
    fun start(context: Context, text: String, id: String): String? {
        val session = Session.get(context)
        val problem = when {
            running -> "ya hay un guion sonando"
            session.loading -> "se está cargando el banco"
            NativeEngine.statusForLog()?.midiOpen != true -> "el teclado virtual no está conectado"
            VirtualKeyboard.listeners > 1 -> "otra app también escucha el teclado virtual: ciérrala"
            else -> null
        }
        if (problem != null) return problem
        val tones = session.songs.song.tones.map { it.bank to it.program }
        running = true
        Thread {
            try {
                Log.i(TAG, "INICIO $id")
                text.split(";").map { it.trim() }.filter { it.isNotEmpty() }.forEach { play(it, tones) }
                Log.i(TAG, "FIN $id")
            } catch (e: Exception) {
                Log.i(TAG, "ERROR $id: $e")
            } finally {
                Handler(Looper.getMainLooper()).post {
                    val tone = session.songs.song.tones[session.songs.activeTone]
                    NativeEngine.selectTone(tone.bank, tone.program, tone.volume * 127 / 100)
                    val level = session.songs.masterVolume / 100f
                    NativeEngine.setGain(level * level) // Como MainActivity.applyVolume.
                    NativeEngine.panic()
                    running = false
                }
            }
        }.start()
        return null
    }

    private fun play(step: String, tones: List<Pair<Int, Int>>) {
        val words = step.split(" ")
        when (words[0]) {
            "espera" -> return measure(words[1].toLong())
            "panico" -> NativeEngine.panic()
            "ganancia" -> NativeEngine.setGain(words[1].toFloat())
            "tono", "sonido" -> {
                val (bank, program) = if (words[0] == "tono") tones[words[1].toInt() - 1]
                    else words[1].split(":").let { it[0].toInt() to it[1].toInt() }
                check(NativeEngine.selectTone(bank, program, words[2].toInt() * 127 / 100)) { "el banco no tiene ese sonido" }
            }
            else -> check(VirtualKeyboard.send(*words.map { it.toInt(16) }.toIntArray())) { "teclado virtual sin conexión" }
        }
        Log.i(TAG, step)
    }

    /** Lee seguido: la pantalla también consume los picos, y así solo se lleva unos milisegundos. */
    private fun measure(milliseconds: Long) {
        val end = SystemClock.elapsedRealtime() + milliseconds
        var peak = 0f
        var last: NativeEngine.Status? = null
        NativeEngine.takeStatus()
        while (SystemClock.elapsedRealtime() < end) {
            SystemClock.sleep(minOf(4, maxOf(1, end - SystemClock.elapsedRealtime())))
            last = NativeEngine.takeStatus()?.also { peak = maxOf(peak, it.peak) }
        }
        val s = last ?: return Log.i(TAG, "espera $milliseconds: sin lectura").let {}
        Log.i(TAG, String.format(Locale.ROOT, "espera %d: pico %.4f, voces %d, teclas %d, pedal %s, expresión %d, volumen %d, cortes %d",
            milliseconds, peak, s.activeVoices, s.heldNotes, if (s.sustain) "sí" else "no", s.expression, s.volume, s.xruns))
    }
}

/** adb shell am broadcast -n com.livekeys.app/.MidiCommand --es hex "90 3C 64" — o `--ez cortar true` para detener la salida, o `--es guion "…"` (ver Script). */
class MidiCommand : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra("cortar", false)) return NativeEngine.stopAudio()
        if (intent.getBooleanExtra("sonidos", false)) {
            resultData = NativeEngine.listPresets().joinToString("; ") { "${it.bank}:${it.program} ${it.name}" }
            return
        }
        intent.getStringExtra("guion")?.let { resultData = Script.start(context, it, intent.getStringExtra("id").orEmpty()) ?: "tocando"; return }
        val hex = intent.getStringExtra("hex") ?: return
        val bytes = hex.trim().split(" ").map { it.toInt(16) }.toIntArray()
        resultData = if (VirtualKeyboard.send(*bytes)) "enviado" else "sin conexión"
    }
}
