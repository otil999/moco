package hu.otilsoft.moco.model

import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleIntegerProperty
import javafx.beans.property.SimpleStringProperty


data class Plugin(val name: String, var enabled: Boolean = false, var mod: Mod?) {
    val indexProperty = SimpleIntegerProperty(0)
    val nameProperty = SimpleStringProperty(name)
    val enabledProperty = SimpleBooleanProperty(enabled).apply { addListener { _, _, newValue -> enabled = newValue } }
    val modNameProperty = SimpleStringProperty(mod?.name ?: "?")
}
