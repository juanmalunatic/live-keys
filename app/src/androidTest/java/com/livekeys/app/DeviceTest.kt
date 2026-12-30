package com.livekeys.app

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.media.midi.MidiDeviceInfo
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** L1: toda la ruta en Android, sin la pantalla (que sería otro lector del estado). */
@RunWith(AndroidJUnit4::class)
class DeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var session: Session

    @Before fun setUp() {
        instrumentation.runOnMainSync { session = Session.get(instrumentation.targetContext) }
        waitFor("banco y audio") { it.soundFontLoaded && it.audioRunning }
        waitFor("teclado virtual") { it.midiOpen }
        NativeEngine.setGain(0.5f)
        assertTrue(NativeEngine.selectTone(0, 0, 127))
        NativeEngine.panic()
        waitFor("silencio inicial") { it.activeVoices == 0 && it.peak < 1e-4f }
    }

    @After fun tearDown() = NativeEngine.panic()

    private fun waitFor(what: String, timeout: Long = 8000, condition: (NativeEngine.Status) -> Boolean): NativeEngine.Status {
        val end = SystemClock.elapsedRealtime() + timeout
        while (SystemClock.elapsedRealtime() < end) {
            NativeEngine.takeStatus()?.let { if (condition(it)) return it }
            SystemClock.sleep(20)
        }
        throw AssertionError("No ocurrió: $what")
    }

    @Test fun audioAvanzaEnTiempoReal() {
        val first = waitFor("audio") { it.audioRunning }
        SystemClock.sleep(2000)
        val second = waitFor("audio") { it.audioRunning }
        val seconds = (second.framesRendered - first.framesRendered) / second.sampleRate.toDouble()
        assertEquals(2.0, seconds, 0.4)
        assertEquals(0, second.renderErrors)
    }

    @Test fun notaDelTecladoSuenaYTermina() {
        assertTrue(VirtualKeyboard.send(0x90, 60, 100))
        val on = waitFor("nota") { it.heldNotes == 1 && it.peak > 0.01f }
        assertTrue(on.activeVoices > 0)
        VirtualKeyboard.send(0x80, 60, 0)
        waitFor("silencio") { it.heldNotes == 0 && it.activeVoices == 0 && it.peak < 1e-4f }
    }

    @Test fun pedalSostiene() {
        VirtualKeyboard.send(0xB0, 64, 127, 0x90, 60, 100, 0x80, 60, 0)
        waitFor("pedal") { it.sustain && it.heldNotes == 0 && it.peak > 0.01f }
        SystemClock.sleep(500)
        waitFor("sigue sonando") { it.peak > 0.01f }
        VirtualKeyboard.send(0xB0, 64, 0)
        waitFor("silencio") { it.activeVoices == 0 }
    }

    @Test fun panicoRecuperaElSonidoYLaPantallaDiceQuienLoCallo() {
        assertTrue(NativeEngine.selectTone(0, 0, 90))
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        for ((control, reason) in listOf(11 to "Expresión en cero", 7 to "Volumen en cero")) {
            VirtualKeyboard.send(0xB0, control, 0)
            waitFor(reason) { it.mutedBy == reason }
            val activity = instrumentation.startActivitySync(intent)
            // Abrir la pantalla no debe reponer el control por su cuenta.
            VirtualKeyboard.send(0xB0, control, 0)
            val shown = { find(activity.window.decorView) { it is TextView && it.text.startsWith("$reason\nToca PÁNICO") } != null }
            val end = SystemClock.elapsedRealtime() + 3000
            while (!shown() && SystemClock.elapsedRealtime() < end) SystemClock.sleep(50)
            assertTrue("La pantalla no dice «$reason»", shown())
            instrumentation.runOnMainSync { activity.finish() }
            instrumentation.waitForIdleSync()
            NativeEngine.panic()
            waitFor("controles repuestos") { it.mutedBy == null && it.expression == 127 }
            VirtualKeyboard.send(0x90, 60, 100)
            waitFor("vuelve a sonar") { it.peak > 0.01f }
            VirtualKeyboard.send(0x80, 60, 0)
        }
    }

    @Test fun historialAnotaSilencioSoloSiSeToca() {
        val events = mutableListOf<String>()
        val monitor = HealthMonitor { _, message -> events += message }
        var now = 0L
        fun read(notes: Long, mutedBy: String?): List<String> {
            now += 500
            events.clear()
            monitor.update(now, HealthMonitor.Reading(true, "Scarlett", "", "", now, 0, 0, 0.1f, true, notes = notes, mutedBy = mutedBy))
            return events.toList()
        }
        read(0, null)
        repeat(3) { assertEquals(emptyList<String>(), read(0, "Expresión en cero")) }
        assertEquals(listOf("SILENCIO: Expresión en cero y se está tocando"), read(1, "Expresión en cero"))
        assertEquals("Una sola vez", emptyList<String>(), read(2, "Expresión en cero"))
        assertEquals(listOf("el sonido volvió"), read(3, null))
    }

    @Test fun notaSostenidaSigueIgualAlCambiarDeTono() {
        // Sonido 1: solo izquierda. Sonido 2: solo derecha.
        assertTrue(NativeEngine.selectTone(0, 1, 100))
        VirtualKeyboard.send(0x90, 60, 100)
        waitFor("nota") { it.heldNotes == 1 && it.peakLeft > 0.01f }
        SystemClock.sleep(300)
        NativeEngine.takeStatus()
        SystemClock.sleep(300)
        val before = NativeEngine.takeStatus()!!.peakLeft
        assertTrue(NativeEngine.selectTone(0, 2, 30))
        SystemClock.sleep(300)
        NativeEngine.takeStatus()
        SystemClock.sleep(300)
        val after = NativeEngine.takeStatus()!!
        assertEquals(before, after.peakLeft, before * 0.05f)
        assertTrue(after.peakRight < 1e-4f)
        VirtualKeyboard.send(0x90, 64, 100)
        waitFor("tono nuevo") { it.peakRight > 1e-3f }
        VirtualKeyboard.send(0x80, 60, 0, 0x80, 64, 0)
        waitFor("silencio") { it.heldNotes == 0 && it.activeVoices == 0 && it.peak < 1e-4f }
    }

    @Test fun rafagaDeCambiosNoCuelgaNotas() {
        for (i in 0 until 1000) {
            val key = 36 + i % 60
            VirtualKeyboard.send(0x90, key, 100)
            assertTrue(NativeEngine.selectTone(0, i % 6, 127))
            VirtualKeyboard.send(0x80, key, 0)
            if (i % 10 == 0) SystemClock.sleep(5)
        }
        waitFor("silencio") { it.heldNotes == 0 && it.activeVoices == 0 && it.peak < 1e-4f }
    }

    @Test fun reiniciarAudioRecuperaElSonido() {
        NativeEngine.stopAudio()
        waitFor("detenido") { !it.audioRunning }
        session.restartAudio()
        waitFor("reiniciado") { it.audioRunning }
        NativeEngine.testNote(60, 100)
        val status = waitFor("nota de prueba") { it.peak > 0.01f }
        assertEquals("La prueba no debe contar como MIDI", 0, status.heldNotes)
        NativeEngine.testNote(60, 0)
        waitFor("silencio") { it.activeVoices == 0 }
    }

    @Test fun bancoInvalidoConservaElAnterior() {
        assertNotNull(NativeEngine.loadSoundFont("/no/existe.sf2"))
        waitFor("audio de vuelta") { it.audioRunning && it.soundFontLoaded }
        assertTrue(NativeEngine.selectTone(0, 0, 127))
        NativeEngine.testNote(60, 100)
        waitFor("sonido") { it.peak > 0.01f }
        NativeEngine.testNote(60, 0)
    }

    @Test fun buferSeAjustaSinCortarElAudio() {
        val before = waitFor("audio") { it.audioRunning }
        NativeEngine.setBufferBursts(4)
        val after = waitFor("búfer nuevo") { it.bufferFrames == 4 * it.framesPerBurst }
        assertTrue(after.framesRendered >= before.framesRendered)
        NativeEngine.setBufferBursts(session.bufferBursts)
        waitFor("carga medida") { it.load > 0f }
    }

    @Test fun tonoCambiaAlApoyarElDedoYLaAppQuedaProtegida() {
        val previous = session.songs.activeTone
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val activity = instrumentation.startActivitySync(intent)
        val target = (previous + 1) % 4
        val name = session.songs.song.tones[target].name
        val button = find(activity.window.decorView) { it is TextView && it.text.toString() == name }!!
        val now = SystemClock.uptimeMillis()
        instrumentation.runOnMainSync {
            button.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 10f, 10f, 0))
            assertEquals(target, session.songs.activeTone)
            session.songs.activeTone = previous
        }
        val manager = activity.getSystemService(ActivityManager::class.java)
        @Suppress("DEPRECATION") // Sigue informando los servicios propios.
        val protectedNow = { manager.getRunningServices(10).any { it.service.className == PlaybackService::class.java.name && it.foreground } }
        val end = SystemClock.elapsedRealtime() + 3000
        while (!protectedNow() && SystemClock.elapsedRealtime() < end) SystemClock.sleep(50)
        assertTrue("Sin servicio en primer plano", protectedNow())
        instrumentation.runOnMainSync { activity.finish() }
        instrumentation.waitForIdleSync()
    }

    private fun waitForLog(from: Int, text: String) {
        val end = SystemClock.elapsedRealtime() + 8000
        while (SystemClock.elapsedRealtime() < end) {
            if (text in session.log.read().substring(from)) return
            SystemClock.sleep(50)
        }
        throw AssertionError("El historial no dice «$text»:\n${session.log.read().substring(from)}")
    }

    @Test fun historialRegistraCorteYRegresoDeLaSalida() {
        SystemClock.sleep(600) // Que el vigilante haya visto la salida activa.
        val from = session.log.read().length
        NativeEngine.stopAudio()
        waitForLog(from, "SALIDA: DETENIDA")
        session.restartAudio()
        waitForLog(from, "SALIDA: activa")
    }

    @Test fun historialRegistraTecladoDesconectado() {
        val from = session.log.read().length
        val keyboard = ComponentName(instrumentation.targetContext, VirtualKeyboard::class.java)
        val packages = instrumentation.targetContext.packageManager
        try {
            packages.setComponentEnabledSetting(keyboard, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            waitForLog(from, "MIDI: DESCONECTADO")
        } finally {
            packages.setComponentEnabledSetting(keyboard, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP)
        }
        waitForLog(from, "MIDI: conectado")
        waitFor("teclado de vuelta") { it.midiOpen }
    }

    @Test fun vigilanteDistingueCadaFalla() {
        val events = mutableListOf<String>()
        val monitor = HealthMonitor { link, message -> events += "$link: $message" }
        var now = 0L
        var frames = 0L
        fun read(running: Boolean = true, output: String = "Scarlett", advance: Boolean = true, xruns: Int = 0,
                 errors: Long = 0, load: Float = 0.1f, midi: Boolean? = true): List<String> {
            now += 500
            if (advance) frames += 100
            events.clear()
            monitor.update(now, HealthMonitor.Reading(running, output, "48000 Hz", "motivo", frames, xruns, errors, load, midi))
            return events.toList()
        }
        assertEquals(listOf("SALIDA: activa: Scarlett · 48000 Hz"), read())
        assertEquals(emptyList<String>(), read())
        assertEquals(listOf("SALIDA: cambió de Scarlett a Altavoz"), read(output = "Altavoz"))
        assertEquals(listOf("SALIDA: CORTES: 2"), read(output = "Altavoz", xruns = 2))
        assertEquals("Los cortes seguidos se agrupan", emptyList<String>(), read(output = "Altavoz", xruns = 5))
        repeat(8) { read(output = "Altavoz", xruns = 5) }
        assertEquals(listOf("SALIDA: CORTES: 3"), read(output = "Altavoz", xruns = 5))
        assertEquals(listOf("SONIDO: CARGA ALTA: 90 %"), read(output = "Altavoz", xruns = 5, load = 0.9f))
        assertEquals(listOf("SONIDO: carga normal"), read(output = "Altavoz", xruns = 5))
        assertEquals(listOf("SONIDO: ERROR del sinte (1)"), read(output = "Altavoz", xruns = 5, errors = 1))
        assertEquals(listOf("MIDI: DEJÓ DE LEER el teclado"), read(output = "Altavoz", xruns = 5, errors = 1, midi = false))
        read(output = "Altavoz", xruns = 5, errors = 1, advance = false)
        assertEquals(listOf("SALIDA: CONGELADA: Android dejó de pedir audio"), read(output = "Altavoz", xruns = 5, errors = 1, advance = false))
        assertEquals(listOf("SALIDA: DETENIDA: motivo"), read(running = false, errors = 1))
    }

    private fun temporaryDirectory() = File(instrumentation.targetContext.cacheDir, "prueba-${System.nanoTime()}").apply { mkdirs() }

    @Test fun historialNoCreceSinLimite() {
        val directory = temporaryDirectory()
        val log = EventLog(directory, maxBytes = 1000)
        repeat(500) { log.add("APP", "evento $it") }
        val text = log.read()
        assertTrue(text.length < 3000)
        assertTrue("evento 499" in text)
        directory.deleteRecursively()
    }

    @Test fun cancionesSobrevivenAUnArchivoDanado() {
        val directory = temporaryDirectory()
        val file = File(directory, "canciones.json")
        Songs(directory).apply {
            assertEquals(null, loadProblem)
            song.name = "Mi canción"
            assertTrue(save())
            assertTrue(save())
        }
        file.writeText(file.readText().take(50)) // Escritura cortada a la mitad.
        Songs(directory).apply {
            assertNotNull(loadProblem)
            assertEquals("Mi canción", song.name)
            assertTrue(save())
        }
        Songs(directory).apply { assertEquals(null, loadProblem); assertEquals("Mi canción", song.name) }
        assertTrue(File(directory, "canciones-dañado.json").exists())
        assertTrue(file.delete()) // Como si muriera entre los dos pasos del guardado.
        assertEquals("Mi canción", Songs(directory).song.name)
        directory.deleteRecursively()
    }

    @Test fun exportarEImportarDejaTodoIgual() {
        val first = temporaryDirectory()
        val second = temporaryDirectory()
        val original = Songs(first).apply {
            add("Otra")
            song.tones[2].apply { name = "Piano ñ"; bank = 3; program = 7; volume = 42 }
        }
        val copy = Songs(second).apply { masterVolume = 33; import(Songs.parse(original.export())); save() }
        val loaded = Songs(second)
        fun songsOf(s: Songs) = s.songs.map { song -> song.name to song.tones.map { listOf(it.name, it.bank, it.program, it.volume) } }
        assertEquals(songsOf(original), songsOf(copy))
        assertEquals(songsOf(original), songsOf(loaded))
        assertEquals("Importar no cambia el volumen", 33, loaded.masterVolume)
        for (bad in listOf("", "{}", "hola", original.export().take(100), """{"version":1,"canciones":[]}""",
            """{"version":1,"canciones":[{"nombre":"x","tonos":[]}]}""", original.export().replace("\"version\": 1", "\"version\": 2"))) {
            assertTrue("Aceptó: $bad", runCatching { Songs.parse(bad) }.isFailure)
        }
        first.deleteRecursively()
        second.deleteRecursively()
    }

    @Test fun tecladoFisicoTienePrioridad() {
        val keyboard = Session.midiRank(MidiDeviceInfo.TYPE_USB, hasUsbDevice = true)
        val computer = Session.midiRank(MidiDeviceInfo.TYPE_USB, hasUsbDevice = false)
        val virtual = Session.midiRank(MidiDeviceInfo.TYPE_VIRTUAL, hasUsbDevice = false)
        assertTrue(keyboard < computer && computer < virtual)
    }

    private val scarlett = Output("Scarlett", Output.Kind.USB, 5)
    private val jack = Output("Jack", Output.Kind.WIRED, 4)
    private val speaker = Output("Altavoz", Output.Kind.SPEAKER, 3)

    @Test fun salidaSeEligePorPrioridadONoSeElige() {
        val bluetooth = Output("BT", Output.Kind.OTHER, 9)
        val all = listOf(bluetooth, speaker, jack, scarlett)
        assertEquals(scarlett, OutputChoice.AUTO.pick(all))
        assertEquals(jack, OutputChoice.AUTO.pick(all - scarlett))
        assertEquals(speaker, OutputChoice.AUTO.pick(listOf(bluetooth, speaker)))
        assertEquals(jack, OutputChoice.WIRED.pick(all))
        assertEquals("Pedir USB nunca cae al altavoz", null, OutputChoice.USB.pick(all - scarlett))
        // Perdida la Scarlett no se va a otro lado, aunque la elección sea automática.
        assertEquals(null, OutputChoice.AUTO.pick(all - scarlett, lost = scarlett))
        val back = scarlett.copy(id = 77) // Android le da otro id al volver.
        assertEquals(back, OutputChoice.AUTO.pick(listOf(speaker, back), lost = scarlett))
        val spare = Output("Otra interfaz", Output.Kind.USB, 78)
        assertEquals("Sirve una de repuesto", spare, OutputChoice.AUTO.pick(listOf(speaker, spare), lost = scarlett))
    }

    @Test fun recuadroDeSalidaDiceQuePasaYQueHacer() {
        fun alert(advancing: Boolean, current: Output, requested: Output?, best: Output?, lost: Output? = null) =
            OutputView.of(advancing, current, requested, best, lost, OutputChoice.USB)
        assertEquals(OutputView.Alert.NONE, alert(true, scarlett, scarlett, scarlett).alert)
        assertEquals(OutputView.Alert.BETTER_AVAILABLE, alert(true, speaker, speaker, scarlett).alert)
        assertEquals(OutputView.Alert.WRONG, alert(true, speaker, scarlett, scarlett).alert)
        val lost = alert(false, speaker, scarlett, null, scarlett)
        assertEquals("SE PERDIÓ Scarlett", lost.title)
        assertEquals("Reconéctala: vuelve sola", lost.detail)
        assertEquals("Esperando: interfaz USB", alert(false, speaker, null, null).detail)
    }

    @Test fun salidaPerdidaSeRecuperaSolaYEnSilencio() {
        val from = session.log.read().length
        VirtualKeyboard.send(0x90, 60, 100)
        waitFor("nota") { it.peak > 0.01f }
        // El emulador no deja desconectar una salida: se simula el aviso de Android, no la recuperación.
        instrumentation.runOnMainSync { session.outputLost(session.requestedOutput!!) }
        waitForLog(from, "SALIDA: RECUPERADA")
        val status = waitFor("salida de vuelta") { it.audioRunning }
        assertEquals("Vuelve sin notas colgadas", 0, status.heldNotes)
        SystemClock.sleep(200)
        NativeEngine.takeStatus()
        SystemClock.sleep(200)
        assertEquals(0f, NativeEngine.takeStatus()!!.peak)
        VirtualKeyboard.send(0x90, 64, 100)
        waitFor("se puede tocar") { it.peak > 0.01f }
        VirtualKeyboard.send(0x80, 64, 0)
    }

    @Test fun salidaElegidaQueNoEstaQuedaEnSilencio() {
        val previous = session.outputChoice
        try {
            instrumentation.runOnMainSync { session.chooseOutput(OutputChoice.USB) }
            waitFor("silencio sin USB") { !it.audioRunning }
            val end = SystemClock.elapsedRealtime() + 3000 // Cerrar el stream toma un momento.
            while ("elegida no está" !in NativeEngine.audioError() && SystemClock.elapsedRealtime() < end) SystemClock.sleep(20)
            assertTrue(NativeEngine.audioError(), "elegida no está" in NativeEngine.audioError())
        } finally {
            instrumentation.runOnMainSync { session.chooseOutput(OutputChoice.AUTO) }
        }
        val status = waitFor("salida de vuelta") { it.audioRunning }
        assertEquals("Android dio la salida pedida", session.requestedOutput!!.id, status.outputDeviceId)
        instrumentation.runOnMainSync { if (previous != OutputChoice.AUTO) session.chooseOutput(previous) }
    }

    @Test fun conexionesSeparanCableDeDisponible() {
        val events = mutableListOf<String>()
        val connections = Connections { link, message -> events += "$link: $message" }
        var now = 0L
        fun step(vararg items: UsbItem): List<String> { now += 1000; events.clear(); connections.update(now, items.toList()); return events.toList() }
        fun piano(ready: Boolean) = UsbItem("a", "Casio", midiReady = ready, audioReady = null)
        fun box(ready: Boolean) = UsbItem("b", "Scarlett", midiReady = null, audioReady = ready)
        assertEquals("🎹 no conectado\n🎛️ no conectada" to null, connections.view(null, listOf(speaker)))
        assertEquals(listOf("USB: en el cable: Casio (MIDI)"), step(piano(false)))
        assertTrue(connections.view(null, emptyList()).first.startsWith("🎹 Casio…"))
        assertEquals(listOf("USB: disponible: Casio"), step(piano(true)))
        step(piano(true), box(true))
        assertEquals("🎹 Casio ✓\n🎛️ Scarlett ✓" to Connections.Link.READY, connections.view("Casio", listOf(speaker, scarlett)))
        repeat(3) { assertEquals(emptyList<String>(), step(piano(false), box(true))) }
        assertTrue(step(piano(false), box(true)).single().startsWith("USB: NO DISPONIBLE como teclado: Casio"))
        // Aunque haya otro teclado (el virtual), el físico sin acceso debe verse.
        val (text, state) = connections.view("Teclado virtual", listOf(scarlett))
        assertTrue("Casio: NO DISPONIBLE" in text)
        assertEquals(Connections.Link.UNAVAILABLE, state)
        assertEquals(listOf("USB: SALIÓ del cable: Scarlett"), step(piano(false)))
        assertEquals(listOf("USB: disponible: Casio"), step(piano(true)))
    }

    @Test fun historialDejaConstanciaDeQueTodoFueBien() {
        val events = mutableListOf<String>()
        val monitor = HealthMonitor { _, message -> events += message }
        fun read(second: Int, notes: Long, presented: Long, wanted: String? = null) = monitor.update(second * 1000L, HealthMonitor.Reading(
            true, "Scarlett", "", "", second.toLong(), 0, 0, 0.12f, true, wanted, notes, presented, 21f))
        for (s in 0..60) read(s, s.toLong(), s.toLong())
        assertEquals("minuto bien: 60 notas hacia Scarlett · cortes 0 · carga máxima 12 % · latencia estimada 21 ms", events.last())
        events.clear()
        for (s in 61..120) read(s, 60, s.toLong())
        assertTrue("Sin tocar no hay nada que anotar", events.isEmpty())
        for (s in 121..125) read(s, 60, 120)
        assertEquals(listOf("NO LLEGA: Android no informa avance hacia Scarlett"), events.toList())
        read(126, 60, 126, wanted = "Otra")
        assertTrue(events.any { it.startsWith("Android NO DIO la salida pedida (Otra)") })
    }

    @Test fun probarFuncionaAlVolverAEntrar() {
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        repeat(2) { entry ->
            val activity = instrumentation.startActivitySync(intent)
            val button = find(activity.window.decorView) { it is TextView && it.text.toString() == "Probar" } as TextView
            instrumentation.runOnMainSync { button.performClick() }
            val end = SystemClock.elapsedRealtime() + 3000
            while (!button.text.startsWith("✓") && SystemClock.elapsedRealtime() < end) SystemClock.sleep(50)
            assertTrue("Entrada ${entry + 1}: Probar dice «${button.text}»", button.text.startsWith("✓"))
            instrumentation.runOnMainSync { activity.finish() }
            instrumentation.waitForIdleSync()
        }
    }

    private fun find(view: View, condition: (View) -> Boolean): View? =
        if (condition(view)) view
        else (view as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it), condition) } }
}
