package hu.otilsoft.moco

import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleObjectProperty
import org.json.JSONArray
import org.json.JSONObject
import java.io.FileReader
import java.io.FileWriter
import java.nio.file.Path

class ApplicationSettings {
    private val settingsFile = Path.of(System.getenv("APPDATA"), "moco.json").toFile()
    private var autoStartWithLastGameProfile = false
    val autoStartWithLastGameProfileProperty = SimpleBooleanProperty(autoStartWithLastGameProfile)
    var gamesSettings: MutableSet<GameSettings> = mutableSetOf()
        private set

    fun save() {
        val gameSettingsJSONArray= JSONArray()
        gamesSettings.forEach { gameSettingsJSONArray.put(it.saveSettings()) }

        val writer = FileWriter(settingsFile)
        AutoCloseable {
            writer.close()
        }.use {
            JSONObject()
                .put("autoStartWithLastGameProfile", autoStartWithLastGameProfileProperty.value)
                .put("games", gameSettingsJSONArray)
                .write(writer, 2, 0)
        }
    }

    fun load() {
        val reader = FileReader(settingsFile)
        AutoCloseable {
            reader.close()
        }.use {
            val jsonObject = JSONObject(reader.readText())
            autoStartWithLastGameProfile = jsonObject.getBoolean("autoStartWithLastGameProfile")
            autoStartWithLastGameProfileProperty.value = autoStartWithLastGameProfile
            val gamesSettingsJsonArray = jsonObject.getJSONArray("games")
            for (i in 0 ..< gamesSettingsJsonArray.length()) {
                gamesSettings.add(GameSettings().apply { loadSettings(gamesSettingsJsonArray.getJSONObject(i)) })
            }
        }
    }
}

class GameSettings {
    private var mocoDataDir = Path.of(System.getenv("LOCALAPPDATA"), "moco")
    private var gameDir = Path.of("/")
    private var gameModDir = Path.of("/")

    var name = ""

    val mocoDataDirProperty = SimpleObjectProperty(mocoDataDir)
    val gameDirProperty = SimpleObjectProperty(gameDir)
    val gameModDirProperty = SimpleObjectProperty(gameModDir)

    fun mocoGameModsDir(): Path = mocoDataDirProperty.value.resolve("mods")
    fun mocoGameProfilesDir(): Path = mocoDataDirProperty.value.resolve("profiles")

    fun saveSettings() = JSONObject()
        .put("name", name)
        .put("gameModDir", gameModDirProperty.value)
        .put("gameRoot", gameDirProperty.value)
        .put("mocoDataDir", mocoDataDirProperty.value)

    fun loadSettings(settings: JSONObject) {
        name = settings.getString("name")
        gameDir = Path.of(settings.getString("gameRoot"))
        gameDirProperty.value = gameDir
        gameModDir = Path.of(settings.getString("gameModDir"))
        gameModDirProperty.value = gameModDir
        mocoDataDir = Path.of(settings.getString("mocoDataDir"))
        mocoDataDirProperty.value = mocoDataDir
    }
}
