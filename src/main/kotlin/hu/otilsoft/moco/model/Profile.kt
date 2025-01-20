package hu.otilsoft.moco.model

import hu.otilsoft.moco.LoadOrderManager
import hu.otilsoft.moco.Plugin
import hu.otilsoft.moco.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.LocalDateTime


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
        settings.mods.add(ProfileMod(mod.name, LocalDateTime.MIN))
        save()
        createConflicts(mod)
    }

    fun getModIndex(mod: Mod) = settings.mods.map { it.mod }.indexOf(mod.name)

    private fun createConflicts(mod: Mod) {
        val mods = game.mods.filter { it.settings.deployTime.isNotEmpty() }
        val conflict = Conflict(mod)
        conflict.findConflicts(mods)
        conflicts[mod] = conflict
    }

    @OptIn(ExperimentalSerializationApi::class)
    fun load() {
        val fis = FileInputStream(settingsFile)
        AutoCloseable {
            fis.close()
        }.use {
            settings = json.decodeFromStream(fis)
            settings.mods
                .mapNotNull { game.findModByName(it.mod) }
                .forEach { createConflicts(it) }
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    fun save() {
        val fos = FileOutputStream(settingsFile)
        AutoCloseable { fos.close() }.use { json.encodeToStream(settings, fos) }
    }

    fun reorderMods(mods: List<Mod>) {
        settings.mods = mods.map { ProfileMod(it.name, settings.mods[getModIndex(it)].deployTime) }.toMutableList()
        save()
        mods.forEach { createConflicts(it) }
    }

    fun listMods() = settings.mods.mapNotNull { game.findModByName(it.mod) }

    fun writePlugins() {
        if (plugins.isNotEmpty()) {
            loadOrderManager.writePluginsFile(plugins)
        }
    }
}
