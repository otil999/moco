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
import kotlin.reflect.KClass


class KClassSerializer : KSerializer<KClass<out Game>> {
    override val descriptor: SerialDescriptor = String.serializer().descriptor
    override fun deserialize(decoder: Decoder): KClass<out Game> = Class.forName(decoder.decodeString()).kotlin as KClass<out Game>
    override fun serialize(encoder: Encoder, value: KClass<out Game>) { encoder.encodeString(value.qualifiedName!!) }
}


@Serializable
data class ApplicationSettings(
    private var autoStartWithLastGameProfile: Boolean = false,
    var games: MutableSet<Implementation> = mutableSetOf()
) {
    @Transient
    val autoStartWithLastGameProfileProperty = SimpleBooleanProperty()
        .apply {
            addListener { _, _, new -> autoStartWithLastGameProfile = new }
        }
}


@Serializable
data class Implementation(
    val name: String,
    @Serializable(with = KClassSerializer::class) val implementation: KClass<out Game>
)


class PathSerializer : KSerializer<Path> {
    override val descriptor: SerialDescriptor = String.serializer().descriptor
    override fun deserialize(decoder: Decoder) = Path.of(decoder.decodeString())
    override fun serialize(encoder: Encoder, value: Path) { encoder.encodeString(value.toString()) }
}


@Serializable
data class GameSettings(
    @Serializable(with = PathSerializer::class) var mocoDataDir: Path = Path.of(System.getenv("LOCALAPPDATA"), "moco"),
    @Serializable(with = PathSerializer::class) var gameDir: Path = defaultPath,
    @Serializable(with = PathSerializer::class) var gameModDir: Path = defaultPath,
    @Serializable(with = PathSerializer::class) var launcherExecutable: Path = defaultPath,
    @Serializable(with = PathSerializer::class) var gameExecutable: Path = defaultPath,
    var launchCommand: List<String> = emptyList(),
    @Serializable(with = PathSerializer::class) var savesDir: Path = defaultPath,
    var useHardLinks: Boolean = true,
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
    var files: MutableList<String> = mutableListOf(),
    var masters: MutableList<String> = mutableListOf(),
    var plugins: MutableList<String> = mutableListOf(),
    var archives: MutableList<String> = mutableListOf(),
    var registrationTime: String = ""
)
