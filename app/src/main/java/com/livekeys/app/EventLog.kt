package com.livekeys.app

import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** Historial en disco: una línea por evento, con hora. Sobrevive a que la app se cierre de golpe. */
class EventLog(directory: File, private val maxBytes: Long = 256 * 1024) {
    private val file = File(directory, "historial.txt")
    private val older = File(directory, "historial-anterior.txt")
    private val writer = Executors.newSingleThreadExecutor()
    private val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT) // Solo lo usa `writer`.

    /** No bloquea ni falla: registrar nunca debe afectar a la música. */
    fun add(link: String, message: String, time: Long = System.currentTimeMillis()) {
        writer.execute {
            runCatching {
                if (file.length() > maxBytes) file.renameTo(older)
                val line = "${format.format(Date(time))}  $link: ${message.replace('\n', ' ')}\n"
                FileOutputStream(file, true).use { it.write(line.toByteArray()) }
            }
        }
    }

    /** De lo más antiguo a lo más nuevo. Espera a que termine lo pendiente de escribir. */
    fun read(): String = writer.submit(Callable {
        listOf(older, file).filter { it.exists() }.joinToString("") { it.readText() }
    }).get()
}
