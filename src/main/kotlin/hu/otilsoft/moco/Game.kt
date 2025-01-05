package hu.otilsoft.moco

import hu.otilsoft.moco.mod.Mod
import hu.otilsoft.moco.mod.Profile
import javafx.beans.property.SimpleObjectProperty
import org.json.JSONObject
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.isDirectory
import kotlin.io.path.nameWithoutExtension

class Game(
    val name: String
) : AbstractJsonSettings(Path.of(System.getenv("APPDATA"), "moco-${name}.json").toFile())  {
    var mods = mutableListOf<Mod>()

    private var mocoDataDir = Path.of(System.getenv("LOCALAPPDATA"), "moco")
    private var gameDir = Path.of("/")
    private var gameModDir = Path.of("/")

    val mocoDataDirProperty = SimpleObjectProperty(mocoDataDir)
    val gameDirProperty = SimpleObjectProperty(gameDir)
    val gameModDirProperty = SimpleObjectProperty(gameModDir)

    fun mocoGameModsDir(): Path = mocoDataDirProperty.value.resolve("mods")
    fun mocoGameProfilesDir(): Path = mocoDataDirProperty.value.resolve("profiles")

    override fun save() {
        saveSettings(
            JSONObject()
                .put("gameModDir", gameModDirProperty.value)
                .put("gameRoot", gameDirProperty.value)
                .put("mocoDataDir", mocoDataDirProperty.value)
        )
    }

    override fun load() {
        val settings = loadSettings()
        gameDir = Path.of(settings.getString("gameRoot"))
        gameDirProperty.value = gameDir
        gameModDir = Path.of(settings.getString("gameModDir"))
        gameModDirProperty.value = gameModDir
        mocoDataDir = Path.of(settings.getString("mocoDataDir"))
        mocoDataDirProperty.value = mocoDataDir
    }


    fun initialize() {
        if (!mocoGameModsDir().isDirectory()) {
            mocoGameModsDir().createDirectories()
        }
        if (!mocoGameProfilesDir().isDirectory()) {
            mocoGameProfilesDir().createDirectories()
        }
        loadMods()
        mods.forEach { it.checkConflicts(mods) }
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

    // TODO: load all profiles of the game
    fun loadProfiles(): List<Profile> = listOf(Profile(this))

    fun findModByName(name: String) = mods.first { it.name == name }
}
