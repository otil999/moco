package hu.otilsoft.moco.model

import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty


class FXMod(val mod: Mod, enabledMod: EnabledMod) {
    val deployedProperty = SimpleBooleanProperty(enabledMod.isDeployed())
    val modConflictsProperty = SimpleObjectProperty(false to false)
    val modNameProperty = SimpleStringProperty(mod.name).apply {
        addListener { _, _, new -> run {
            mod.name = new
            enabledMod.name = new
        } }
    }
    val modVersionProperty = SimpleStringProperty(mod.version).apply {
        addListener { _, _, new -> mod.version = new }
    }
    val registrationTimeProperty = SimpleObjectProperty(mod.registrationTime)
    val deployTimeProperty = SimpleObjectProperty(enabledMod.deployTime).apply {
        addListener { _, _, new ->
            enabledMod.deployTime = new
            deployedProperty.value = enabledMod.isDeployed()
        }
    }
    val externalIdProperty = SimpleStringProperty(mod.externalId).apply {
        addListener { _, _, new ->
            mod.externalId = new
        }
    }

    fun updateConflict(conflict: Conflict) {
        modConflictsProperty.value = (conflict.numOfLoserMods() > 0) to (conflict.numOfWinnerMods() > 0)
    }

    fun hasConflicts() = modConflictsProperty.value.first || modConflictsProperty.value.second
}
