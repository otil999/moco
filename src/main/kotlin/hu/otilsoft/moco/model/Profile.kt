package hu.otilsoft.moco.model

import hu.otilsoft.moco.Plugin
import hu.otilsoft.moco.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDateTime
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.name


@Serializable
data class ProfileMod(
    var modName: String = "",

    @Serializable(with = LocalDateTimeSerializer::class)
    var deployTime: LocalDateTime = LocalDateTime.MIN
) {
    fun isDeployed() = deployTime != LocalDateTime.MIN
}

//@Serializable
//data class ProfileSettings(
//    var mods: MutableList<ProfileMod> = mutableListOf(),
//    var useProfileSaves: Boolean = false
//)


@Serializable
class Profile(
//    @Transient
//    private val game: Game,
    @Serializable
    var name: String
) {
//    companion object {
//        @OptIn(ExperimentalSerializationApi::class)
//        fun save(settingsFile: File, profile: Profile) {
//            val fos = FileOutputStream(settingsFile)
//            AutoCloseable { fos.close() }.use { json.encodeToStream(profile, fos) }
//        }
//
//        @OptIn(ExperimentalSerializationApi::class)
//        fun load(settingsFile: File): Profile {
//            val fis = FileInputStream(settingsFile)
//            AutoCloseable { fis.close() }.use { return json.decodeFromStream(fis) }
//        }
//    }

//    var oldName = name
//    var settings = ProfileSettings()

    var mods: MutableList<ProfileMod> = mutableListOf()
    var useProfileSaves: Boolean = false

//    @Transient
//    var conflicts: MutableMap<Mod, Conflict> = mutableMapOf()

    @Transient
    var plugins: MutableList<Plugin> = mutableListOf()

//    private fun settingsFile() = game.mocoProfilesDir().resolve("$name.json").toFile()
//    private fun oldSettingsFile() = game.mocoProfilesDir().resolve("$oldName.json").toFile()

//    private fun listModNames() = mods.map { it.modName }

    private fun getPluginNames() = plugins.map { it.name }

    private fun addMod(mod: Mod) {
        mods.add(ProfileMod(mod.name, LocalDateTime.MIN))
//        save()
//        createConflicts(mod)
        addModPlugins(mod)
    }

    fun addMods(mods: List<Mod>) {
        mods.forEach { addMod(it) }
    }

    private fun getPluginMod(pluginName: String) = plugins.first { it.name == pluginName }
//
//    fun getModIndex(mod: Mod) = settings.mods.map { it.modName }.indexOf(mod.name)
//
//    fun createConflicts(mod: Mod) {
//        val conflict = Conflict(mod)
//        conflict.findConflicts(getMods())
//        conflicts[mod] = conflict
//    }
//
    private fun addModPlugins(mod: Mod) {
        val pluginNames = getPluginNames()
        mod.listMasters()
            .map { master -> master.name }
            .filter { !pluginNames.contains(it) }
            .forEach { plugins.add(Plugin(it, managed = true)) }
        mod.listPlugins()
            .map { plugin -> plugin.name }
            .filter { !pluginNames.contains(it) }
            .forEach { plugins.add(Plugin(it, managed = true)) }
    }

    fun removeModPlugins(mod: Mod) {
        mod.listPlugins().forEach { plugins.remove(getPluginMod(it.name)) }
        mod.listMasters().forEach { plugins.remove(getPluginMod(it.name)) }
    }
//
//    @OptIn(ExperimentalPathApi::class)
//    fun delete() {
//        game.mocoSavesDir().resolve(name).deleteRecursively()
//        settingsFile().delete()
//    }

//    fun listModsInProfile() = settings.mods.mapNotNull { game.findModByName(it.modName) }
//
//    fun getModDeployTime(mod: Mod) = findProfileModByName(mod.name).deployTime
    fun setModDeployTime(mod: Mod, deployTime: LocalDateTime) {
        findProfileModByName(mod.name).deployTime = deployTime
    }

    private fun findProfileModByName(name: String): ProfileMod = mods.first { it.modName == name }

//    fun writePlugins() {
//        if (plugins.isNotEmpty()) {
//            game.pluginManager.write(plugins)
//        }
//    }
//
//    private fun backupSaves() {
//        val backupSavesDir = game.savesDir().parent.resolve("MocoSavesBackup")
//        game.savesDir().toFile().renameTo(backupSavesDir.toFile())
//    }
//
//    @OptIn(ExperimentalPathApi::class)
//    private fun restoreSaves() {
//        val backupSavesDir = game.savesDir().parent.resolve("MocoSavesBackup")
//        game.savesDir().deleteRecursively()
//        backupSavesDir.toFile().renameTo(game.savesDir().toFile())
//    }
//
//    fun installProfileSaves() {
//        if (settings.useProfileSaves) {
//            backupSaves()
//
//            val savesDir = game.savesDir()
//            savesDir.createDirectories()
//            val mocoProfileSavesDir = game.mocoSavesDir().resolve(name)
//            mocoProfileSavesDir.toFile().listFiles()?.forEach {
//                println("$it => ${savesDir.resolve(it.name)}")
//                Files.copy(it.toPath(), savesDir.resolve(it.name))
//            }
//        }
//    }
//
//    fun backupProfileSaves() {
//        if (settings.useProfileSaves) {
//            val mocoProfileSavesDir = game.mocoSavesDir().resolve(name)
//            mocoProfileSavesDir.createDirectories()
//            val savesDir = game.savesDir()
//            savesDir.toFile().listFiles()?.forEach {
//                println("$it => ${mocoProfileSavesDir.resolve(it.name)}")
//                Files.copy(it.toPath(), mocoProfileSavesDir.resolve(it.name), StandardCopyOption.REPLACE_EXISTING)
//            }
//
//            restoreSaves()
//        }
//    }
}
