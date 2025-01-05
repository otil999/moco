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
    private var modNames: MutableList<String> = mutableListOf()

    var plugins: MutableList<Plugin> = mutableListOf()

    fun initialize() {
        if (!settingsFile.exists()) {
            save()
        } else {
            load()
        }
        plugins = loadOrderManager.readPlugins()
    }

    fun addMod(mod: Mod) {
        modNames.add(mod.name)
        save()
    }

    override fun load() {
        modNames = loadSettings().getJSONArray("mods").map { it as String }.toMutableList()
    }

    override fun save() {
        val modsJsonArray = JSONArray()
        modNames.forEach { modsJsonArray.put(it) }
        saveSettings(JSONObject().put("mods", modsJsonArray))
    }

    fun reorderMods(mods: List<Mod>) {
        modNames = mods.map { it.name }.toMutableList()
        save()
    }

    fun listMods() = modNames.toList()

    fun getModIndex(mod: Mod) = modNames.indexOf(mod.name)

    fun writePlugins() {
        if (plugins.isNotEmpty()) {
            loadOrderManager.writePluginsFile(plugins)
        }
    }
}
