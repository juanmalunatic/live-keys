package com.livekeys.app

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.io.File
import java.util.concurrent.Executors

/** Motor, salida de audio y teclado. Vive lo que vive el proceso, no la pantalla. */
class Session private constructor(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val loader = Executors.newSingleThreadExecutor()
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val midiManager: MidiManager? = context.getSystemService(MidiManager::class.java)
    private var midiDevice: MidiDevice? = null
    private var midiInfo: MidiDeviceInfo? = null
    // Propio de cada equipo: no va con las canciones.
    private val settings = context.getSharedPreferences("equipo", Context.MODE_PRIVATE)
    private var lastOutput: Pair<Int, Output>? = null

    val log = EventLog(context.filesDir)
    private val health = HealthMonitor(log::add)
    val songs = Songs(context.filesDir)
    val outputMonitor = OutputMonitor()
    /** Se lee y cambia en el hilo principal. */
    var loading = false
        private set
    val bankFile = File(context.filesDir, "banco.sf2")
    var midiName: String? = null
        private set
    var bankError: String? = null
        private set
    /** Se llama en el hilo principal cada vez que termina una carga. */
    var onBankLoaded: () -> Unit = {}

    var bufferBursts = settings.getInt("rafagas", 2)
        set(value) {
            field = value
            settings.edit().putInt("rafagas", value).apply()
            NativeEngine.setBufferBursts(value)
            log.add(HealthMonitor.OUTPUT, "búfer cambiado a $value ráfagas")
        }

    init {
        logStart()
        val rate = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48000
        NativeEngine.create(rate)
        NativeEngine.setBufferBursts(bufferBursts)
        audioManager.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(devices: Array<AudioDeviceInfo>) { lastOutput = null }
            override fun onAudioDevicesRemoved(devices: Array<AudioDeviceInfo>) { lastOutput = null }
        }, main)
        loadBank(null)
        connectMidi()
        watch()
    }

    private fun logStart() {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        if (Build.VERSION.SDK_INT >= 30) logPreviousExit()
        log.add(HealthMonitor.APP, "inicio · versión $version · ${Build.MODEL} · Android ${Build.VERSION.RELEASE}")
        songs.loadProblem?.let { log.add(HealthMonitor.APP, it) }
    }

    /** Android recuerda por qué terminó el proceso anterior, aunque la app no alcanzara a escribirlo. */
    @android.annotation.TargetApi(30)
    private fun logPreviousExit() {
        val exit = context.getSystemService(ActivityManager::class.java)
            .getHistoricalProcessExitReasons(null, 0, 1).firstOrNull() ?: return
        if (exit.timestamp <= settings.getLong("ultimoCierre", 0)) return
        settings.edit().putLong("ultimoCierre", exit.timestamp).apply()
        val reason = when (exit.reason) {
            ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE -> "SE CAYÓ"
            ApplicationExitInfo.REASON_ANR -> "SE COLGÓ"
            ApplicationExitInfo.REASON_LOW_MEMORY -> "ANDROID LA CERRÓ por falta de memoria"
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "ANDROID LA CERRÓ por consumo excesivo"
            ApplicationExitInfo.REASON_USER_REQUESTED, ApplicationExitInfo.REASON_USER_STOPPED -> "la cerró el usuario o una instalación"
            else -> "terminó (código ${exit.reason})"
        }
        log.add(HealthMonitor.APP, "cierre anterior: $reason ${exit.description.orEmpty()}".trim(), exit.timestamp)
    }

    /** Vigila también con la pantalla en segundo plano. */
    private fun watch() {
        // Null: cargando un banco, con el audio detenido a propósito.
        NativeEngine.statusForLog()?.let { s ->
            health.update(SystemClock.elapsedRealtime(), HealthMonitor.Reading(
                running = s.audioRunning,
                output = output(s.outputDeviceId).name,
                format = "${s.sampleRate} Hz, ráfaga ${s.framesPerBurst}, búfer ${s.bufferFrames}, " +
                    "baja latencia ${if (s.lowLatency) "sí" else "no"}, exclusivo ${if (s.exclusive) "sí" else "no"}",
                error = if (s.audioRunning) "" else NativeEngine.audioError(),
                frames = s.framesRendered, xruns = s.xruns, renderErrors = s.renderErrors, load = s.load,
                midiReading = if (midiName == null) null else s.midiOpen,
            ))
        }
        main.postDelayed(::watch, WATCH_MS)
    }

    /** Trabajo con archivos fuera del hilo principal; `done` se llama en el principal. */
    fun <T> inBackground(work: () -> T, done: (Result<T>) -> Unit) = loader.execute {
        val result = runCatching(work)
        main.post { done(result) }
    }

    /** Carga el banco guardado o, si `source` no es null, lo importa primero. */
    fun loadBank(source: Uri?) {
        loading = true
        loader.execute { load(source) }
    }

    private fun load(source: Uri?) {
        val error = try {
            if (source != null) import(source)
            val usesBank = bankFile.exists()
            val file = if (usesBank) bankFile else demoFile()
            NativeEngine.loadSoundFont(file.path)
        } catch (e: Exception) {
            "No se pudo leer el archivo: ${e.message}"
        }
        main.post {
            loading = false
            bankError = error
            log.add(HealthMonitor.SOUND, if (error == null) "banco cargado" else "NO SE CARGÓ el banco: $error")
            onBankLoaded()
        }
    }

    private fun import(source: Uri) {
        // Se copia aparte: si falla, el banco anterior queda intacto.
        val temporary = File(context.filesDir, "banco.tmp")
        try {
            context.contentResolver.openInputStream(source)!!.use { input ->
                temporary.outputStream().use { input.copyTo(it, 1 shl 20) }
            }
            NativeEngine.loadSoundFont(temporary.path)?.let { throw IllegalArgumentException(it) }
            check(temporary.renameTo(bankFile)) { "no se pudo guardar el banco" }
        } finally {
            temporary.delete()
        }
    }

    private fun demoFile() = File(context.filesDir, "demo.sf2").also {
        check(NativeEngine.writeDemoSoundFont(it.path)) { "no se pudo escribir el banco de prueba" }
    }

    fun restartAudio() {
        log.add(HealthMonitor.OUTPUT, "reinicio pedido por el usuario")
        loader.execute { NativeEngine.startAudio() }
    }

    /** Nombre y tipo del dispositivo por el que Android dice que sale el audio. Se consulta solo si cambia. */
    fun output(deviceId: Int): Output {
        lastOutput?.let { (id, output) -> if (id == deviceId) return output }
        return findOutput(deviceId).also { if (it.kind != Output.Kind.UNKNOWN) lastOutput = deviceId to it }
    }

    private fun findOutput(deviceId: Int): Output {
        val device = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).find { it.id == deviceId }
        return when (device?.type) {
            null -> Output("Salida desconocida", Output.Kind.UNKNOWN)
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY ->
                Output(device.productName.toString(), Output.Kind.USB)
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> Output("Altavoz del teléfono", Output.Kind.SPEAKER)
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET ->
                Output("Auriculares", Output.Kind.OTHER)
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET ->
                Output("Bluetooth: ${device.productName}", Output.Kind.OTHER)
            else -> Output(device.productName.toString(), Output.Kind.OTHER)
        }
    }

    class Output(val name: String, val kind: Kind) {
        enum class Kind { USB, SPEAKER, OTHER, UNKNOWN }
    }

    @Suppress("DEPRECATION") // La variante nueva exige API 33; el mínimo es 29.
    private fun connectMidi() {
        val manager = midiManager ?: return
        manager.registerDeviceCallback(object : MidiManager.DeviceCallback() {
            override fun onDeviceAdded(info: MidiDeviceInfo) {
                if (info.outputPortCount == 0) return
                val current = midiInfo
                if (current != null && rank(info) >= rank(current)) return
                if (current != null) disconnect()
                open(info)
            }
            override fun onDeviceRemoved(info: MidiDeviceInfo) {
                if (info.id != midiInfo?.id) return
                log.add(HealthMonitor.MIDI, "DESCONECTADO: ${midiName ?: "teclado"}")
                disconnect()
                pick(manager.devices)?.let(::open)
            }
        }, main)
        pick(manager.devices)?.let(::open)
    }

    private fun pick(devices: Array<MidiDeviceInfo>) = devices
        .filter { it.outputPortCount > 0 }
        .minByOrNull(::rank)

    private fun rank(info: MidiDeviceInfo) =
        midiRank(info.type, info.properties.containsKey(MidiDeviceInfo.PROPERTY_USB_DEVICE))

    private fun open(info: MidiDeviceInfo) {
        if (info.outputPortCount == 0) return
        midiInfo = info
        midiManager!!.openDevice(info, { device ->
            if (device == null || info.id != midiInfo?.id) {
                device?.close()
                if (info.id == midiInfo?.id) midiInfo = null
            } else if (NativeEngine.openMidi(device, 0)) {
                midiDevice = device
                midiName = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "Teclado MIDI"
                log.add(HealthMonitor.MIDI, "conectado: $midiName")
            } else {
                device.close()
                midiInfo = null
                log.add(HealthMonitor.MIDI, "NO SE PUDO ABRIR el teclado")
            }
        }, main)
    }

    private fun disconnect() {
        NativeEngine.closeMidi()
        midiDevice?.close()
        midiDevice = null
        midiInfo = null
        midiName = null
    }

    companion object {
        private const val WATCH_MS = 500L
        @Volatile private var instance: Session? = null

        /**
         * Prioridad de un dispositivo MIDI, menor primero: teclado conectado al teléfono, PC que usa
         * el teléfono en modo USB "MIDI" (no trae dispositivo USB asociado), virtual.
         */
        fun midiRank(type: Int, hasUsbDevice: Boolean) = when {
            type == MidiDeviceInfo.TYPE_VIRTUAL -> 2
            type == MidiDeviceInfo.TYPE_USB && !hasUsbDevice -> 1
            else -> 0
        }

        /** Llamar desde el hilo principal. */
        fun get(context: Context): Session =
            instance ?: Session(context.applicationContext).also { instance = it }
    }
}
