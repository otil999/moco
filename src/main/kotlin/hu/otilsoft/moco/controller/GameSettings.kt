package hu.otilsoft.moco.controller

import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.FXGame
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty
import javafx.fxml.FXML
import javafx.fxml.Initializable
import javafx.scene.control.Button
import javafx.scene.control.CheckBox
import javafx.scene.control.TextField
import javafx.stage.DirectoryChooser
import javafx.stage.Stage
import javafx.util.StringConverter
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
        textFieldMocoDataDir.textProperty().bindBidirectional(fxGame.mocoDataDirProperty, PathConverter())
        textFieldGameDir.textProperty().bindBidirectional(fxGame.gameDirProperty, PathConverter())
        textFieldGamePluginsDir.textProperty().bindBidirectional(fxGame.gameModDirProperty, PathConverter())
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

    private fun chooseDirectory(property: SimpleObjectProperty<Path>) {
        directoryChooser.initialDirectory = Path.of(System.getenv("USERPROFILE")).toFile()
        directoryChooser.title = resources.getString("DIRECTORY_CHOOSER.TITLE")
        directoryChooser.showDialog(stage.owner)?.let { property.value = it.toPath() }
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


class PathConverter : StringConverter<Path>() {
    override fun toString(path: Path) = path.toString()
    override fun fromString(string: String) = Path.of(string)
}
