package hu.otilsoft.moco.mod

import hu.otilsoft.moco.AbstractJsonSettings
import hu.otilsoft.moco.Game
import hu.otilsoft.moco.LoadOrderManager
import hu.otilsoft.moco.Plugin
import org.json.JSONArray
import org.json.JSONObject
import java.nio.file.Path

const val DEFAULT_PROFILE = "Default"

class ModConflict {
    val winners = mutableMapOf<Path, MutableSet<Mod>>()
    val losers = mutableMapOf<Path, MutableSet<Mod>>()
    val nones = mutableSetOf<Path>()
}

class Profile(
    private val game: Game,
    val name: String = DEFAULT_PROFILE
) : AbstractJsonSettings(game.mocoGameProfilesDir().resolve("$name.json").toFile()) {
    private var mods: MutableList<Mod> = mutableListOf()
    var conflicts: MutableMap<Mod, ModConflict> = mutableMapOf()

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
        mods.add(mod)
        save()
        mods.forEach { checkConflicts(it) }
    }

    override fun load() {
        val modNames = loadSettings().getJSONArray("mods").map { it as String }.toMutableList()
        mods.addAll(modNames.map { name -> game.mods.first { it.name == name } })
        mods.forEach {
            conflicts[it] = ModConflict()
            checkConflicts(it)
        }
    }

    override fun save() {
        val modsJsonArray = JSONArray()
        mods.forEach { modsJsonArray.put(it.name) }
        saveSettings(JSONObject().put("mods", modsJsonArray))
    }

    fun reorderMods(mods: List<Mod>) {
        this.mods = mods.toMutableList()
        save()
        mods.forEach { checkConflicts(it) }
    }

    fun listMods() = mods.toList()

    fun getModIndex(mod: Mod) = mods.indexOf(mod)

    fun writePlugins() {
        if (plugins.isNotEmpty()) {
            loadOrderManager.writePluginsFile(plugins)
        }
    }

    fun checkConflicts(mod: Mod) {
        val myIndex = mods.indexOf(mod)
        conflicts[mod]!!.winners.clear()
        conflicts[mod]!!.losers.clear()
        for (index in mods.indices) {
            if (mods[index] == mod) {
                continue
            }
            val otherMod = mods[index]
            for (file in otherMod.content) {
                if (mod.content.contains(file)) {
                    if (myIndex > index) {
                        if (conflicts[mod]!!.winners[file] == null) {
                            conflicts[mod]!!.winners[file] = mutableSetOf()
                        }
                        conflicts[mod]!!.winners[file]!!.add(otherMod)
                    } else {
                        if (conflicts[mod]!!.losers[file] == null) {
                            conflicts[mod]!!.losers[file] = mutableSetOf()
                        }
                        conflicts[mod]!!.losers[file]!!.add(otherMod)
                    }
                }
            }
        }
        val nones: MutableSet<Path> = mod.content.toMutableSet()
        nones.removeAll(conflicts[mod]!!.winners.keys)
        nones.removeAll(conflicts[mod]!!.losers.keys)
        conflicts[mod]!!.nones.clear()
        conflicts[mod]!!.nones.addAll(nones)
    }
}
