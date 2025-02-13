package hu.otilsoft.moco.model

import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty
import javafx.collections.FXCollections
import javafx.collections.ListChangeListener
import javafx.collections.ObservableList
import java.nio.file.Path


//class FXGame(val game: Game) {
//    val mocoDataDirProperty = SimpleObjectProperty(game.settings.mocoDataDir).apply { addListener { _, _, new -> game.settings.mocoDataDir = new } }
//    val gameDirProperty = SimpleObjectProperty(game.settings.gameDir).apply { addListener { _, _, new -> game.settings.gameDir = new } }
//    val gameModDirProperty = SimpleObjectProperty(game.settings.gameModDir).apply { addListener { _, _, new -> game.settings.gameModDir = new } }
//    val useHardLinksProperty = SimpleBooleanProperty().apply { addListener { _, _, new -> game.settings.useHardLinks = new }   }
//    val profilesProperty = SimpleObjectProperty(availableProfiles())
//
//    fun initialize() {
//        game.initialize()
//        gameDirProperty.value = game.settings.gameDir
//        gameModDirProperty.value = game.settings.gameModDir
//        mocoDataDirProperty.value = game.settings.mocoDataDir
//        useHardLinksProperty.value = game.settings.useHardLinks
//        profilesProperty.value = availableProfiles()
//    }
//
//    fun save() {
//        game.settings.mocoDataDir = mocoDataDirProperty.value
//        game.settings.gameDir = gameDirProperty.value
//        game.settings.gameModDir = gameModDirProperty.value
//        game.settings.useHardLinks = useHardLinksProperty.value
//        game.save()
//    }
//
//    fun delete() {
//        availableProfiles().forEach { it.delete() }
//    }
//
//    private fun availableProfiles(): ObservableList<Profile> = FXCollections.observableArrayList(game.availableProfiles())
//}
