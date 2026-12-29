package com.livekeys.app

/** Un dispositivo en el cable USB y si Android lo entrega para usarlo. */
class UsbItem(
    val key: String, val name: String,
    /** Null si el dispositivo no ofrece esa función; si la ofrece, si está disponible. */
    val midiReady: Boolean?, val audioReady: Boolean?,
)

/**
 * Separa "no está en el cable" de "está, pero no se puede usar". Lo segundo pasa si otra app tomó el
 * USB en exclusiva o si Android no lo reconoció; Android no informa cuál de las dos.
 */
class Connections(private val log: (link: String, message: String) -> Unit) {
    enum class Link { CHECKING, READY, UNAVAILABLE }
    private class Seen(var item: UsbItem, var link: Link, var missingSince: Long)

    private val seen = LinkedHashMap<String, Seen>()

    fun update(now: Long, items: List<UsbItem>) {
        for (key in seen.keys - items.map { it.key }.toSet()) {
            log(USB, "SALIÓ del cable: ${seen.remove(key)!!.item.name}")
        }
        for (item in items) {
            val entry = seen.getOrPut(item.key) {
                log(USB, "en el cable: ${item.name} (${roles(item)})")
                Seen(item, Link.CHECKING, now)
            }
            entry.item = item
            if (item.midiReady != false && item.audioReady != false) {
                if (entry.link != Link.READY) log(USB, "disponible: ${item.name}")
                entry.link = Link.READY
                continue
            }
            if (entry.link == Link.READY) { entry.link = Link.CHECKING; entry.missingSince = now }
            if (entry.link == Link.CHECKING && now - entry.missingSince >= SETTLE_MS) {
                entry.link = Link.UNAVAILABLE
                val what = listOfNotNull("teclado".takeIf { item.midiReady == false }, "salida de audio".takeIf { item.audioReady == false })
                log(USB, "NO DISPONIBLE como ${what.joinToString(" ni ")}: ${item.name} sigue en el cable. ¿Lo tomó otra app?")
            }
        }
    }

    private fun roles(item: UsbItem) = listOfNotNull(
        "MIDI".takeIf { item.midiReady != null }, "audio".takeIf { item.audioReady != null }).joinToString(" y ").ifEmpty { "otro" }

    /** Una línea para el teclado y otra para la interfaz, y si alguna requiere atención. */
    fun view(keyboard: String?, outputs: List<Output>): Pair<String, Link?> {
        val midi = seen.values.find { it.item.midiReady == false }
        val audio = seen.values.find { it.item.audioReady == false }
        val external = outputs.find { it.kind == Output.Kind.USB } ?: outputs.find { it.kind == Output.Kind.WIRED }
        val first = "🎹 " + (midi?.let(::problem) ?: keyboard?.let { "$it ✓" } ?: "no conectado")
        val second = "🎛️ " + (audio?.let(::problem) ?: external?.let { "${it.name} ✓" } ?: "no conectada")
        val state = when {
            listOf(midi, audio).any { it?.link == Link.UNAVAILABLE } -> Link.UNAVAILABLE
            midi == null && audio == null && keyboard != null && external != null -> Link.READY
            else -> null
        }
        return "$first\n$second" to state
    }

    private fun problem(entry: Seen) =
        if (entry.link == Link.UNAVAILABLE) "${entry.item.name}: NO DISPONIBLE" else "${entry.item.name}…"

    companion object {
        const val USB = "USB"
        /** Android tarda un momento en reconocer lo que se conecta. */
        const val SETTLE_MS = 3000L
    }
}
