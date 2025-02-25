package hu.otilsoft.moco.model

import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty
import java.time.LocalDateTime


class FXMod(val mod: Mod, val profile: Profile) {
    val deployedProperty = SimpleBooleanProperty()
    val modConflictsProperty = SimpleObjectProperty(false to false)
    val modNameProperty = SimpleStringProperty(mod.name)
    val modVersionProperty = SimpleStringProperty(mod.version)
    val registrationTimeProperty = SimpleObjectProperty(mod.registrationTime)
    val deployTimeProperty = SimpleObjectProperty(LocalDateTime.MIN).apply {
        addListener { _, _, new ->
            deployedProperty.value = new != LocalDateTime.MIN
            profile.setModDeployTime(mod, new)
        }
    }

    fun initialize() {
//        modConflictsProperty.value = profile.conflicts[mod]!!.losers.isNotEmpty() to profile.conflicts[mod]!!.winners.isNotEmpty()
//        deployTimeProperty.value = profile.getModDeployTime(mod)
    }
}
