package hu.otilsoft.moco.controller

import hu.otilsoft.moco.model.FXGame
import javafx.beans.property.SimpleStringProperty
import javafx.fxml.FXML
import javafx.fxml.Initializable
import javafx.stage.DirectoryChooser
import javafx.stage.Stage
import java.net.URL
import java.nio.file.Path
import java.util.*


class GameSettings(val stage: Stage, val fxGame: FXGame) : Initializable {
    private val directoryChooser = DirectoryChooser()
    private lateinit var resources: ResourceBundle

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        this.resources = resources
    }

    @FXML
    fun onMocoDataDirChoose() {
        chooseDirectory(fxGame.mocoDataDirProperty)
    }

    private fun chooseDirectory(property: SimpleStringProperty) {
        directoryChooser.initialDirectory = Path.of(System.getenv("USERPROFILE")).toFile()
        directoryChooser.title = resources.getString("DIRECTORY_CHOOSER.TITLE")
        directoryChooser.showDialog(stage.owner)?.let { property.value = it.toString() }
    }

    @FXML
    fun onGameDirChoose() {
        chooseDirectory(fxGame.gameDirProperty)
    }

    @FXML
    fun onGamePluginsDirChoose() {
        chooseDirectory(fxGame.gameModDirProperty)
    }
}
