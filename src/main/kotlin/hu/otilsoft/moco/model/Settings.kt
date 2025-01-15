package hu.otilsoft.moco.model

import javafx.beans.property.SimpleBooleanProperty
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileReader
import java.io.FileWriter
import java.nio.file.Path

interface JsonSettings {
    fun save()
    fun load()
}

abstract class AbstractJsonSettings(protected val settingsFile: File) : JsonSettings {
    protected fun saveSettings(settings: JSONObject) {
        val writer = FileWriter(settingsFile)
        AutoCloseable {
            writer.close()
        }.use {
            settings.write(writer, 2, 0)
        }
    }

    protected fun loadSettings(): JSONObject {
        val reader = FileReader(settingsFile)
        AutoCloseable {
            reader.close()
        }.use {
            return JSONObject(reader.readText())
        }
    }
}


class ApplicationSettings: AbstractJsonSettings(Path.of(System.getenv("APPDATA"), "moco.json").toFile()) {
    private var autoStartWithLastGameProfile = false
    var games: MutableSet<String> = mutableSetOf()
        private set

    val autoStartWithLastGameProfileProperty = SimpleBooleanProperty(autoStartWithLastGameProfile)

    override fun save() {
        saveSettings(JSONObject()
            .put("autoStartWithLastGameProfile", autoStartWithLastGameProfileProperty.value)
            .put("games", JSONArray(games))
        )
    }

    override fun load() {
        val jsonObject = loadSettings()
        autoStartWithLastGameProfile = jsonObject.getBoolean("autoStartWithLastGameProfile")
        autoStartWithLastGameProfileProperty.value = autoStartWithLastGameProfile
        games = jsonObject.getJSONArray("games").map { it as String }.toMutableSet()
    }
}
