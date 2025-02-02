package hu.otilsoft.moco.model

import hu.otilsoft.moco.defaultPath
import javafx.beans.property.SimpleBooleanProperty
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.nio.file.Path
import java.time.LocalDateTime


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


class PathSerializer : KSerializer<Path> {
    override val descriptor: SerialDescriptor = String.serializer().descriptor

    override fun deserialize(decoder: Decoder) = Path.of(decoder.decodeString())

    override fun serialize(encoder: Encoder, value: Path) {
        encoder.encodeString(value.toString())
    }
}


@Serializable
data class GameSettings(
    @Serializable(with = PathSerializer::class)
    var mocoDataDir: Path = Path.of(System.getenv("LOCALAPPDATA"), "moco"),
    @Serializable(with = PathSerializer::class)
    var gameDir: Path = defaultPath,
    @Serializable(with = PathSerializer::class)
    var gameModDir: Path = defaultPath,
    var useHardLinks: Boolean = true,
    @Serializable(with = PathSerializer::class)
    var gameExecutable: Path = defaultPath,
    @Serializable(with = PathSerializer::class)
    var savesDir: Path = defaultPath
)


class LocalDateTimeSerializer : KSerializer<LocalDateTime> {
    override val descriptor: SerialDescriptor = String.serializer().descriptor

    override fun deserialize(decoder: Decoder): LocalDateTime {
        val decoded = decoder.decodeString()
        return if (decoded.isEmpty()) LocalDateTime.MIN else LocalDateTime.parse(decoded)
    }

    override fun serialize(encoder: Encoder, value: LocalDateTime) {
        val encoded = if (value == LocalDateTime.MIN) "" else value.toString()
        encoder.encodeString(encoded)
    }
}


@Serializable
data class ProfileSettings(
    var mods: MutableList<ProfileMod> = mutableListOf(),
    var useProfileSaves: Boolean = false
)


@Serializable
data class ProfileMod(
    var modName: String = "",

    @Serializable(with = LocalDateTimeSerializer::class)
    var deployTime: LocalDateTime = LocalDateTime.MIN
) {
    fun isDeployed() = deployTime != LocalDateTime.MIN
}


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
    var registrationTime: String = ""
)
