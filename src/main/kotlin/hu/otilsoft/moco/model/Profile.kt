package hu.otilsoft.moco.model

import hu.otilsoft.moco.LocalDateTimeSerializer
import hu.otilsoft.moco.Plugin
import kotlinx.serialization.Serializable
import java.time.LocalDateTime


@Serializable
data class ProfileMod(
    var modName: String = "",

    @Serializable(with = LocalDateTimeSerializer::class)
    var deployTime: LocalDateTime = LocalDateTime.MIN
) {
    fun isDeployed() = deployTime != LocalDateTime.MIN
}


@Serializable
class Profile(var name: String = "New Profile") {
    var mods: MutableList<ProfileMod> = mutableListOf()
//    var useProfileSaves: Boolean = false
//    var invalidateArchives: Boolean = false
//    var plugins: MutableList<Plugin> = mutableListOf()

    fun listModNames() = mods.map { it.modName }

    fun addMod(mod: Mod) {
        mods.add(ProfileMod(mod.name, LocalDateTime.MIN))
    }

    fun removeMod(mod: Mod) {
//        removePlugins(mod)
        mods.remove(getProfileModByModName(mod.name))
    }

//    fun addPlugins(mod: Mod): Set<Plugin> {
//        val modPlugins = mod.listPluginNames().map { Plugin(it, managed = true) }.toSet()
//        plugins.addAll(modPlugins.filter { !plugins.contains(it) })
//        return modPlugins
//    }
//
//    fun listPlugins(mod: Mod): Set<Plugin> {
//        val pluginNames = mod.listPluginNames()
//        return plugins.filter { pluginNames.contains(it.name) }.toSet()
//    }
//
//    fun removePlugins(mod: Mod) = plugins.removeAll(listPlugins(mod))

    fun getProfileModByModName(modName: String) = mods.first { it.modName == modName }

//    fun indexOf(mod: Mod) = listModNames().indexOf(mod.name)
}
