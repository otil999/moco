package hu.otilsoft.moco.mod

import hu.otilsoft.moco.game.Game
import org.json.JSONArray
import org.json.JSONObject
import java.io.FileWriter
import java.nio.file.Files
import java.time.LocalDateTime
import kotlin.io.path.isRegularFile

const val DEFAULT_PROFILE = "Default"

class Profile(game: Game, val name: String = DEFAULT_PROFILE) {
    private val profilePath = game.mocoGameProfilesDir.resolve("$name.json")

    var mods = mutableMapOf<Mod, LocalDateTime>()
        private set

    init {
        if (!profilePath.isRegularFile()) {
            val w = FileWriter(profilePath.toString())
            AutoCloseable { w.close() }.use { w.append(JSONArray().toString(2)) }
        }
        val metadata = loadMetadata()
        for (idx in 0..< metadata.length()) {
            val modMetadata = metadata.getJSONObject(idx)
            val modPath = game.mocoGameModsDir.resolve("${modMetadata.getString("name")}.json")
            mods[loadMod(game, modPath)] = LocalDateTime.parse(modMetadata.getString("deployTime"))
        }
    }

    fun addMod(mod: Mod) {
        mods[mod] = LocalDateTime.MIN
        writeMetaData()
    }

    fun deployMod(mod: Mod) {
        mods[mod] = LocalDateTime.now()
        mod.deploy()
        writeMetaData()
    }

    private fun loadMetadata() = JSONArray(Files.readString(profilePath))

    private fun writeMetaData() {
        val metadata = JSONArray()
        mods.forEach { (mod, _) ->
            metadata.put(JSONObject()
                .put("name", mod.name)
                .put("deployTime", mods[mod])
            )
        }
        val w = FileWriter(profilePath.toString())
        AutoCloseable { w.close() }.use { w.append(metadata.toString(2)) }
    }

    fun undeployMod(mod: Mod) {
        mods[mod] = LocalDateTime.MIN
        mod.undeploy()
        writeMetaData()
    }

    fun uninstallMod(mod: Mod) {
        mod.undeploy()
        mod.delete()
        mods.remove(mod)
        writeMetaData()
    }
}
