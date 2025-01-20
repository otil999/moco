package hu.otilsoft.moco.model

import hu.otilsoft.moco.defaultPath
import javafx.beans.property.SimpleBooleanProperty
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.Serializer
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


@Serializable
data class GameSettings(
    var mocoDataDir: String = Path.of(System.getenv("LOCALAPPDATA"), "moco").toString(),
    var gameDir: String = defaultPath.toString(),
    var gameModDir: String = defaultPath.toString(),
    var useHardLinks: Boolean = true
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
    var mods: MutableList<ProfileMod> = mutableListOf()
) {
    fun getDeployTime(name: String) = findProfileModByName(name).deployTime

    fun findProfileModByName(name: String): ProfileMod = mods.first { it.mod == name }
}


@Serializable
data class ProfileMod(
    var mod: String = "",

    @Serializable(with = LocalDateTimeSerializer::class)
    var deployTime: LocalDateTime = LocalDateTime.MIN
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
