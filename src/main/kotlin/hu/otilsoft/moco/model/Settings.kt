package hu.otilsoft.moco.model

import hu.otilsoft.moco.defaultPath
import hu.otilsoft.moco.json
import javafx.beans.property.SimpleBooleanProperty
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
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
    var games: MutableSet<String> = mutableSetOf()
)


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


class SerDeser private constructor() {
    companion object {
        val serDeser: SerDeser by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { SerDeser() }
    }

    @OptIn(ExperimentalSerializationApi::class)
    inline fun <reified T> save(settingsFile: File, model: T) {
        val fos = FileOutputStream(settingsFile)
        AutoCloseable { fos.close() }.use { json.encodeToStream(model, fos) }
    }

    @OptIn(ExperimentalSerializationApi::class)
    inline fun <reified T> load(settingsFile: File): T {
        val fis = FileInputStream(settingsFile)
        AutoCloseable { fis.close() }.use { return json.decodeFromStream(fis) }
    }
}
