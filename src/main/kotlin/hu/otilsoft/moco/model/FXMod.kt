package hu.otilsoft.moco.model

import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleIntegerProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty
import java.time.LocalDateTime


class FXMod(val mod: Mod, private val profile: Profile) {
    val deployedProperty = SimpleBooleanProperty()
    val modConflictsProperty = SimpleObjectProperty(false to false)
    val modNameProperty = SimpleStringProperty(mod.settings.name)
    val modVersionProperty = SimpleStringProperty(mod.settings.version)
    val registrationTimeProperty = SimpleObjectProperty(LocalDateTime.parse(mod.settings.registrationTime))
    val deployTimeProperty = SimpleObjectProperty(LocalDateTime.MIN).apply {
        addListener { _, _, new ->
            deployedProperty.value = new != LocalDateTime.MIN
            profile.setModDeployTime(mod, new)
        }
    }

    fun initialize() {
        modConflictsProperty.value = profile.conflicts[mod]!!.winners.isNotEmpty() to profile.conflicts[mod]!!.losers.isNotEmpty()
        deployTimeProperty.value = profile.getModDeployTime(mod)
    }

    fun deploy() {
        mod.deploy()
        deployTimeProperty.value = LocalDateTime.now()
        profile.save()
    }

    fun undeploy() {
        mod.undeploy()
        deployTimeProperty.value = LocalDateTime.MIN
        profile.save()
    }
}
