package hu.otilsoft.moco.model

import hu.otilsoft.moco.LocalDateTimeSerializer
import hu.otilsoft.moco.PathSerializer
import hu.otilsoft.moco.defaultPath
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleIntegerProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty
import javafx.collections.FXCollections
import javafx.collections.ObservableList
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.nio.file.Path
import java.time.LocalDateTime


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
    val tagsProperty: ObservableList<String> = FXCollections.observableList(tags)

    @Transient
    val indexProperty = SimpleIntegerProperty(0)

    init {
        nameProperty.addListener { _, _, new -> name = new }
    }

    fun isDeployed() = deployTime != LocalDateTime.MIN

    fun hasConflicts() = conflictsProperty.value.first || conflictsProperty.value.second

    fun updateConflict(conflict: Conflict) {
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
