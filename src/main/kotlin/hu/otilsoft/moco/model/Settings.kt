package hu.otilsoft.moco.model

import hu.otilsoft.moco.defaultPath
import hu.otilsoft.moco.json
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleObjectProperty
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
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


@Serializable
class ApplicationSettings {
    private var autoStartWithLastGameProfile: Boolean = false
    var games: MutableSet<String> = mutableSetOf()

    @Transient
    val autoStartWithLastGameProfileProperty = SimpleBooleanProperty()
        .apply {
            addListener { _, _, new -> autoStartWithLastGameProfile = new }
        }
}


@Serializable
data class GameSettings(
    var mocoDataDir: String = Path.of(System.getenv("LOCALAPPDATA"), "moco").toString(),
    var gameDir: String = defaultPath.toString(),
    var gameModDir: String = defaultPath.toString(),
    var useHardLinks: Boolean = true
)


@Serializable
data class ProfileSettings(
    var mods: MutableList<String> = mutableListOf()
)


@Serializable
data class ModSettings(
    var name: String = "",
    var origin: String = "",
    var version: String = "",
    var root: String = "",
    var files: MutableList<String> = mutableListOf(),
    var masters: MutableList<String> = mutableListOf(),
    var archives: MutableList<String> = mutableListOf(),
    var registrationTime: String = "",
    var deployTime: String = ""
)
