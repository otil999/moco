package hu.otilsoft.moco.mod

import hu.otilsoft.moco.Game
import hu.otilsoft.moco.loadorder.LoadOrderManager
import hu.otilsoft.moco.loadorder.Plugin
import org.json.JSONArray
import org.json.JSONObject
import java.io.FileNotFoundException
import java.io.FileReader
import java.io.FileWriter
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.io.path.isRegularFile

const val DEFAULT_PROFILE = "Default"

class Profile(val game: Game, val name: String = DEFAULT_PROFILE) {
    private val profilePath = game.settings.mocoGameProfilesDir().resolve("$name.json")
    private val loadOrderManager = LoadOrderManager(game)

    var plugins: MutableList<Plugin> = mutableListOf()

    fun initialize() {
        if (!profilePath.isRegularFile()) {
            val w = FileWriter(profilePath.toString())
            AutoCloseable { w.close() }.use { w.append(JSONArray().toString(2)) }
        }
        plugins = loadOrderManager.readPlugins()
    }

    fun addMod(mod: Mod) {
        createMetaData(readMetaData().apply { add(mod.name) })
    }

    private fun readMetaData(): MutableList<String> {
        val modNames: MutableList<String> = mutableListOf()
        val reader = FileReader(profilePath.toFile())
        AutoCloseable {
            reader.close()
        }.use {
            val metaJson = JSONArray(reader.readText())
            for (i in 0..<metaJson.length()) {
                modNames.add(metaJson.getString(i))
            }
        }
        return modNames
    }

    private fun createMetaData(modNames: MutableList<String>) {
        val metaJson = JSONArray()
        modNames.forEach { metaJson.put(it) }
        val w = FileWriter(profilePath.toFile())
        AutoCloseable { w.close() }.use { metaJson.write(w, 2, 0) }
    }

    fun reorderMods(mods: List<Mod>) {
        createMetaData(mods.map { it.name }.toMutableList())
    }

    fun listMods() = readMetaData().toList()

    fun getModIndex(mod: Mod) = readMetaData().indexOf(mod.name)

    fun writePlugins() {
        if (plugins.isNotEmpty()) {
            loadOrderManager.writePluginsFile(plugins)
        }
    }
}
