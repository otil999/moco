package hu.otilsoft.moco.model

import javafx.beans.property.SimpleObjectProperty


class FXGame(val game: Game) {
    val mocoDataDirProperty = SimpleObjectProperty(game.mocoDataDir).apply { addListener { _, _, new -> game.mocoDataDir = new } }
    val gameDirProperty = SimpleObjectProperty(game.gameDir).apply { addListener { _, _, new -> game.gameDir = new } }
    val gameModDirProperty = SimpleObjectProperty(game.gameModDir).apply { addListener { _, _, new -> game.gameModDir = new } }

    fun initialize() {
        game.initialize()
        gameDirProperty.value = game.gameDir
        gameModDirProperty.value = game.gameModDir
        mocoDataDirProperty.value = game.mocoDataDir
    }

    fun save() {
        game.save()
    }
}
