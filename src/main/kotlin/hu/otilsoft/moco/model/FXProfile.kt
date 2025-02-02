package hu.otilsoft.moco.model

import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleStringProperty


class FXProfile(val profile: Profile) {
    val nameProperty = SimpleStringProperty(profile.name).apply { addListener { obs, old, new ->
        run {
            profile.oldName = old
            profile.name = new
            println(obs)
        }
    } }
    val profileSavesProperty = SimpleBooleanProperty().apply { addListener { _, _, new -> profile.settings.useProfileSaves = new }   }

    fun initialize() {
        profile.initialize()
        nameProperty.value = profile.name
        profileSavesProperty.value = profile.settings.useProfileSaves
    }
}
