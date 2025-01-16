package hu.otilsoft.moco.model

import org.json.JSONObject
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.nameWithoutExtension

class Game(
    val name: String
) : AbstractJsonSettings(Path.of(System.getenv("APPDATA"), "moco-${name}.json").toFile())  {
    var mods = mutableSetOf<Mod>()
    var mocoDataDir = Path.of(System.getenv("LOCALAPPDATA"), "moco")
    var gameDir = Path.of("/")
    var gameModDir = Path.of("/")
    var useHardLinks = true

    fun mocoGameModsDir(): Path = mocoDataDir.resolve("mods")
    fun mocoGameProfilesDir(): Path = mocoDataDir.resolve("profiles")

    override fun save() {
        saveSettings(
            JSONObject()
                .put("gameModDir", gameModDir)
                .put("gameRoot", gameDir)
                .put("mocoDataDir", mocoDataDir)
                .put("useHardLinks", useHardLinks)
        )
    }

    override fun load() {
        val settings = loadSettings()
        gameDir = Path.of(settings.getString("gameRoot"))
        gameModDir = Path.of(settings.getString("gameModDir"))
        mocoDataDir = Path.of(settings.getString("mocoDataDir"))
        useHardLinks = settings.getBoolean("useHardLinks")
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
