package com.livekeys.app

/** Convierte lecturas periódicas del estado en eventos para el historial. Solo informa cambios. */
class HealthMonitor(private val log: (link: String, message: String) -> Unit) {
    class Reading(
        val running: Boolean, val output: String, val format: String, val error: String,
        val frames: Long, val xruns: Int, val renderErrors: Long, val load: Float,
        /** Null si no hay teclado; si lo hay, si se está leyendo. */
        val midiReading: Boolean?,
        /** Salida pedida, si no es la que Android dio. */
        val wanted: String? = null,
        val notes: Long = 0,
        /** Muestras que Android dice haber entregado al dispositivo; -1 si no lo informa. */
        val presented: Long = -1,
        val latencyMs: Float = -1f,
        /** Qué pasó en el peor callback. */
        val loadDetail: String = "",
        /** Control del teclado que deja todo en silencio, o null. */
        val mutedBy: String? = null,
    )

    private var last: Reading? = null
    private var framesAt = 0L
    private var frozen = false
    private var midiStopped = false
    private var overloaded = false
    private var pendingCuts = 0
    private var cutsLoggedAt = Long.MIN_VALUE / 2
    private var stalled = false
    private var muted = false
    private var presentedAt = 0L
    private var minuteAt: Long? = null
    private var minuteNotes = 0L
    private var minuteCuts = 0
    private var minuteLoad = 0f
    private var minuteOk = true

    fun update(now: Long, r: Reading) {
        val before = last
        last = r
        when {
            r.running && before?.running != true -> log(OUTPUT, "activa: ${r.output} · ${r.format}")
            !r.running && before?.running != false -> log(OUTPUT, "DETENIDA" + if (r.error.isEmpty()) "" else ": ${r.error}")
            r.running && before != null && r.output != before.output -> log(OUTPUT, "cambió de ${before.output} a ${r.output}")
        }

        if (r.running && r.wanted != null && r.wanted != before?.wanted) {
            log(OUTPUT, "Android NO DIO la salida pedida (${r.wanted}): sale por ${r.output}")
        }

        if (!r.running || before == null || !before.running || r.frames != before.frames) {
            if (frozen && r.running) log(OUTPUT, "el audio volvió a avanzar")
            frozen = false
            framesAt = now
        } else if (!frozen && now - framesAt >= FROZEN_MS) {
            frozen = true
            log(OUTPUT, "CONGELADA: Android dejó de pedir audio")
        }

        // Que Android pida audio no prueba que lo entregue: esto lo mira del otro lado.
        val moving = r.presented < 0 || before == null || r.presented != before.presented
        if (!r.running || moving) {
            if (stalled && r.running) log(OUTPUT, "el audio volvió a llegar a ${r.output}")
            stalled = false
            presentedAt = now
        } else if (!stalled && !frozen && now - presentedAt >= STALLED_MS) {
            stalled = true
            log(OUTPUT, "NO LLEGA: Android no informa avance hacia ${r.output}")
        }

        // El contador vuelve a cero con cada stream nuevo.
        val cuts = if (r.xruns > 0) r.xruns - (before?.xruns?.takeIf { it in 0..r.xruns } ?: 0) else 0
        pendingCuts += cuts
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
            log(SOUND, "CARGA ALTA: ${(r.load * 100).toInt()} %" + if (r.loadDetail.isEmpty()) "" else " (${r.loadDetail})")
        } else if (overloaded && r.load < NORMAL_LOAD) {
            overloaded = false
            log(SOUND, "carga normal")
        }

        // Un pedal en cero es normal si no se toca; solo consta si se tocó y no podía sonar.
        if (r.mutedBy == null) {
            if (muted) log(SOUND, "el sonido volvió")
            muted = false
        } else if (!muted && before?.mutedBy != null && r.notes > before.notes) {
            muted = true
            log(SOUND, "SILENCIO: ${r.mutedBy} y se está tocando")
        }

        val stopped = r.midiReading == false
        if (stopped && !midiStopped) log(MIDI, "DEJÓ DE LEER el teclado")
        midiStopped = stopped
        summarize(now, r, cuts)
    }

    /** Una línea por minuto tocado: que no haya fallas en el historial también debe constar. */
    private fun summarize(now: Long, r: Reading, cuts: Int) {
        minuteCuts += cuts
        minuteLoad = maxOf(minuteLoad, r.load)
        if (!r.running || frozen || stalled || r.wanted != null) minuteOk = false
        val start = minuteAt
        if (start != null && now - start < MINUTE_MS) return
        val notes = r.notes - minuteNotes
        if (start != null && notes > 0) {
            val latency = if (r.latencyMs >= 0) " · latencia estimada ${r.latencyMs.toInt()} ms" else ""
            val confirmed = if (r.presented >= 0) "" else " · Android no confirma la entrega"
            log(OUTPUT, "${if (minuteOk && minuteCuts == 0) "minuto bien" else "minuto CON PROBLEMAS"}: $notes notas hacia " +
                "${r.output} · cortes $minuteCuts · carga máxima ${(minuteLoad * 100).toInt()} %$latency$confirmed")
        }
        minuteAt = now
        minuteNotes = r.notes
        minuteCuts = 0
        minuteLoad = 0f
        minuteOk = true
    }

    companion object {
        const val STALLED_MS = 2000L
        const val MINUTE_MS = 60_000L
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
