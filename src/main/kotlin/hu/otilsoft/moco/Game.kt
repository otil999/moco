package hu.otilsoft.moco

import org.json.JSONObject
import java.io.FileReader
import java.io.FileWriter
import java.nio.file.Path
import kotlin.io.path.createDirectories

interface Game {
    val name: String
    var mocoDataDir: Path
    val mocoGameModsDir: Path
    val mocoGameProfilesDir: Path
    var gameRoot: Path
    var gameModDir: Path

    fun saveSettings()
    fun loadSettings()
}

abstract class CommonGame(final override val name: String) : Game {
    private val settingsFile = Path.of("C:", "Users", "AttilaKatona", "moco.json").toFile()

    override var gameRoot: Path = Path.of("")
    override var gameModDir: Path = Path.of("")

    final override var mocoDataDir: Path = Path.of("")
    final override val mocoGameModsDir = mocoDataDir.resolve(name).resolve("mods")
    final override val mocoGameProfilesDir = mocoDataDir.resolve(name).resolve("profiles")

    init {
        loadSettings()
        mocoGameModsDir.createDirectories()
        mocoGameProfilesDir.createDirectories()
    }

    final override fun saveSettings() {
        val fileWriter = FileWriter(settingsFile)
        AutoCloseable {
            fileWriter.close()
        }.use {
            JSONObject()
                .put("gameRoot", gameRoot)
                .put("gameModDir", gameModDir)
                .put("mocoDataDir", mocoDataDir)
                .write(fileWriter, 2, 2)
        }
    }

    final override fun loadSettings() {
        val fileReader = FileReader(settingsFile)
        AutoCloseable {
            fileReader.close()
        }.use {
            val settings = JSONObject(fileReader.readText())
            gameRoot = Path.of(settings.getString("gameRoot"))
            gameModDir = Path.of(settings.getString("gameModSubDir"))
            mocoDataDir = Path.of(settings.getString("mocoDataDir"))
        }
    }
}

class StarField : CommonGame(
    name = "starfield",
//    gameRoot = Path.of("s:", "SteamLibrary", "steamapps", "common", "Starfield"),
//    gameRoot = Path.of("c:", "Users", "AttilaKatona", "modding", "moco", "starfield"),
//    gameModSubDir = "Data",
) {
    val providedPlugins = listOf(
        "sfbgs00a_a.esm",
        "sfbgs00a_d.esm",
        "sfbgs00a_e.esm",
        "sfbgs00a_f.esm",
        "sfbgs00a_g.esm",
        "sfbgs00a_i.esm",
        "sfbgs00a_j.esm",
        "sfbgs00c.esm",
        "sfbgs019.esm",
        "sfbgs021.esm",
        "sfbgs023.esm",
        "kgcdoom.esm"
    )
}
