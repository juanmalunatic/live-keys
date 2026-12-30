package com.livekeys.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.text.SpannableString
import android.text.TextUtils
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

object Colors {
    val BACKGROUND = Color.rgb(12, 16, 22)
    val PANEL = Color.rgb(30, 40, 54)
    val TRACK = Color.rgb(58, 74, 96)
    val ACCENT = Color.rgb(74, 158, 230)
    val ON_ACCENT = Color.rgb(8, 14, 22)
    val TEXT = Color.rgb(235, 241, 248)
    val OK = Color.rgb(46, 125, 72)
    val WARNING = Color.rgb(166, 104, 10)
    val ERROR = Color.rgb(183, 40, 40)
}

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var session: Session
    private val songs get() = session.songs

    private lateinit var fader: VolumeFader
    private lateinit var songButton: TextView
    private lateinit var testButton: TextView
    private lateinit var toneButtons: List<TextView>
    private lateinit var linkCell: TextView
    private lateinit var midiCell: TextView
    private lateinit var soundCell: TextView
    private lateinit var outputCell: TextView

    private var outputAlert = OutputView.Alert.NONE
    private var lastFrames = 0L
    private var framesAdvancedAt = 0L
    private var lastNotes = 0L
    private var lastNoteAt = 0L
    private var lastStatus: NativeEngine.Status? = null
    private var worstLoad = 0f
    /** Pico observado durante la prueba en curso; null si no hay ninguna. */
    private var testPeak: Float? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        session = Session.get(this)
        setContentView(buildLayout())
        window.insetsController?.run {
            hide(WindowInsets.Type.systemBars())
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        session.onBankLoaded = ::bankLoaded
        showSong()
        // Al recrear la pantalla el banco ya puede estar cargado.
        if (savedInstanceState == null) songs.loadProblem?.let { alert("Canciones", it) }
        if (!session.loading) bankLoaded()
    }

    private fun save() {
        if (songs.save()) return
        session.log.add(HealthMonitor.APP, "NO SE PUDIERON GUARDAR las canciones")
        toast("No se pudieron guardar las canciones. Revisa el espacio libre del teléfono.")
    }

    override fun onDestroy() {
        if (session.onBankLoaded == ::bankLoaded) session.onBankLoaded = {} // La nueva ya pudo registrarse.
        if (isFinishing) stopService(Intent(this, PlaybackService::class.java))
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        startForegroundService(Intent(this, PlaybackService::class.java))
        handler.post(poll)
    }
    override fun onStop() { handler.removeCallbacks(poll); save(); super.onStop() }

    // --- Pantalla

    private fun buildLayout(): View {
        fader = VolumeFader(this).apply {
            value = songs.masterVolume
            onChange = { songs.masterVolume = it; applyVolume() }
            onRelease = { save() }
        }
        songButton = button("", 26f, Colors.PANEL) { chooseSong() }.apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
        }
        toneButtons = List(4) { index -> button("", 30f, Colors.PANEL) { selectTone(index) }.onPress() }
        testButton = button("Probar", 20f, Colors.ACCENT, Colors.ON_ACCENT) { test() }
        linkCell = cell { chooseHelp() }
        midiCell = cell { chooseHelp() }
        soundCell = cell { chooseHelp() }
        outputCell = cell { outputTapped() }.apply { maxLines = 4 }

        val center = column(
            songButton to 1f,
            row(toneButtons[0] to 1f, toneButtons[1] to 1f) to 1.9f,
            row(toneButtons[2] to 1f, toneButtons[3] to 1f) to 1.9f,
            row(linkCell to 1.25f, midiCell to 0.8f, soundCell to 1f, outputCell to 1f) to 1.35f,
        )
        val right = column(
            button("Editar", 20f, Colors.TRACK) { editTone() } to 1f,
            testButton to 1f,
            button("Config", 20f, Colors.TRACK) { config() } to 1f,
            button("PÁNICO", 20f, Colors.ERROR) { NativeEngine.panic(); session.log.add(HealthMonitor.APP, "PÁNICO") }.onPress() to 1f,
        )
        return row(fader to 1f, center to 7f, right to 1.5f).apply {
            setBackgroundColor(Colors.BACKGROUND)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            // Evita la cámara y las esquinas curvas.
            setOnApplyWindowInsetsListener { view, insets ->
                val cutout = insets.displayCutout
                view.setPadding(dp(8) + (cutout?.safeInsetLeft ?: 0), dp(8),
                    dp(8) + (cutout?.safeInsetRight ?: 0), dp(8))
                insets
            }
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun shape(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(10).toFloat() }

    private fun button(label: String, size: Float, color: Int, textColor: Int = Colors.TEXT, action: () -> Unit) =
        TextView(this).apply {
            text = label
            textSize = size
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(textColor)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = shape(color)
            isClickable = true
            isSoundEffectsEnabled = false // El "tic" de Android saldría por la misma salida que la música.
            setOnClickListener { action() }
        }

    /** Actúa al apoyar el dedo, no al levantarlo. Para lo que se usa tocando. */
    private fun TextView.onPress() = apply {
        setOnTouchListener { view, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) view.performClick()
            true
        }
    }

    private fun cell(action: () -> Unit) = button("", 14f, Colors.PANEL, action = action).apply { maxLines = 3 }

    private fun row(vararg views: Pair<View, Float>) = linear(LinearLayout.HORIZONTAL, views)
    private fun column(vararg views: Pair<View, Float>) = linear(LinearLayout.VERTICAL, views)
    private fun linear(direction: Int, views: Array<out Pair<View, Float>>) = LinearLayout(this).apply {
        orientation = direction
        val horizontal = direction == LinearLayout.HORIZONTAL
        for ((view, weight) in views) {
            val fill = LinearLayout.LayoutParams.MATCH_PARENT
            val params = LinearLayout.LayoutParams(if (horizontal) 0 else fill, if (horizontal) fill else 0, weight)
            if (view !is LinearLayout) params.setMargins(dp(4), dp(4), dp(4), dp(4))
            addView(view, params)
        }
    }

    // --- Canciones y tonos

    private fun showSong() {
        songButton.text = "${songs.song.name}  ▾"
        toneButtons.forEachIndexed { i, view ->
            val active = i == songs.activeTone
            view.text = songs.song.tones[i].name
            view.background = shape(if (active) Colors.ACCENT else Colors.PANEL)
            view.setTextColor(if (active) Colors.ON_ACCENT else Colors.TEXT)
            view.isSelected = active
        }
    }

    private fun selectTone(index: Int) {
        songs.activeTone = index
        if (!session.loading) applyTone(songs.song.tones[index]) // Si carga, se aplica al terminar.
        showSong()
    }

    private fun applyTone(tone: Tone) {
        if (!NativeEngine.selectTone(tone.bank, tone.program, tone.volume * 127 / 100)) {
            toast("El banco no tiene el sonido de «${tone.name}». Elige otro en Editar.")
        }
    }

    private fun applyVolume() {
        // Curva cuadrática: se acerca más a cómo se percibe el volumen.
        val level = songs.masterVolume / 100f
        NativeEngine.setGain(level * level)
    }

    private fun bankLoaded() {
        applyVolume()
        selectTone(songs.activeTone)
        session.bankError?.let { alert("No se cargó el banco", it) }
    }

    private fun chooseSong() {
        val names = songs.songs.map { it.name } + "+ Nueva canción"
        AlertDialog.Builder(this).setTitle("Canción").setItems(names.toTypedArray()) { _, i ->
            if (i == songs.songs.size) songs.add("Canción ${i + 1}") else songs.current = i
            save()
            selectTone(0)
        }.show()
    }

    private fun editTone() {
        if (session.loading) return
        val tone = songs.song.tones[songs.activeTone]
        val songName = field(songs.song.name)
        val toneName = field(tone.name)
        val presets = NativeEngine.listPresets()
        var preset = presets.find { it.bank == tone.bank && it.program == tone.program }
        val volume = SeekBar(this).apply { max = 100; progress = tone.volume }
        volume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) { NativeEngine.setToneVolume(value * 127 / 100) }
            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        })
        val presetButton = button(preset?.name ?: "Elegir sonido", 18f, Colors.TRACK) {}
        presetButton.setOnClickListener {
            AlertDialog.Builder(this).setTitle("Sonido del banco")
                .setItems(presets.map { "${it.bank}:${it.program}  ${it.name}" }.toTypedArray()) { _, i ->
                    preset = presets[i]
                    presetButton.text = presets[i].name
                    listen(preset, volume.progress)
                }.show()
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
            fun add(label: String, view: View) {
                addView(TextView(context).apply { text = label })
                addView(view, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52)))
            }
            add("Canción", songName)
            add("Nombre del tono", toneName)
            add("Sonido", presetButton)
            add("Volumen relativo del tono", volume)
        }
        AlertDialog.Builder(this).setTitle("Editar tono ${songs.activeTone + 1}")
            .setView(android.widget.ScrollView(this).apply { addView(content) })
            .setPositiveButton("Guardar") { _, _ ->
                songs.song.name = songName.text.toString().ifBlank { songs.song.name }
                tone.name = toneName.text.toString().ifBlank { tone.name }
                preset?.let { tone.bank = it.bank; tone.program = it.program }
                tone.volume = volume.progress
                save()
            }
            .setNegativeButton("Cancelar", null)
            .setOnDismissListener { selectTone(songs.activeTone) } // Aplica lo guardado o deshace la escucha.
            .show()
    }

    private fun listen(preset: NativeEngine.Preset?, volume: Int) {
        if (preset != null) NativeEngine.selectTone(preset.bank, preset.program, volume * 127 / 100)
    }

    private fun field(value: String) = EditText(this).apply {
        setText(value)
        isSingleLine = true
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
    }

    // --- Prueba

    private fun test() {
        if (session.loading || testPeak != null) return
        testPeak = 0f
        NativeEngine.testNote(TEST_KEY, 90)
        handler.postDelayed({ NativeEngine.testNote(TEST_KEY, 0) }, 500)
        handler.postDelayed({
            val peak = testPeak ?: 0f
            testPeak = null
            val verdict = testVerdict(peak)
            session.log.add(HealthMonitor.APP, "Probar: ${verdict.first}")
            showVerdict(verdict)
        }, 700)
    }

    /** El resultado se ve en el propio botón: verde si el sinte generó sonido, rojo si no. */
    private fun showVerdict(verdict: Pair<String, Int>) {
        testButton.text = verdict.first
        testButton.textSize = 16f
        testButton.setTextColor(Colors.TEXT)
        testButton.background = shape(verdict.second)
        handler.removeCallbacks(resetTestButton)
        handler.postDelayed(resetTestButton, 3000)
    }

    private val resetTestButton = Runnable {
        testButton.text = "Probar"
        testButton.textSize = 20f
        testButton.setTextColor(Colors.ON_ACCENT)
        testButton.background = shape(Colors.ACCENT)
    }

    private fun testVerdict(peak: Float): Pair<String, Int> {
        val status = lastStatus
        return when {
            status == null || !status.audioRunning || frozen() -> "✗ Salida\ndetenida" to Colors.ERROR
            peak < AUDIBLE && songs.masterVolume == 0 -> "✗ Volumen\nen cero" to Colors.ERROR
            peak < AUDIBLE && status.mutedBy != null -> "✗ ${status.mutedBy}\n${muteFix(status)}" to Colors.ERROR
            peak < AUDIBLE -> "✗ No suena\neste tono" to Colors.ERROR
            else -> "✓ Suena" to Colors.OK
        }
    }

    /** PÁNICO vuelve al volumen guardado del tono: si ese es el que está en cero, no ayuda. */
    private fun muteFix(status: NativeEngine.Status): String {
        val saved = songs.song.tones[songs.activeTone].volume * 127 / 100
        return if (status.volumeIsMuting && saved == status.volume) "Súbelo en Editar" else "Toca PÁNICO"
    }

    // --- Estado por tramo

    private val poll = object : Runnable {
        override fun run() {
            updateStatus()
            handler.postDelayed(this, 100)
        }
    }

    private fun frozen() = SystemClock.elapsedRealtime() - framesAdvancedAt > 500

    private fun updateStatus() {
        val now = SystemClock.elapsedRealtime()
        val status = NativeEngine.takeStatus()
        lastStatus = status
        if (status == null) {
            show(soundCell, "SONIDO\nCargando banco…", Colors.WARNING)
            show(outputCell, "ENVIANDO A\nEn pausa", Colors.PANEL)
            return
        }
        val (links, state) = session.connections.view(session.midiName, session.outputs)
        show(linkCell, links, when (state) {
            Connections.Link.READY -> Colors.OK
            Connections.Link.UNAVAILABLE -> Colors.ERROR
            else -> Colors.PANEL
        })
        if (status.framesRendered != lastFrames) { lastFrames = status.framesRendered; framesAdvancedAt = now }
        if (status.noteOns != lastNotes) { lastNotes = status.noteOns; lastNoteAt = now }
        worstLoad = maxOf(worstLoad, status.load)
        testPeak = testPeak?.let { maxOf(it, status.peak) }

        // Verde solo con evidencia del propio tramo.
        val name = session.midiName
        when {
            name == null || !status.midiOpen -> show(midiCell, "NOTAS\nSin teclado", Colors.ERROR)
            lastNoteAt == 0L -> show(midiCell, "NOTAS\nToca una tecla", Colors.WARNING)
            else -> {
                val seconds = (now - lastNoteAt) / 1000
                val held = if (status.heldNotes > 0) "teclas: ${status.heldNotes}" else "hace ${seconds}s"
                show(midiCell, "NOTAS ✓\n$held", Colors.OK)
            }
        }
        when {
            !status.soundFontLoaded -> show(soundCell, "SONIDO\nSin banco", Colors.ERROR)
            status.peak >= AUDIBLE -> show(soundCell, "SONIDO ✓\n${bar(status.peakLeft)} ${bar(status.peakRight)}", Colors.OK)
            status.mutedBy != null -> show(soundCell, "${status.mutedBy}\n${muteFix(status)}", Colors.WARNING)
            songs.masterVolume == 0 -> show(soundCell, "SONIDO\nVolumen global en cero", Colors.WARNING)
            else -> show(soundCell, "SONIDO\nEn silencio", Colors.PANEL)
        }
        val output = OutputView.of(status.audioRunning && !frozen(), session.output(status.outputDeviceId),
            session.requestedOutput, session.bestOutput, session.lostOutput, session.outputChoice)
        outputAlert = output.alert
        val color = when (output.alert) {
            OutputView.Alert.NONE -> Colors.PANEL
            OutputView.Alert.BETTER_AVAILABLE -> Colors.WARNING
            else -> Colors.ERROR
        }
        val cuts = if (output.alert == OutputView.Alert.NONE && status.xruns > 0) " · cortes: ${status.xruns}" else ""
        show(outputCell, "${output.title}\n${output.detail}$cuts", color)
    }

    /** `text` es "título\ndetalle"; debajo va, en pequeño, el tramo de la cadena que vigila. */
    private fun show(cell: TextView, text: String, color: Int) {
        val chain = when (cell) {
            linkCell -> "🔌 conexiones"
            midiCell -> "🎹 → 📱"
            soundCell -> "📱 → 🎛️"
            else -> "📱 → 🔌"
        }
        // Un aviso de la salida necesita todo el espacio.
        val full = if (cell == outputCell && color != Colors.PANEL) text else "$text\n$chain"
        if (cell.text.toString() == full && cell.tag == color) return
        cell.text = SpannableString(full).apply {
            if (full.length > text.length) setSpan(RelativeSizeSpan(0.9f), text.length + 1, full.length, 0)
        }
        cell.tag = color
        cell.background = shape(color)
    }

    private fun bar(peak: Float): String {
        val filled = (peak.coerceIn(0f, 1f) * METER + 0.5f).toInt()
        return "▮".repeat(filled) + "▯".repeat(METER - filled)
    }

    private fun outputTapped() {
        if (outputAlert == OutputView.Alert.NONE) return chooseHelp()
        session.restartAudio()
    }

    private fun chooseHelp() {
        val status = lastStatus ?: return
        alert("Detalle", """
            MIDI: ${session.midiName ?: "sin teclado"} · ${status.midiMessages} mensajes · ${status.heldNotes} notas pulsadas
            Síntesis: ${status.activeVoices} voces · ${status.renderErrors} errores
            Salida: ${session.output(status.outputDeviceId).name}
            ${status.sampleRate} Hz · ráfaga ${status.framesPerBurst} · búfer ${status.bufferFrames} (${milliseconds(status, status.bufferFrames)} ms)
            Carga máxima del sinte: ${percent(worstLoad)}
            Baja latencia: ${yes(status.lowLatency)} · Exclusivo: ${yes(status.exclusive)}
            Latencia estimada por Android: ${session.playback?.latencyMs?.takeIf { it >= 0 }?.let { "${it.toInt()} ms" } ?: "no informada"}
            Entrega confirmada por Android: ${yes((session.playback?.presentedFrames ?: -1) >= 0)}
            Cortes: ${if (status.xruns < 0) "no informado" else status.xruns}

            La app no puede comprobar la salida física de la interfaz ni los cables.
        """.trimIndent())
    }

    private fun yes(value: Boolean) = if (value) "sí" else "no"

    private fun percent(value: Float) = "${(value * 100).toInt()} %"
    private fun milliseconds(status: NativeEngine.Status, frames: Int) =
        String.format(Locale.ROOT, "%.1f", frames * 1000f / status.sampleRate)

    private fun chooseBuffer() {
        val status = lastStatus?.takeIf { it.audioRunning } ?: return toast("No hay salida de audio activa.")
        val labels = BUFFERS.map { "$it ráfagas · ${milliseconds(status, it * status.framesPerBurst)} ms" }
        AlertDialog.Builder(this).setTitle("Búfer: menos es más rápido, más es más seguro")
            .setSingleChoiceItems(labels.toTypedArray(), BUFFERS.indexOf(session.bufferBursts)) { _, i ->
                session.bufferBursts = BUFFERS[i]
            }
            .setPositiveButton("OK", null).show()
    }

    private fun chooseOutput() {
        val choices = OutputChoice.entries
        AlertDialog.Builder(this).setTitle("Salida de audio")
            .setSingleChoiceItems(choices.map { it.label }.toTypedArray(), choices.indexOf(session.outputChoice)) { dialog, i ->
                session.chooseOutput(choices[i])
                dialog.dismiss()
            }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun config() {
        AlertDialog.Builder(this).setTitle("Config")
            .setItems(arrayOf("Elegir banco SF2", "Salida de audio", "Búfer de audio", "Reiniciar salida de audio", "Historial",
                "Exportar canciones", "Importar canciones", "Detalle técnico")) { _, i ->
                when (i) {
                    0 -> open(PICK_BANK)
                    1 -> chooseOutput()
                    2 -> chooseBuffer()
                    3 -> session.restartAudio()
                    4 -> showLog()
                    5 -> create("live-keys-canciones.json", "application/json", EXPORT_SONGS)
                    6 -> open(IMPORT_SONGS)
                    7 -> chooseHelp()
                }
            }.show()
    }

    private fun showLog() {
        val lines = session.log.read().trim().lines().takeLast(200).reversed().joinToString("\n")
        AlertDialog.Builder(this).setTitle("Historial (lo último arriba)").setMessage(lines)
            .setPositiveButton("OK", null)
            .setNeutralButton("Exportar") { _, _ -> create("live-keys-historial.txt", "text/plain", EXPORT_LOG) }
            .show()
    }

    @Suppress("DEPRECATION") // Suficiente aquí; evita añadir AndroidX.
    private fun open(request: Int) = startActivityForResult(
        Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), request)

    @Suppress("DEPRECATION")
    private fun create(name: String, type: String, request: Int) = startActivityForResult(
        Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type)
            .putExtra(Intent.EXTRA_TITLE, name), request)

    private fun write(uri: Uri, text: String) = session.inBackground({
        contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
    }) { result ->
        toast(if (result.isSuccess) "Exportado." else "No se pudo exportar: ${result.exceptionOrNull()?.message}")
    }

    private fun importSongs(uri: Uri) = session.inBackground({
        Songs.parse(contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() })
    }) { result ->
        if (isFinishing || isDestroyed) return@inBackground
        val imported = result.getOrElse {
            return@inBackground alert("No se importó nada", "El archivo no es válido: ${it.message}")
        }
        AlertDialog.Builder(this).setTitle("¿Reemplazar tus canciones?")
            .setMessage("Se borran: ${songs.songs.joinToString { it.name }}.\nQuedan: ${imported.joinToString { it.name }}.\n\n" +
                "El archivo no incluye el banco SF2: este equipo debe tener el mismo.")
            .setPositiveButton("Reemplazar") { _, _ ->
                songs.import(imported)
                save()
                session.log.add(HealthMonitor.APP, "canciones importadas: ${imported.size}")
                selectTone(0)
            }
            .setNegativeButton("Cancelar", null).show()
    }

    @Deprecated("Suficiente aquí; evita añadir AndroidX.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        when (requestCode) {
            PICK_BANK -> session.loadBank(uri)
            EXPORT_SONGS -> write(uri, songs.export())
            IMPORT_SONGS -> importSongs(uri)
            EXPORT_LOG -> write(uri, session.log.read())
        }
    }

    private fun alert(title: String, message: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK", null).show()
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private companion object {
        const val PICK_BANK = 1
        const val EXPORT_SONGS = 2
        const val IMPORT_SONGS = 3
        const val EXPORT_LOG = 4
        const val TEST_KEY = 60
        const val AUDIBLE = 0.001f
        const val METER = 4 // Segmentos por canal.
        val BUFFERS = listOf(1, 2, 3, 4, 6, 8)
    }
}
