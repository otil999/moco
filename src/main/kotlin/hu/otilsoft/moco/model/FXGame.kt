package hu.otilsoft.moco.model

import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleStringProperty


class FXGame(val game: Game) {
    val mocoDataDirProperty = SimpleStringProperty(game.gameSettings.mocoDataDir).apply { addListener { _, _, new -> game.gameSettings.mocoDataDir = new } }
    val gameDirProperty = SimpleStringProperty(game.gameSettings.gameDir).apply { addListener { _, _, new -> game.gameSettings.gameDir = new } }
    val gameModDirProperty = SimpleStringProperty(game.gameSettings.gameModDir).apply { addListener { _, _, new -> game.gameSettings.gameModDir = new } }
    val useHardLinksProperty = SimpleBooleanProperty().apply { addListener { _, _, new -> game.gameSettings.useHardLinks = new }   }

    fun initialize() {
        game.initialize()
        gameDirProperty.value = game.gameSettings.gameDir
        gameModDirProperty.value = game.gameSettings.gameModDir
        mocoDataDirProperty.value = game.gameSettings.mocoDataDir
        useHardLinksProperty.value = game.gameSettings.useHardLinks
    }

    fun save() {
        game.gameSettings.mocoDataDir = mocoDataDirProperty.value
        game.gameSettings.gameDir = gameDirProperty.value
        game.gameSettings.gameModDir = gameModDirProperty.value
        game.gameSettings.useHardLinks = useHardLinksProperty.value
        game.save()
    }
}
