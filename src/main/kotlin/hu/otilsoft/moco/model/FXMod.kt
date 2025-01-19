package hu.otilsoft.moco.model

import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleObjectProperty
import java.time.LocalDateTime


class FXMod(val mod: Mod) {
    val deployedProperty = SimpleBooleanProperty(false)
    val deployTimeProperty = SimpleObjectProperty(LocalDateTime.MIN).apply {
        addListener { _, _, new ->
            deployedProperty.value = new != LocalDateTime.MIN
            mod.settings.deployTime = if (new != LocalDateTime.MIN) new.toString() else ""
        }
    }

    fun initialize() {
        deployTimeProperty.value = if (mod.settings.deployTime.isEmpty())
            LocalDateTime.MIN
        else
            LocalDateTime.parse(mod.settings.deployTime)
    }

    fun deploy() {
        mod.deploy()
        deployTimeProperty.value = LocalDateTime.now()
    }

    fun undeploy() {
        deployTimeProperty.value = LocalDateTime.MIN
        mod.undeploy()
    }
}
