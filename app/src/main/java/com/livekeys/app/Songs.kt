package com.livekeys.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class Tone(var name: String, var bank: Int, var program: Int, var volume: Int = 100)
class Song(var name: String, val tones: MutableList<Tone>)

/** Canciones y ajustes, en JSON y separados del SF2. Siempre queda en disco la versión válida anterior. */
class Songs(private val directory: File) {
    private val file = File(directory, "canciones.json")
    private val backup = File(directory, "canciones-respaldo.json")
    var songs = mutableListOf<Song>()
        private set
    var current = 0
    var masterVolume = 70
    var activeTone = 0
    /** Qué pasó si el archivo no se pudo leer; null si todo fue bien. */
    var loadProblem: String? = null
        private set

    val song get() = songs[current]

    init {
        if (!load(file)) {
            val damaged = file.exists()
            // Se aparta en vez de borrarlo: puede servir para rescatar algo a mano.
            if (damaged) file.renameTo(File(directory, "canciones-dañado.json"))
            val recovered = load(backup)
            if (!recovered) add("Canción 1")
            loadProblem = when {
                recovered -> "El archivo de canciones estaba dañado o faltaba. Se recuperó la copia anterior: revisa el último cambio."
                damaged || backup.exists() -> "El archivo de canciones estaba dañado y no había una copia válida. Se empezó de cero."
                else -> null // Primera vez.
            }
        }
    }

    fun add(name: String) {
        songs += Song(name, mutableListOf(
            Tone("Seno", 0, 0), Tone("Órgano", 0, 3), Tone("Sierra", 0, 4), Tone("Cuadrada", 0, 5)))
        current = songs.lastIndex
    }

    private fun load(source: File) = runCatching {
        val root = JSONObject(source.readText())
        songs = parse(root)
        masterVolume = root.optInt("volumen", 70).coerceIn(0, 100)
        current = root.optInt("actual").coerceIn(songs.indices)
        activeTone = root.optInt("tono").coerceIn(0, TONES - 1)
    }.isSuccess

    fun export(): String = json().toString(2)

    /** Reemplaza las canciones. No toca el volumen global, para que no salte el nivel. */
    fun import(imported: MutableList<Song>) {
        songs = imported
        current = 0
        activeTone = 0
    }

    /** Devuelve false si no se pudo guardar; lo anterior queda intacto. */
    fun save(): Boolean = runCatching {
        val temporary = File(directory, "canciones.tmp")
        FileOutputStream(temporary).use {
            it.write(export().toByteArray())
            it.fd.sync()
        }
        // Si la app muere entre los dos pasos, al abrir se usa el respaldo.
        if (file.exists()) check(file.renameTo(backup))
        check(temporary.renameTo(file))
    }.isSuccess

    private fun json() = JSONObject()
        .put("version", VERSION).put("volumen", masterVolume).put("actual", current).put("tono", activeTone)
        .put("canciones", JSONArray(songs.map { s ->
            JSONObject().put("nombre", s.name).put("tonos", JSONArray(s.tones.map { t ->
                JSONObject().put("nombre", t.name).put("banco", t.bank)
                    .put("programa", t.program).put("volumen", t.volume)
            }))
        }))

    companion object {
        const val VERSION = 1
        const val TONES = 4

        fun parse(text: String) = parse(JSONObject(text))

        /** Lee todo antes de devolver nada; lanza si algo no es válido. */
        private fun parse(root: JSONObject): MutableList<Song> {
            require(root.getInt("version") == VERSION) { "es de otra versión de Live Keys" }
            val result = root.getJSONArray("canciones").objects().map { s ->
                val tones = s.getJSONArray("tonos").objects().map { t ->
                    Tone(t.getString("nombre"), t.getInt("banco"), t.getInt("programa"), t.getInt("volumen").coerceIn(0, 100))
                }
                require(tones.size == TONES) { "«${s.getString("nombre")}» no tiene $TONES tonos" }
                Song(s.getString("nombre"), tones.toMutableList())
            }
            require(result.isNotEmpty()) { "no tiene canciones" }
            return result.toMutableList()
        }

        private fun JSONArray.objects() = (0 until length()).map(::getJSONObject)
    }
}
