package hu.otilsoft.moco.model

import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty
import java.time.LocalDateTime


class FXMod(val mod: Mod, profileMod: ProfileMod, conflict: Conflict) {
    val deployedProperty = SimpleBooleanProperty()
    val modConflictsProperty = SimpleObjectProperty(false to false)
    val modNameProperty = SimpleStringProperty(mod.name)
    val modVersionProperty = SimpleStringProperty(mod.version)
    val registrationTimeProperty = SimpleObjectProperty(mod.registrationTime)
    val deployTimeProperty = SimpleObjectProperty(LocalDateTime.MIN).apply {
        addListener { _, _, new ->
            deployedProperty.value = new != LocalDateTime.MIN
            profileMod.deployTime = new
        }
    }

    init {
        updateConflict(conflict)
        deployTimeProperty.value = profileMod.deployTime
    }

    fun updateConflict(conflict: Conflict) {
        println(mod.name)
        conflict.listLoserMods().forEach { println("L:${it.name}") }
        conflict.listWinnerMods().forEach { println("W:${it.name}") }
        modConflictsProperty.value = (conflict.numOfLoserMods() > 0) to (conflict.numOfWinnerMods() > 0)
    }
}
