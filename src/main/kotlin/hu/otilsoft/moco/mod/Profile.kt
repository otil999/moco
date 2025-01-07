package hu.otilsoft.moco.mod

import hu.otilsoft.moco.AbstractJsonSettings
import hu.otilsoft.moco.Game
import hu.otilsoft.moco.loadorder.LoadOrderManager
import hu.otilsoft.moco.loadorder.Plugin
import org.json.JSONArray
import org.json.JSONObject

const val DEFAULT_PROFILE = "Default"

class Profile(
    val game: Game,
    val name: String = DEFAULT_PROFILE
) : AbstractJsonSettings(game.mocoGameProfilesDir().resolve("$name.json").toFile()) {
    private val loadOrderManager = LoadOrderManager(game)
    private var mods: MutableList<Mod> = mutableListOf()

    var plugins: MutableList<Plugin> = mutableListOf()

    fun initialize() {
        if (!settingsFile.exists()) {
            save()
        }
        load()
        checkModConflicts()
        plugins = loadOrderManager.readPlugins()
    }

    fun addMod(mod: Mod) {
        mods.add(mod)
        save()
    }

    override fun load() {
        val modNames = loadSettings().getJSONArray("mods").map { it as String }.toMutableList()
        mods.addAll(modNames.map { name -> game.mods.first { it.name == name } })
    }

    override fun save() {
        val modsJsonArray = JSONArray()
        mods.forEach { modsJsonArray.put(it.name) }
        saveSettings(JSONObject().put("mods", modsJsonArray))
    }

    fun reorderMods(mods: List<Mod>) {
        this.mods = mods.toMutableList()
        save()
    }

    fun listMods() = mods.toList()

    fun getModIndex(mod: Mod) = mods.indexOf(mod)

    fun writePlugins() {
        if (plugins.isNotEmpty()) {
            loadOrderManager.writePluginsFile(plugins)
        }
    }

    fun checkModConflicts() {
        mods.forEach { it.checkConflicts(mods) }
    }
}
