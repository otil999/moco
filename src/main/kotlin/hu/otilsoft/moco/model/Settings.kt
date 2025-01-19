package hu.otilsoft.moco.model

import hu.otilsoft.moco.defaultPath
import javafx.beans.property.SimpleBooleanProperty
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.nio.file.Path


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
    var plugins: MutableList<String> = mutableListOf(),
    var archives: MutableList<String> = mutableListOf(),
    var registrationTime: String = "",
    var deployTime: String = ""
)
