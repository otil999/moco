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

class Game(val name: String) {
    private val settingsFile = Path.of(System.getenv("APPDATA"), "moco-${name}.json").toFile()
    var settings = GameSettings()
    var mods = mutableSetOf<Mod>()

    fun mocoGameModsDir(): Path = Path.of(settings.mocoDataDir).resolve("mods")
    fun mocoGameProfilesDir(): Path = Path.of(settings.mocoDataDir).resolve("profiles")

    @OptIn(ExperimentalSerializationApi::class)
    fun save() {
        json.encodeToStream(settings, FileOutputStream(settingsFile))
    }

    @OptIn(ExperimentalSerializationApi::class)
    fun load() {
        settings = json.decodeFromStream(FileInputStream(settingsFile))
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

    fun findModByName(name: String): Mod? = mods.find { it.settings.name == name }
}
