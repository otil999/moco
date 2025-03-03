package hu.otilsoft.moco.model

import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty
import java.time.LocalDateTime


class FXMod(val mod: Mod, profileMod: ProfileMod) {
    val deployedProperty = SimpleBooleanProperty(profileMod.isDeployed())
    val modConflictsProperty = SimpleObjectProperty(false to false)
    val modNameProperty = SimpleStringProperty(mod.name).apply {
        addListener { _, _, new -> mod.name = new }
    }
    val modVersionProperty = SimpleStringProperty(mod.version).apply {
        addListener { _, _, new -> mod.version = new }
    }
    val registrationTimeProperty = SimpleObjectProperty(mod.registrationTime)
    val deployTimeProperty = SimpleObjectProperty(profileMod.deployTime).apply {
        addListener { _, _, new ->
            profileMod.deployTime = new
            deployedProperty.value = profileMod.isDeployed()
        }
    }

    fun updateConflict(conflict: Conflict) {
        modConflictsProperty.value = (conflict.numOfLoserMods() > 0) to (conflict.numOfWinnerMods() > 0)
    }
}
