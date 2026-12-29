package com.livekeys.app

import android.app.ActivityManager
import android.content.Intent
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

    @Test fun tecladoFisicoTienePrioridad() {
        val keyboard = Session.midiRank(MidiDeviceInfo.TYPE_USB, hasUsbDevice = true)
        val computer = Session.midiRank(MidiDeviceInfo.TYPE_USB, hasUsbDevice = false)
        val virtual = Session.midiRank(MidiDeviceInfo.TYPE_VIRTUAL, hasUsbDevice = false)
        assertTrue(keyboard < computer && computer < virtual)
    }

    @Test fun salidaSoloAlertaSiSeCortaOSePierdeLaInterfaz() {
        val speaker = Session.Output("Altavoz", Session.Output.Kind.SPEAKER)
        val usb = Session.Output("Scarlett", Session.Output.Kind.USB)
        val monitor = OutputMonitor()
        assertEquals(OutputMonitor.Alert.NONE, monitor.update(true, speaker).alert)
        assertEquals(OutputMonitor.Alert.NONE, monitor.update(true, usb).alert)
        assertEquals(OutputMonitor.Alert.STOPPED, monitor.update(false, speaker).alert)
        assertEquals(OutputMonitor.Alert.USB_LOST, monitor.update(true, speaker).alert)
        assertEquals(OutputMonitor.Alert.NONE, monitor.update(true, usb).alert) // Volvió sola.
        assertEquals(OutputMonitor.Alert.USB_LOST, monitor.update(true, speaker).alert)
        monitor.acknowledge()
        assertEquals(OutputMonitor.Alert.NONE, monitor.update(true, speaker).alert)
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
