package hu.otilsoft.moco.controller

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.Game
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


class GameSettings(val stage: Stage, val game: Game) : Initializable {
    private val directoryChooser = DirectoryChooser()
    private lateinit var resources: ResourceBundle
    var dialogResult: DialogResult = DialogResult(CANCEL)

    inner class PathConverter : StringConverter<Path>() {
        override fun toString(path: Path) = path.toString()
        override fun fromString(string: String) = Path.of(string)
    }

    private val pathConverter = PathConverter()

    @FXML lateinit var textFieldMocoDataDir: TextField
    @FXML lateinit var textFieldGameDir: TextField
    @FXML lateinit var textFieldGamePluginsDir: TextField
    @FXML lateinit var checkBoxUseHardLinks: CheckBox
    @FXML lateinit var buttonOk: Button
    @FXML lateinit var buttonCancel: Button

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        this.resources = resources

        textFieldMocoDataDir.text = game.settings.mocoDataDir.toString()
        textFieldGameDir.text = game.settings.gameDir.toString()
        textFieldGamePluginsDir.text = game.settings.gameModDir.toString()
        checkBoxUseHardLinks.isSelected = game.settings.useHardLinks

        buttonOk.text = resources.getString("BUTTON.OK")
        buttonOk.graphic = imageView(resources, "BUTTON.OK.ICON")

        buttonCancel.text = resources.getString("BUTTON.CANCEL")
        buttonCancel.graphic = imageView(resources, "BUTTON.CANCEL.ICON")
    }

    private fun chooseDirectory(path: Path): Path? {
        directoryChooser.initialDirectory = Path.of(System.getenv("USERPROFILE")).toFile()
        directoryChooser.title = resources.getString("DIRECTORY_CHOOSER.TITLE")
        return directoryChooser.showDialog(stage.owner)?.toPath()
    }

    @FXML
    fun onMocoDataDirChoose() {
        val mocoDataDir: Path? = chooseDirectory(game.settings.mocoDataDir)
        if (mocoDataDir != null) {
            game.settings.mocoDataDir = mocoDataDir
        }
    }

    @FXML
    fun onGameDirChoose() {
        val gameDir: Path? = chooseDirectory(game.settings.gameDir)
        if (gameDir != null) {
            game.settings.gameDir = gameDir
        }
    }

    @FXML
    fun onGamePluginsDirChoose() {
        val gameModDir: Path? = chooseDirectory(game.settings.gameModDir)
        if (gameModDir != null) {
            game.settings.gameModDir = gameModDir
        }
    }

    @FXML
    fun onButtonOkPressed() {
        dialogResult = DialogResult(OK, mapOf(
            "mocoDataDir" to textFieldMocoDataDir.text,
            "gameDir" to textFieldGameDir.text,
            "gameModDir" to textFieldGamePluginsDir.text,
            "useHardLinks" to checkBoxUseHardLinks.isSelected
        ))
        stage.close()
    }

    @FXML
    fun onButtonCancelPressed() {
        stage.close()
    }
}
