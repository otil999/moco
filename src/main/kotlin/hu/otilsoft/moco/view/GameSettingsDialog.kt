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
import javafx.stage.FileChooser
import javafx.stage.Modality
import javafx.stage.Stage
import java.net.URL
import java.nio.file.Path
import java.util.*
import kotlin.io.path.isDirectory
import kotlin.io.path.name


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
    private val fileChooser = FileChooser()
    val dialogResult: DialogResult = DialogResult(CANCEL)

    @FXML private lateinit var textFieldMocoDataDir: TextField
    @FXML private lateinit var textFieldGameDir: TextField
    @FXML private lateinit var textFieldGamePluginsDir: TextField
    @FXML private lateinit var textFieldGameLaunchCommand: TextField
    @FXML private lateinit var textFieldGameExecutable: TextField
    @FXML private lateinit var textFieldSaveDir: TextField
    @FXML private lateinit var checkBoxUseHardLinks: CheckBox
    @FXML private lateinit var checkBoxAutoInvalidation: CheckBox
    @FXML private lateinit var buttonOk: Button
    @FXML private lateinit var buttonCancel: Button

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        stage.title = resources.getString("WINDOW.TITLE")
        stage.icons.add(Image(resources.getString("WINDOW.ICON")))
        stage.onShown = OwnerCenterEventHandler()

        textFieldMocoDataDir.text = game.mocoDataDir.toString()
        textFieldGameDir.text = game.gameDir.toString()
        textFieldGamePluginsDir.text = game.gameModDir.toString()
        textFieldGameLaunchCommand.text = game.launchCommand.joinToString(" ")
        textFieldGameExecutable.text = game.gameExecutable.toString()
        textFieldSaveDir.text = game.savesDir.toString()
        checkBoxUseHardLinks.isSelected = game.useHardLinks
        checkBoxAutoInvalidation.isSelected = game.autoInvalidation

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
        chooseDirectory(game.mocoDataDir)?.let { textFieldMocoDataDir.text = it.toString() }
    }

    @FXML
    fun onGameDirChoose() {
        chooseDirectory(game.gameDir)?.let { textFieldGameDir.text = it.toString() }
    }

    @FXML
    fun onGamePluginsDirChoose() {
        chooseDirectory(game.gameModDir)?.let { textFieldGamePluginsDir.text = it.toString() }
    }

    @FXML
    fun onGameLauncherChoose() {
        chooseFile(game.gameDir)?.let { textFieldGameLaunchCommand.text = it.toString() }
    }

    private fun chooseFile(path: Path): Path? {
        fileChooser.initialFileName = path.toString()
        return fileChooser.showOpenDialog(stage.owner)?.toPath()
    }

    @FXML
    fun onGameExecutableChoose() {
        chooseFile(game.gameDir)?.let { textFieldGameExecutable.text = it.name }
    }

    @FXML
    fun onSaveDirChoose() {
        chooseDirectory(game.savesDir)?.let { textFieldSaveDir.text = it.toString() }
    }

    @FXML
    fun onButtonOkPressed() {
        dialogResult.action = OK
        dialogResult.data = mapOf(
            "mocoDataDir" to textFieldMocoDataDir.text,
            "gameDir" to textFieldGameDir.text,
            "gameModDir" to textFieldGamePluginsDir.text,
            "gameLaunchCommand" to listOf(textFieldGameLaunchCommand.text),
            "gameExecutable" to textFieldGameExecutable.text,
            "gameSavesDir" to textFieldSaveDir.text,
            "useHardLinks" to checkBoxUseHardLinks.isSelected,
            "autoInvalidation" to checkBoxAutoInvalidation.isSelected
        )
        stage.close()
    }

    @FXML
    fun onButtonCancelPressed() {
        stage.close()
    }
}
