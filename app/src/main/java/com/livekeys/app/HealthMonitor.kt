package com.livekeys.app

/** Convierte lecturas periódicas del estado en eventos para el historial. Solo informa cambios. */
class HealthMonitor(private val log: (link: String, message: String) -> Unit) {
    class Reading(
        val running: Boolean, val output: String, val format: String, val error: String,
        val frames: Long, val xruns: Int, val renderErrors: Long, val load: Float,
        /** Null si no hay teclado; si lo hay, si se está leyendo. */
        val midiReading: Boolean?,
    )

    private var last: Reading? = null
    private var framesAt = 0L
    private var frozen = false
    private var midiStopped = false
    private var overloaded = false
    private var pendingCuts = 0
    private var cutsLoggedAt = Long.MIN_VALUE / 2

    fun update(now: Long, r: Reading) {
        val before = last
        last = r
        when {
            r.running && before?.running != true -> log(OUTPUT, "activa: ${r.output} · ${r.format}")
            !r.running && before?.running != false -> log(OUTPUT, "DETENIDA" + if (r.error.isEmpty()) "" else ": ${r.error}")
            r.running && before != null && r.output != before.output -> log(OUTPUT, "cambió de ${before.output} a ${r.output}")
        }

        if (!r.running || before == null || !before.running || r.frames != before.frames) {
            if (frozen && r.running) log(OUTPUT, "el audio volvió a avanzar")
            frozen = false
            framesAt = now
        } else if (!frozen && now - framesAt >= FROZEN_MS) {
            frozen = true
            log(OUTPUT, "CONGELADA: Android dejó de pedir audio")
        }

        // El contador vuelve a cero con cada stream nuevo.
        if (r.xruns > 0) pendingCuts += r.xruns - (before?.xruns?.takeIf { it in 0..r.xruns } ?: 0)
        if (pendingCuts > 0 && now - cutsLoggedAt >= CUTS_EVERY_MS) {
            log(OUTPUT, "CORTES: $pendingCuts")
            pendingCuts = 0
            cutsLoggedAt = now
        }

        if (before != null && r.renderErrors > before.renderErrors) {
            log(SOUND, "ERROR del sinte (${r.renderErrors - before.renderErrors})")
        }
        if (!overloaded && r.load >= HIGH_LOAD) {
            overloaded = true
            log(SOUND, "CARGA ALTA: ${(r.load * 100).toInt()} %")
        } else if (overloaded && r.load < NORMAL_LOAD) {
            overloaded = false
            log(SOUND, "carga normal")
        }

        val stopped = r.midiReading == false
        if (stopped && !midiStopped) log(MIDI, "DEJÓ DE LEER el teclado")
        midiStopped = stopped
    }

    companion object {
        const val MIDI = "MIDI"
        const val SOUND = "SONIDO"
        const val OUTPUT = "SALIDA"
        const val APP = "APP"
        const val FROZEN_MS = 1000L
        const val CUTS_EVERY_MS = 5000L
        const val HIGH_LOAD = 0.8f
        const val NORMAL_LOAD = 0.5f
    }
}
