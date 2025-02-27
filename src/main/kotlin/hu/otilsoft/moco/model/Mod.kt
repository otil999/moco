package hu.otilsoft.moco.model

import hu.otilsoft.moco.LocalDateTimeSerializer
import hu.otilsoft.moco.PathSerializer
import hu.otilsoft.moco.defaultPath
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.io.path.name


@Serializable
data class Mod(
    val name: String,
    val version: String = "1.0",

    @Serializable(with = PathSerializer::class)
    val origin: Path = defaultPath,
    val files: MutableList<@Serializable(with = PathSerializer::class) Path> = mutableListOf(),

    @Serializable(with = LocalDateTimeSerializer::class)
    val registrationTime: LocalDateTime = LocalDateTime.now()
) {
    @Transient
    @get:Synchronized
    private val pluginNames: MutableSet<String> = mutableSetOf()

    private fun listMasters(): List<Path> = files.filter { it.endsWith("esm") }
    private fun listArchives(): List<Path> = files.filter { it.endsWith("ba2") || it.endsWith("bsa") }
    private fun listPlugins(): List<Path> = files.filter { it.toString().uppercase().endsWith("ESP") }

    fun listPluginNames(): Set<String> {
        if (pluginNames.isEmpty()) {
            pluginNames.addAll(listMasters().map { it.name })
            pluginNames.addAll(listPlugins().map { it.name })
        }
        return pluginNames
    }
}
