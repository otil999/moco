package hu.otilsoft.moco.model

import hu.otilsoft.moco.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.nameWithoutExtension

class Game(
    val name: String
) : AbstractJsonSettings(Path.of(System.getenv("APPDATA"), "moco-${name}.json").toFile())  {
    var gameSettings = GameSettings()
    var mods = mutableSetOf<Mod>()

    fun mocoGameModsDir(): Path = Path.of(gameSettings.mocoDataDir).resolve("mods")
    fun mocoGameProfilesDir(): Path = Path.of(gameSettings.mocoDataDir).resolve("profiles")

    @OptIn(ExperimentalSerializationApi::class)
    override fun save() {
        json.encodeToStream(gameSettings, FileOutputStream(super.settingsFile))
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun load() {
        gameSettings = json.decodeFromStream(FileInputStream(super.settingsFile))
    }

    fun initialize() {
        load()
        if (!mocoGameModsDir().exists()) {
            mocoGameModsDir().createDirectories()
        }
        if (!mocoGameProfilesDir().exists()) {
            mocoGameProfilesDir().createDirectories()
        }
        loadMods()
    }

    private fun loadMods() {
        mods.addAll(loadModMetadataFiles().map { Mod(this, it.nameWithoutExtension).apply { load() } })
    }

    private fun loadModMetadataFiles(): List<Path> =
        mocoGameModsDir()
            .toFile()
            .walk()
            .filter { it.isFile && it.extension == "json" }
            .map { it.toPath() }
            .toList()
}
