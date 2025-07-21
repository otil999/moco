package hu.otilsoft.moco

import hu.otilsoft.moco.SerDeser.Companion.serDeser
import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.view.OperationTask
import javafx.application.Platform
import java.io.File
import java.nio.file.Path

fun gameSettingsFile(gameName: String): File = Path.of(System.getenv("APPDATA"), "moco", "$gameName.moco").toFile()

fun loadGameFromMetadata(name: String): Game = serDeser.load<Game>(gameSettingsFile(name))

fun saveGameMetadata(game: Game): Unit = serDeser.save(gameSettingsFile(game.name), game)

fun deleteGameMetadata(game: Game): Boolean = gameSettingsFile(game.name).delete()

class GameInitializerTask(private val supportedGameName: String) : OperationTask<Game>() {
    override fun call(): Game {
        Platform.runLater {
            labelOperation.text = resources.getString("LABEL.OPERATION_LOADING_MODS")
            labelTask.text = ""
            progressBar.progress = -1.0
        }
        return loadGameFromMetadata(supportedGameName).apply { initialize() }
    }

    override fun succeeded() {
        Platform.runLater { stage.close() }
    }
}
