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
    private var settings = ProfileSettings()
    var conflicts: MutableMap<Mod, Conflict> = mutableMapOf()

    val loadOrderManager = LoadOrderManager(game)
    var plugins: MutableList<Plugin> = mutableListOf()

    fun initialize() {
        if (!settingsFile.exists()) {
            save()
        }
        load()
        plugins = loadOrderManager.readPlugins()
        getMods().forEach { createConflicts(it) }
    }

    private fun getMods() = settings.mods.mapNotNull {  game.findModByName(it.modName) }

    fun addMod(mod: Mod) {
        settings.mods.add(ProfileMod(mod.settings.name, LocalDateTime.MIN))
        save()
        createConflicts(mod)
    }

//    fun getModProfile(mod: Mod) = settings.mods.first { it.modName == mod.name }
//
    fun getModIndex(mod: Mod) = settings.mods.map { it.modName }.indexOf(mod.settings.name)

    private fun createConflicts(mod: Mod) {
        val conflict = Conflict(mod)
        conflict.findConflicts(getMods())
        conflicts[mod] = conflict
    }

    @OptIn(ExperimentalSerializationApi::class)
    fun load() {
        val fis = FileInputStream(settingsFile)
        AutoCloseable { fis.close() }.use { settings = json.decodeFromStream(fis) }
    }

    @OptIn(ExperimentalSerializationApi::class)
    fun save() {
        val fos = FileOutputStream(settingsFile)
        AutoCloseable { fos.close() }.use { json.encodeToStream(settings, fos) }
    }

    fun reorderMods(mods: List<Mod>) {
        settings.mods = mods.map { ProfileMod(it.settings.name, getModDeployTime(it)) }.toMutableList()
        save()
        mods.forEach { createConflicts(it) }
    }

    fun listModsInProfile() = settings.mods.mapNotNull { game.findModByName(it.modName) }

    fun getModDeployTime(mod: Mod) = findProfileModByName(mod.settings.name).deployTime
    fun setModDeployTime(mod: Mod, deployTime: LocalDateTime) {
        findProfileModByName(mod.settings.name).deployTime = deployTime
    }

    fun findProfileModByName(name: String): ProfileMod = settings.mods.first { it.modName == name }

    fun writePlugins() {
        if (plugins.isNotEmpty()) {
            loadOrderManager.writePluginsFile(plugins)
        }
    }
}
