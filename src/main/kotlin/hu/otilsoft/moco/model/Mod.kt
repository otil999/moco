package hu.otilsoft.moco.model

import hu.otilsoft.moco.defaultPath
import hu.otilsoft.moco.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Path
import java.time.LocalDateTime


@Serializable
data class Mod(
    val name: String,
    val version: String = "1.0",
    @Serializable(with = PathSerializer::class)
    val origin: Path = defaultPath,
    val files: List<@Serializable(with = PathSerializer::class) Path> = mutableListOf(),
    @Serializable(with = LocalDateTimeSerializer::class)
    val registrationTime: LocalDateTime = LocalDateTime.now()
) {
    companion object {
        @OptIn(ExperimentalSerializationApi::class)
        fun save(settingsFile: File, mod: Mod) {
            val fos = FileOutputStream(settingsFile)
            AutoCloseable { fos.close() }.use { json.encodeToStream(mod, fos) }
        }

        @OptIn(ExperimentalSerializationApi::class)
        fun load(settingsFile: File): Mod {
            val fis = FileInputStream(settingsFile)
            AutoCloseable { fis.close() }.use { return json.decodeFromStream(fis) }
        }
    }

    fun listMasters() = files.filter { it.endsWith("esm") }
    fun listArchives() = files.filter { it.endsWith("ba2") || it.endsWith("bsa") }
    fun listPlugins() = files.filter { it.toString().uppercase().endsWith("ESP") }
}
