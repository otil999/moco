package hu.otilsoft.moco.model

import hu.otilsoft.moco.LoadOrderManager
import hu.otilsoft.moco.Plugin
import hu.otilsoft.moco.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.FileInputStream
import java.io.FileOutputStream


const val DEFAULT_PROFILE = "Default"


class Profile(private val game: Game, val name: String = DEFAULT_PROFILE) {
    private val settingsFile = game.mocoGameProfilesDir().resolve("$name.json").toFile()
    var settings = ProfileSettings()
    var conflicts: MutableMap<Mod, Conflict> = mutableMapOf()

    val loadOrderManager = LoadOrderManager(game)
    var plugins: MutableList<Plugin> = mutableListOf()

    fun initialize() {
        if (!settingsFile.exists()) {
            save()
        }
        load()
        plugins = loadOrderManager.readPlugins()
    }

    fun addMod(mod: Mod) {
        settings.mods.add(mod.name)
        save()
        createConflicts(mod)
    }

    private fun createConflicts(mod: Mod) {
        val mods = game.mods.filter { it.settings.deployTime.isNotEmpty() }
        val conflict = Conflict(mod)
        conflict.findConflicts(mods)
        conflicts[mod] = conflict
    }

    @OptIn(ExperimentalSerializationApi::class)
    fun load() {
        settings = json.decodeFromStream(FileInputStream(settingsFile))
//        mods.addAll(settings.mods.map { name -> game.mods.first { it.settings.name == name } })
//        mods.forEach { createConflicts(it) }
        settings.mods
            .mapNotNull { game.findByName(it) }
            .forEach { createConflicts(it) }
    }

    @OptIn(ExperimentalSerializationApi::class)
    fun save() {
        json.encodeToStream(settings, FileOutputStream(settingsFile))
    }

    fun reorderMods(mods: List<Mod>) {
        settings.mods = mods.map { it.name }.toMutableList()
        save()
        mods.forEach { createConflicts(it) }
    }

    fun listMods() = settings.mods.mapNotNull { game.findByName(it) }

    fun writePlugins() {
        if (plugins.isNotEmpty()) {
            loadOrderManager.writePluginsFile(plugins)
        }
    }
}
