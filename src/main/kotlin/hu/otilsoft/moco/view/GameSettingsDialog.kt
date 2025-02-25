package hu.otilsoft.moco.view

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.Game
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.Button
import javafx.scene.control.CheckBox
import javafx.scene.control.TextField
import javafx.scene.image.Image
import javafx.stage.DirectoryChooser
import javafx.stage.Modality
import javafx.stage.Stage
import javafx.util.StringConverter
import java.net.URL
import java.nio.file.Path
import java.util.*
import kotlin.io.path.isDirectory


class GameSettingsDialog {
    private val dialogName = "game_settings"

    fun showAndWait(stage: Stage, game: Game): DialogResult {
        val dialog = Stage()
        val controller = GameSettingsController(dialog, game)
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/${dialogName}.fxml"), ResourceBundle.getBundle(dialogName))
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.initOwner(stage)
        dialog.initModality(Modality.WINDOW_MODAL)
        dialog.showAndWait()

        return controller.dialogResult
    }
}


class GameSettingsController(val stage: Stage, val game: Game) : Initializable {
    private val directoryChooser = DirectoryChooser()
    val dialogResult: DialogResult = DialogResult(CANCEL)

    inner class PathConverter : StringConverter<Path>() {
        override fun toString(path: Path) = path.toString()
        override fun fromString(string: String) = Path.of(string)
    }

    private val pathConverter = PathConverter()

    @FXML private lateinit var textFieldMocoDataDir: TextField
    @FXML private lateinit var textFieldGameDir: TextField
    @FXML private lateinit var textFieldGamePluginsDir: TextField
    @FXML private lateinit var checkBoxUseHardLinks: CheckBox
    @FXML private lateinit var buttonOk: Button
    @FXML private lateinit var buttonCancel: Button

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        stage.title = resources.getString("WINDOW.TITLE")
        stage.icons.add(Image(resources.getString("WINDOW.ICON")))
        stage.onShown = OwnerCenterEventHandler()

        textFieldMocoDataDir.text = game.settings.mocoDataDir.toString()
        textFieldGameDir.text = game.settings.gameDir.toString()
        textFieldGamePluginsDir.text = game.settings.gameModDir.toString()
        checkBoxUseHardLinks.isSelected = game.settings.useHardLinks

        buttonOk.text = resources.getString("BUTTON.OK")
        buttonOk.graphic = imageView(resources, "BUTTON.OK.ICON")

        buttonCancel.text = resources.getString("BUTTON.CANCEL")
        buttonCancel.graphic = imageView(resources, "BUTTON.CANCEL.ICON")

        directoryChooser.title = resources.getString("DIRECTORY_CHOOSER.TITLE")
    }

    private fun chooseDirectory(path: Path): Path? {
        directoryChooser.initialDirectory =
            if (path.isDirectory()) path.toFile()
            else Path.of(System.getenv("USERPROFILE")).toFile()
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
        dialogResult.action = OK
        dialogResult.data = mapOf(
            "mocoDataDir" to textFieldMocoDataDir.text,
            "gameDir" to textFieldGameDir.text,
            "gameModDir" to textFieldGamePluginsDir.text,
            "useHardLinks" to checkBoxUseHardLinks.isSelected
        )
        stage.close()
    }

    @FXML
    fun onButtonCancelPressed() {
        stage.close()
    }
}
