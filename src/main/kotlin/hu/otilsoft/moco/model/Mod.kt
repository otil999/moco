package hu.otilsoft.moco.model

import hu.otilsoft.moco.LocalDateTimeSerializer
import hu.otilsoft.moco.PathSerializer
import hu.otilsoft.moco.defaultPath
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.net.URL
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.io.path.extension
import kotlin.io.path.name


@Serializable
data class Mod(
    var name: String,
    var version: String = "1.0",
    var externalId: String = "",
    var externalSource: String = "",

    @Serializable(with = PathSerializer::class)
    val origin: Path = defaultPath,
    val files: MutableList<@Serializable(with = PathSerializer::class) Path> = mutableListOf(),

    @Serializable(with = LocalDateTimeSerializer::class)
    val registrationTime: LocalDateTime = LocalDateTime.now()
) {
    @Transient
    @get:Synchronized
    private val pluginNames: MutableSet<String> = mutableSetOf()

    private fun listMasters(): List<Path> = files.filter { it.extension == "esm" }
    private fun listArchives(): List<Path> = files.filter { it.extension in sequenceOf("ba2", "bsa") }
    private fun listPlugins(): List<Path> = files.filter { it.extension.uppercase() == "ESP" || it.extension.uppercase() == "ESL" }

    fun listPluginNames(): Set<String> {
        if (pluginNames.isEmpty()) {
            pluginNames.addAll(listMasters().map { it.name })
            pluginNames.addAll(listPlugins().map { it.name })
        }
        return pluginNames
    }

    enum class ExternalSource(val internalName: String) {
        NEXUS("Nexus"),
        LOCAL("Local");

        companion object {
            fun of(internalName: String) = ExternalSource.entries.first { it.internalName == internalName }
        }
    }
}


@Serializable
data class EnabledMod(
    var name: String = "",

    @Serializable(with = LocalDateTimeSerializer::class)
    var deployTime: LocalDateTime = LocalDateTime.MIN
) {
    fun isDeployed() = deployTime != LocalDateTime.MIN
}
