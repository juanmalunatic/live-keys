package com.livekeys.app

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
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
import android.util.Log
import java.io.File
import java.util.Locale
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
    private var lostAt = 0L
    private var reopening = false
    private var reopenAgain = false
    private var reopenLogged = false
    private var midiFailed = false
    private val usbManager: UsbManager? = context.getSystemService(UsbManager::class.java)

    val log = EventLog(context.filesDir)
    private val health = HealthMonitor(log::add)
    val connections = Connections(log::add)
    val songs = Songs(context.filesDir)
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

    /** Conectadas ahora. Hilo principal, igual que `lostOutput` y `playback`. */
    var outputs = emptyList<Output>()
        private set
    /** Salida que se desconectó mientras se usaba: solo se espera a que vuelva. */
    @Volatile var lostOutput: Output? = null
        private set
    /** Última lectura del historial, con lo que Android dice haber entregado. */
    var playback: NativeEngine.Status? = null
        private set
    @Volatile var requestedOutput: Output? = null
        private set
    val bestOutput get() = outputChoice.pick(outputs, lostOutput)
    @Volatile var outputChoice = OutputChoice.entries.find { it.name == settings.getString("salida", null) } ?: OutputChoice.AUTO
        private set

    fun chooseOutput(choice: OutputChoice) {
        outputChoice = choice
        settings.edit().putString("salida", choice.name).apply()
        lostOutput = null // Elegir a mano es la única forma de dejar de esperarla.
        log.add(HealthMonitor.OUTPUT, "elegida: ${choice.label}")
        restartAudio()
    }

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
            override fun onAudioDevicesAdded(devices: Array<AudioDeviceInfo>) {
                refreshOutputs()
                val best = bestOutput ?: return
                // Del altavoz se sube solo a la interfaz o al jack; nunca al revés.
                val upgrade = requestedOutput?.kind == Output.Kind.SPEAKER && best.kind != Output.Kind.SPEAKER
                if (lostOutput != null || upgrade) reopen("se conectó ${best.name}")
            }
            override fun onAudioDevicesRemoved(devices: Array<AudioDeviceInfo>) {
                refreshOutputs()
                val used = requestedOutput ?: return
                if (devices.any { it.id == used.id }) outputLost(used)
            }
        }, main)
        outputs = findOutputs()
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
        val now = SystemClock.elapsedRealtime()
        connections.update(now, findUsb())
        // Null: cargando un banco, con el audio detenido a propósito.
        NativeEngine.statusForLog()?.let { s ->
            playback = s
            val current = output(s.outputDeviceId)
            recover(s)
            health.update(now, HealthMonitor.Reading(
                running = s.audioRunning,
                output = current.name,
                format = "${s.sampleRate} Hz, ráfaga ${s.framesPerBurst}, búfer ${s.bufferFrames}, " +
                    "baja latencia ${if (s.lowLatency) "sí" else "no"}, exclusivo ${if (s.exclusive) "sí" else "no"}",
                error = if (s.audioRunning) "" else NativeEngine.audioError(),
                frames = s.framesRendered, xruns = s.xruns, renderErrors = s.renderErrors, load = s.load,
                midiReading = if (midiName == null) null else s.midiOpen,
                wanted = requestedOutput?.takeIf { s.audioRunning && it.id != s.outputDeviceId }?.name,
                notes = s.noteOns, presented = s.presentedFrames, latencyMs = s.latencyMs,
                loadDetail = s.loadDetail, mutedBy = s.mutedBy,
            ))
            // Para medir: adb shell setprop log.tag.LiveKeysLoad DEBUG
            if (Log.isLoggable(LOAD_TAG, Log.DEBUG)) Log.d(LOAD_TAG, "${(s.load * 100).toInt()} % · ${s.loadDetail}")
            recoverMidi(s)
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
            prepareOutput()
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
        reopen(null)
    }

    /** Se detiene aunque Android quiera seguir por otro lado: no se sabe qué hay conectado ahí. */
    internal fun outputLost(used: Output) {
        log.add(HealthMonitor.OUTPUT, "SE PERDIÓ ${used.name}: esperando a que vuelva")
        lostOutput = used
        lostAt = SystemClock.elapsedRealtime()
        loader.execute { if (requestedOutput?.id == used.id) NativeEngine.stopAudio() }
    }

    /** Reintenta cada medio segundo mientras la salida que corresponde esté conectada. */
    private fun recover(status: NativeEngine.Status) {
        if (loading || reopening || status.audioRunning || bestOutput == null) return
        // Sin error ni pérdida, se detuvo a propósito.
        if (lostOutput == null && requestedOutput != null && NativeEngine.audioError().isEmpty()) return
        reopen("recuperación")
    }

    /** Reabre solo la salida: el motor conserva banco, tono y volumen, y arranca sin notas ni pedal. */
    private fun reopen(reason: String?) {
        if (reopening) { reopenAgain = true; return }
        reopening = true
        if (reason != null && !reopenLogged) log.add(HealthMonitor.OUTPUT, "reabriendo: $reason")
        reopenLogged = true
        loader.execute {
            prepareOutput()
            val started = NativeEngine.startAudio()
            main.post {
                reopening = false
                if (reopenAgain) { reopenAgain = false; reopen(null) }
                if (!started) return@post
                reopenLogged = false
                val lost = lostOutput ?: return@post
                lostOutput = null
                val seconds = (SystemClock.elapsedRealtime() - lostAt) / 1000f
                log.add(HealthMonitor.OUTPUT, "RECUPERADA: ${lost.name}, %.1f s después de perderse".format(Locale.ROOT, seconds))
            }
        }
    }

    /** Elige con lo que está conectado en este momento. Llamar desde `loader`, antes de iniciar el audio. */
    private fun prepareOutput(): Output? {
        val target = outputChoice.pick(findOutputs(), lostOutput)
        requestedOutput = target
        NativeEngine.setOutputDevice(target?.id ?: -1)
        return target
    }

    private fun refreshOutputs() {
        lastOutput = null
        outputs = findOutputs()
    }

    private fun findOutputs() = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map(::describe)

    private fun findUsb(): List<UsbItem> {
        val devices = usbManager?.deviceList?.values.orEmpty()
        if (devices.isEmpty()) return emptyList()
        @Suppress("DEPRECATION") // Las variantes nuevas exigen API 33.
        val midiKeys = midiManager?.devices.orEmpty().filter { it.outputPortCount > 0 }
            .mapNotNull { it.properties.getParcelable<UsbDevice>(MidiDeviceInfo.PROPERTY_USB_DEVICE)?.deviceName }
        val audioReady = outputs.any { it.kind == Output.Kind.USB }
        return devices.map { device ->
            fun has(subclass: Int) = (0 until device.interfaceCount).map(device::getInterface)
                .any { it.interfaceClass == UsbConstants.USB_CLASS_AUDIO && it.interfaceSubclass == subclass }
            UsbItem(device.deviceName, device.productName ?: "USB %04x:%04x".format(device.vendorId, device.productId),
                midiReady = if (has(MIDI_STREAMING)) device.deviceName in midiKeys else null,
                audioReady = if (has(AUDIO_STREAMING)) audioReady else null)
        }
    }

    /** Nombre y tipo del dispositivo por el que Android dice que sale el audio. Se consulta solo si cambia. */
    fun output(deviceId: Int): Output {
        lastOutput?.let { (id, output) -> if (id == deviceId) return output }
        return findOutput(deviceId).also { if (it.kind != Output.Kind.UNKNOWN) lastOutput = deviceId to it }
    }

    private fun findOutput(deviceId: Int) =
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).find { it.id == deviceId }?.let(::describe)
            ?: Output("Salida desconocida", Output.Kind.UNKNOWN, deviceId)

    private fun describe(device: AudioDeviceInfo): Output {
        val name = device.productName.toString()
        return when (device.type) {
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY ->
                Output(name, Output.Kind.USB, device.id)
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_LINE_ANALOG ->
                Output("Jack", Output.Kind.WIRED, device.id)
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> Output("Altavoz", Output.Kind.SPEAKER, device.id)
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET ->
                Output("Bluetooth: $name", Output.Kind.OTHER, device.id)
            else -> Output(name, Output.Kind.OTHER, device.id)
        }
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

    /** Si no se pudo abrir o dejó de leerse, reintenta mientras siga conectado. */
    private fun recoverMidi(status: NativeEngine.Status) {
        if (midiDevice != null && !status.midiOpen) disconnect()
        if (midiInfo == null) @Suppress("DEPRECATION") midiManager?.let { pick(it.devices) }?.let(::open)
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
                if (info.id == midiInfo?.id) { midiInfo = null; midiFailure() }
            } else if (NativeEngine.openMidi(device, 0)) {
                midiDevice = device
                midiFailed = false
                midiName = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "Teclado MIDI"
                log.add(HealthMonitor.MIDI, "conectado: $midiName")
            } else {
                device.close()
                midiInfo = null
                midiFailure()
            }
        }, main)
    }

    private fun midiFailure() {
        if (!midiFailed) log.add(HealthMonitor.MIDI, "NO SE PUDO ABRIR el teclado; reintentando")
        midiFailed = true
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
        private const val LOAD_TAG = "LiveKeysLoad"
        // Subclases USB de la clase audio.
        private const val AUDIO_STREAMING = 2
        private const val MIDI_STREAMING = 3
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
