package hu.otilsoft.moco

import hu.otilsoft.moco.mod.Mod
import hu.otilsoft.moco.mod.Profile
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.io.path.*

class Game(val settings: GameSettings) {
    val name = settings.name
    var mods = mutableListOf<Mod>()

    fun initialize() {
        if (!settings.mocoGameModsDir().isDirectory()) {
            settings.mocoGameModsDir().createDirectories()
        }
        if (!settings.mocoGameProfilesDir().isDirectory()) {
            settings.mocoGameProfilesDir().createDirectories()
        }
        loadMods()
    }

    private fun loadMods() {
        mods.addAll(loadModMetadataFiles().map { loadMod(it) })
    }

    private fun loadModMetadataFiles(): List<Path> =
        settings.mocoGameModsDir()
            .toFile()
            .walk()
            .filter { it.isFile && it.extension == "json" }
            .map { it.toPath() }
            .toList()

    private fun loadMod(file: Path): Mod {
        val metadata = JSONObject(Files.readString(file))
        val deployTime = metadata.getString("deployTime")
        return Mod(
            this,
            Path.of(metadata.getString("origin")),
            metadata.getString("name"),
            metadata.getString("version"),
            metadata.getJSONArray("files").toList().map { item -> Path.of(item as String) }.toMutableList(),
            Path.of(metadata.getString("root")),
            LocalDateTime.parse(metadata.getString("registrationTime")),
            if (deployTime.isEmpty()) LocalDateTime.MIN else LocalDateTime.parse(deployTime)
        )
    }

    // TODO: load all profiles of the game
    fun loadProfiles(): List<Profile> = listOf(Profile(this))

    fun findModByName(name: String) = mods.first { it.name == name }
}
