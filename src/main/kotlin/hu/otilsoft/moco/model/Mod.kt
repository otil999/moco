package hu.otilsoft.moco.model

import hu.otilsoft.moco.LocalDateTimeSerializer
import hu.otilsoft.moco.PathSerializer
import hu.otilsoft.moco.defaultPath
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleListProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty
import javafx.collections.FXCollections
import javafx.collections.ListChangeListener
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.io.path.extension
import kotlin.io.path.name


@Serializable
data class Mod(
    var name: String = "",
    var version: String = "1.0",
    var externalId: String = "",
    var externalSource: String = "",

    @Serializable(with = PathSerializer::class)
    val origin: Path = defaultPath,
    val files: MutableList<@Serializable(with = PathSerializer::class) Path> = mutableListOf(),

    @Serializable(with = LocalDateTimeSerializer::class)
    val registrationTime: LocalDateTime = LocalDateTime.now(),

    @Serializable(with = LocalDateTimeSerializer::class)
    var deployTime: LocalDateTime = LocalDateTime.MIN,

    val tags: MutableList<String> = mutableListOf()
) {
    @Transient
    val deployedProperty = SimpleBooleanProperty(isDeployed())

    @Transient
    val conflictsProperty = SimpleObjectProperty(false to false)

    @Transient
    val nameProperty = SimpleStringProperty(name)

    @Transient
    val versionProperty = SimpleStringProperty(version).apply {
        addListener { _, _, new -> version = new }
    }

    @Transient
    val registrationTimeProperty = SimpleObjectProperty(registrationTime)

    @Transient
    val deployTimeProperty = SimpleObjectProperty(deployTime).apply {
        addListener { _, _, new ->
            deployTime = new
            deployedProperty.value = isDeployed()
        }
    }

    @Transient
    val externalIdProperty = SimpleStringProperty(externalId).apply {
        addListener { _, _, new -> externalId = new }
    }

    @Transient
    val modTagsProperty = SimpleListProperty(FXCollections.observableList(tags))

    init {
        nameProperty.addListener { _, _, new -> name = new }
    }

    @Transient
    @get:Synchronized
    private val pluginNames: MutableSet<String> = mutableSetOf()

    private fun listMasterFiles(): List<Path> = files.filter { it.extension == "esm" }
    private fun listArchives(): List<Path> = files.filter { it.extension in sequenceOf("ba2", "bsa") }
    private fun listPluginFiles(): List<Path> = files.filter { it.extension.uppercase() == "ESP" || it.extension.uppercase() == "ESL" }

    fun listPluginNames(): Set<String> {
        if (pluginNames.isEmpty()) {
            pluginNames.addAll(listMasterFiles().map { it.name })
            pluginNames.addAll(listPluginFiles().map { it.name })
        }
        return pluginNames
    }

    fun isDeployed() = deployTime != LocalDateTime.MIN

    fun hasConflicts() = conflictsProperty.value.first || conflictsProperty.value.second

//    fun updateConflict(conflict: Conflict) {
//        conflictsProperty.value = (conflict.numOfLoserMods() > 0) to (conflict.numOfWinnerMods() > 0)
//    }

    fun updateConflict(conflict: DetailedConflict) {
        conflictsProperty.value = (conflict.numOfLoserMods() > 0) to (conflict.numOfWinnerMods() > 0)
    }

    enum class ExternalSource(val internalName: String) {
        NEXUS("Nexus"),
        LOCAL("Local");

        companion object {
            fun of(internalName: String) = ExternalSource.entries.first { it.internalName == internalName }
        }
    }
}
