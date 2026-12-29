package com.livekeys.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class Tone(var name: String, var bank: Int, var program: Int, var volume: Int = 100)
class Song(var name: String, val tones: MutableList<Tone>)

/** Canciones y ajustes, en JSON y separados del SF2. */
class Songs(context: Context) {
    private val file = File(context.filesDir, "canciones.json")
    val songs = mutableListOf<Song>()
    var current = 0
    var masterVolume = 70
    var activeTone = 0

    val song get() = songs[current]

    init {
        runCatching { read(JSONObject(file.readText())) }
        if (songs.isEmpty()) add("Canción 1")
        current = current.coerceIn(songs.indices)
    }

    fun add(name: String) {
        songs += Song(name, mutableListOf(
            Tone("Seno", 0, 0), Tone("Órgano", 0, 3), Tone("Sierra", 0, 4), Tone("Cuadrada", 0, 5)))
        current = songs.lastIndex
    }

    private fun read(root: JSONObject) {
        masterVolume = root.getInt("volumen")
        current = root.getInt("actual")
        activeTone = root.optInt("tono").coerceIn(0, 3)
        root.getJSONArray("canciones").objects().forEach { s ->
            songs += Song(s.getString("nombre"), s.getJSONArray("tonos").objects().map { t ->
                Tone(t.getString("nombre"), t.getInt("banco"), t.getInt("programa"), t.getInt("volumen"))
            }.toMutableList())
        }
    }

    fun save() {
        val root = JSONObject()
            .put("version", 1).put("volumen", masterVolume).put("actual", current).put("tono", activeTone)
            .put("canciones", JSONArray(songs.map { s ->
                JSONObject().put("nombre", s.name).put("tonos", JSONArray(s.tones.map { t ->
                    JSONObject().put("nombre", t.name).put("banco", t.bank)
                        .put("programa", t.program).put("volumen", t.volume)
                }))
            }))
        val temporary = File(file.path + ".tmp")
        temporary.writeText(root.toString(2))
        temporary.renameTo(file)
    }

    private fun JSONArray.objects() = (0 until length()).map(::getJSONObject)
}
