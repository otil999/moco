package hu.otilsoft.moco

import hu.otilsoft.moco.SerDeser.Companion.serDeser
import hu.otilsoft.moco.model.Game
import java.io.File
import java.nio.file.Path

fun gameSettingsFile(gameName: String): File = Path.of(System.getenv("APPDATA"), "moco", "$gameName.moco").toFile()

fun loadGameFromMetadata(name: String): Game = serDeser.load<Game>(gameSettingsFile(name))

fun saveGameMetadata(game: Game) {
    serDeser.save(gameSettingsFile(game.name), game)
}

fun deleteGameMetadata(game: Game) {
    gameSettingsFile(game.name).delete()
}
