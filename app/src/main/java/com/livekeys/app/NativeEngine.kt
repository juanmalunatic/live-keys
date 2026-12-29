package com.livekeys.app

import android.media.midi.MidiDevice

object NativeEngine {
    init { System.loadLibrary("livekeys") }

    external fun create(sampleRate: Int)
    external fun startAudio(): Boolean
    external fun stopAudio()
    /** Id de AudioDeviceInfo para el próximo inicio; -1 si no hay ninguno que sirva. */
    external fun setOutputDevice(id: Int)
    /** Tamaño del búfer, en ráfagas del dispositivo. Se aplica sin cortar el audio. */
    external fun setBufferBursts(bursts: Int)
    /** Bloquea mientras carga: nunca desde el hilo de UI. Devuelve el error o null. */
    external fun loadSoundFont(path: String): String?
    external fun writeDemoSoundFont(path: String): Boolean
    private external fun presets(): Array<String>
    external fun selectTone(bank: Int, program: Int, volume: Int): Boolean
    external fun setGain(gain: Float)
    external fun testNote(key: Int, velocity: Int)
    external fun panic()
    external fun openMidi(device: MidiDevice, port: Int): Boolean
    external fun closeMidi()
    private external fun status(forLog: Boolean): DoubleArray?
    external fun audioError(): String

    data class Preset(val bank: Int, val program: Int, val name: String)

    class Status(v: DoubleArray) {
        val midiMessages = v[0].toLong()
        val noteOns = v[1].toLong()
        val heldNotes = v[2].toInt()
        val sustain = v[3] != 0.0
        val midiOpen = v[4] != 0.0
        val soundFontLoaded = v[5] != 0.0
        val activeVoices = v[6].toInt()
        val framesRendered = v[7].toLong()
        val renderErrors = v[8].toLong()
        val peakLeft = v[9].toFloat()
        val peakRight = v[10].toFloat()
        val audioRunning = v[11] != 0.0
        val outputDeviceId = v[12].toInt()
        val sampleRate = v[13].toInt()
        val framesPerBurst = v[14].toInt()
        val bufferFrames = v[15].toInt()
        val xruns = v[16].toInt()
        val lowLatency = v[17] != 0.0
        val exclusive = v[18] != 0.0
        /** Peor callback desde la lectura anterior: 1 es todo el tiempo disponible. */
        val load = v[19].toFloat()
        /** Solo en statusForLog: muestras que Android dice haber entregado al dispositivo, o -1. */
        val presentedFrames = v[20].toLong()
        val latencyMs = v[21].toFloat()
        /** Del mismo callback que `load`. Las voces son las de esta lectura, no las de ese instante. */
        val loadDetail = "cálculo ${(v[22] * 100).toInt()} %, núcleo ${v[24].toInt()}, ${v[23].toInt()} muestras, $activeVoices voces"
        val peak get() = maxOf(peakLeft, peakRight)
    }

    /** Null mientras se carga un banco. Reinicia los picos: un único lector. */
    fun takeStatus(): Status? = status(false)?.let(::Status)

    /** Como takeStatus, pero sin picos y sin afectar a quien usa takeStatus. */
    fun statusForLog(): Status? = status(true)?.let(::Status)

    fun listPresets(): List<Preset> = presets().map {
        val (bank, program, name) = it.split(":", limit = 3)
        Preset(bank.toInt(), program.toInt(), name.trim())
    }
}
