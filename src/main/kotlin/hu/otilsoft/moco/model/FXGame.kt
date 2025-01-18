package hu.otilsoft.moco.model

import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleStringProperty


class FXGame(val game: Game) {
    val mocoDataDirProperty = SimpleStringProperty(game.settings.mocoDataDir).apply { addListener { _, _, new -> game.settings.mocoDataDir = new } }
    val gameDirProperty = SimpleStringProperty(game.settings.gameDir).apply { addListener { _, _, new -> game.settings.gameDir = new } }
    val gameModDirProperty = SimpleStringProperty(game.settings.gameModDir).apply { addListener { _, _, new -> game.settings.gameModDir = new } }
    val useHardLinksProperty = SimpleBooleanProperty().apply { addListener { _, _, new -> game.settings.useHardLinks = new }   }

    fun initialize() {
        game.initialize()
        gameDirProperty.value = game.settings.gameDir
        gameModDirProperty.value = game.settings.gameModDir
        mocoDataDirProperty.value = game.settings.mocoDataDir
        useHardLinksProperty.value = game.settings.useHardLinks
    }

    fun save() {
        game.settings.mocoDataDir = mocoDataDirProperty.value
        game.settings.gameDir = gameDirProperty.value
        game.settings.gameModDir = gameModDirProperty.value
        game.settings.useHardLinks = useHardLinksProperty.value
        game.save()
    }
}
