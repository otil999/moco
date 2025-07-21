package hu.otilsoft.moco

import hu.otilsoft.moco.model.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.serializer
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Path
import java.time.LocalDateTime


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


val module = SerializersModule {
    polymorphic(baseClass = Game::class, actualClass = Morrowind::class, actualSerializer = serializer())
    polymorphic(baseClass = Game::class, actualClass = Oblivion::class, actualSerializer = serializer())
    polymorphic(baseClass = Game::class, actualClass = Fallout3::class, actualSerializer = serializer())
    polymorphic(baseClass = Game::class, actualClass = NewVegas::class, actualSerializer = serializer())
    polymorphic(baseClass = Game::class, actualClass = Skyrim::class, actualSerializer = serializer())
    polymorphic(baseClass = Game::class, actualClass = Fallout4::class, actualSerializer = serializer())
    polymorphic(baseClass = Game::class, actualClass = Starfield::class, actualSerializer = serializer())
    polymorphic(baseClass = Game::class, actualClass = StalkerClearSky::class, actualSerializer = serializer())
}
