package hu.otilsoft.moco.controller

import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.FXGame
import javafx.beans.property.SimpleStringProperty
import javafx.fxml.FXML
import javafx.fxml.Initializable
import javafx.scene.control.Button
import javafx.scene.control.CheckBox
import javafx.scene.control.TextField
import javafx.stage.DirectoryChooser
import javafx.stage.Stage
import java.net.URL
import java.nio.file.Path
import java.util.*


class GameSettings(val stage: Stage, val fxGame: FXGame) : Initializable {
    private val directoryChooser = DirectoryChooser()
    private lateinit var resources: ResourceBundle

    @FXML lateinit var textFieldMocoDataDir: TextField
    @FXML lateinit var textFieldGameDir: TextField
    @FXML lateinit var textFieldGamePluginsDir: TextField
    @FXML lateinit var checkBoxUseHardLinks: CheckBox
    @FXML lateinit var buttonOk: Button
    @FXML lateinit var buttonCancel: Button

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        this.resources = resources
        textFieldMocoDataDir.textProperty().bind(fxGame.mocoDataDirProperty)
        textFieldGameDir.textProperty().bind(fxGame.gameDirProperty)
        textFieldGamePluginsDir.textProperty().bind(fxGame.gameModDirProperty)
        checkBoxUseHardLinks.selectedProperty().bindBidirectional(fxGame.useHardLinksProperty)

        buttonOk.text = resources.getString("BUTTON.OK")
        buttonOk.graphic = imageView(resources, "BUTTON.OK.ICON")

        buttonCancel.text = resources.getString("BUTTON.CANCEL")
        buttonCancel.graphic = imageView(resources, "BUTTON.CANCEL.ICON")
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

    @FXML
    fun onButtonOkPressed() {
        fxGame.game.save()
        stage.close()
    }

    @FXML
    fun onButtonCancelPressed() {
        stage.close()
    }
}
