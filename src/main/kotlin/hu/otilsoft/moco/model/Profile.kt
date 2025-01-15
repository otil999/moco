package hu.otilsoft.moco.model

import hu.otilsoft.moco.LoadOrderManager
import hu.otilsoft.moco.Plugin
import org.json.JSONArray
import org.json.JSONObject


const val DEFAULT_PROFILE = "Default"


class Profile(
    private val game: Game,
    val name: String = DEFAULT_PROFILE
) : AbstractJsonSettings(game.mocoGameProfilesDir().resolve("$name.json").toFile()) {
    private var mods: MutableList<Mod> = mutableListOf()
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
        mods.add(mod)
        save()
        createConflicts(mod)
    }

    private fun createConflicts(mod: Mod) {
        conflicts[mod] = Conflict(mod).also { it.findConflicts(mods) }
    }

    override fun load() {
        val modNames = loadSettings().getJSONArray("mods").map { it as String }.toMutableList()
        mods.addAll(modNames.map { name -> game.mods.first { it.name == name } })
        mods.forEach { createConflicts(it) }
    }

    override fun save() {
        val modsJsonArray = JSONArray()
        mods.forEach { modsJsonArray.put(it.name) }
        saveSettings(JSONObject().put("mods", modsJsonArray))
    }

    fun reorderMods(mods: List<Mod>) {
        this.mods = mods.toMutableList()
        save()
        mods.forEach { createConflicts(it) }
    }

    fun listMods() = mods.toList()

    fun writePlugins() {
        if (plugins.isNotEmpty()) {
            loadOrderManager.writePluginsFile(plugins)
        }
    }
}
