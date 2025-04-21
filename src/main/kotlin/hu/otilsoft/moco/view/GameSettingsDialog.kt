package hu.otilsoft.moco.view

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.imageView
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
import java.io.File
import java.net.URL
import java.nio.file.Path
import java.util.*
import kotlin.io.path.isDirectory
import kotlin.io.path.name


class GameSettingsDialog {
    private val dialogName = "game_settings"

    fun showAndWait(stage: Stage, initials: Map<String, Any>): DialogResult {
        val dialog = Stage()
        val controller = GameSettingsController(dialog, initials)
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/${dialogName}.fxml"), ResourceBundle.getBundle(dialogName))
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.initOwner(stage)
        dialog.initModality(Modality.WINDOW_MODAL)
        dialog.showAndWait()

        return controller.dialogResult
    }
}


class GameSettingsController(val stage: Stage, private val initials: Map<String, Any>) : Initializable {
    private val directoryChooser = DirectoryChooser()
    private val fileChooser = FileChooser()
    val dialogResult: DialogResult = DialogResult(CANCEL)

    @FXML private lateinit var textFieldMocoDataDir: TextField
    @FXML private lateinit var textFieldGameDir: TextField
    @FXML private lateinit var textFieldGamePluginsDir: TextField
    @FXML private lateinit var textFieldGameLaunchExecutable: TextField
    @FXML private lateinit var textFieldGameLaunchStartDir: TextField
    @FXML private lateinit var textFieldGameLaunchArguments: TextField
    @FXML private lateinit var textFieldSaveDir: TextField
    @FXML private lateinit var checkBoxUseHardLinks: CheckBox
    @FXML private lateinit var checkBoxInvalidateArchives: CheckBox
    @FXML private lateinit var buttonOk: Button
    @FXML private lateinit var buttonCancel: Button

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        stage.title = resources.getString("WINDOW.TITLE")
        stage.icons.add(Image(resources.getString("WINDOW.ICON")))
        stage.onShown = OwnerCenterEventHandler()

        textFieldMocoDataDir.text = initials["mocoDataDir"] as String
        textFieldGameDir.text = initials["gameDir"] as String
        textFieldGamePluginsDir.text = initials["gameModDir"] as String
        textFieldGameLaunchExecutable.text = initials["gameLaunchExecutable"] as String
        textFieldGameLaunchStartDir.text = initials["gameLaunchStartDir"] as String
        textFieldGameLaunchArguments.text = initials["gameLaunchArguments"] as String
        textFieldSaveDir.text = initials["gameSavesDir"] as String
        checkBoxUseHardLinks.isSelected = initials["useHardLinks"] as Boolean
        checkBoxInvalidateArchives.isSelected = initials["invalidateArchives"] as Boolean

        buttonOk.text = resources.getString("BUTTON.OK")
        buttonOk.graphic = imageView(resources, "BUTTON.OK.ICON")

        buttonCancel.text = resources.getString("BUTTON.CANCEL")
        buttonCancel.graphic = imageView(resources, "BUTTON.CANCEL.ICON")

        directoryChooser.title = resources.getString("DIRECTORY_CHOOSER.TITLE")
    }

    private fun chooseDirectory(initDir: String): Path? {
        val initPath = Path.of(initDir)
        directoryChooser.initialDirectory =
            if (initPath.isDirectory()) initPath.toFile()
            else Path.of(System.getenv("USERPROFILE")).toFile()
        return directoryChooser.showDialog(stage.owner)?.toPath()
    }

    @FXML
    fun onMocoDataDirChoose() {
        chooseDirectory(textFieldMocoDataDir.text)?.let { textFieldMocoDataDir.text = it.toString() }
    }

    @FXML
    fun onGameDirChoose() {
        chooseDirectory(textFieldGameDir.text)?.let { textFieldGameDir.text = it.toString() }
    }

    @FXML
    fun onGamePluginsDirChoose() {
        chooseDirectory(textFieldGamePluginsDir.text)?.let { textFieldGamePluginsDir.text = it.toString() }
    }

    @FXML
    fun onGameLauncherChoose() {
        chooseFile(textFieldGameLaunchExecutable.text)?.let { textFieldGameLaunchExecutable.text = it.toString() }
    }

    private fun chooseFile(initAbsoluteFile: String): Path? {
        val initialDirectory = Path.of(initAbsoluteFile).parent.toFile()
        fileChooser.initialDirectory = if (initialDirectory.isDirectory) initialDirectory else File(System.getenv("USERPROFILE"))
        fileChooser.initialFileName = Path.of(initAbsoluteFile).name
        return fileChooser.showOpenDialog(stage.owner)?.toPath()
    }

    @FXML
    fun onSaveDirChoose() {
        chooseDirectory(textFieldSaveDir.text)?.let { textFieldSaveDir.text = it.toString() }
    }

    @FXML
    fun onGameLauncherStartDirChoose() {
        chooseDirectory(textFieldGameLaunchStartDir.text)?.let { textFieldGameLaunchStartDir.text = it.toString() }
    }

    @FXML
    fun onButtonOkPressed() {
        dialogResult.action = OK
        dialogResult.data = mapOf(
            "mocoDataDir" to textFieldMocoDataDir.text,
            "gameDir" to textFieldGameDir.text,
            "gameModDir" to textFieldGamePluginsDir.text,
            "gameLaunchExecutable" to textFieldGameLaunchExecutable.text,
            "gameLaunchStartDir" to textFieldGameLaunchStartDir.text,
            "gameLaunchArguments" to textFieldGameLaunchArguments.text,
            "gameSavesDir" to textFieldSaveDir.text,
            "useHardLinks" to checkBoxUseHardLinks.isSelected,
            "invalidateArchives" to checkBoxInvalidateArchives.isSelected
        )
        stage.close()
    }

    @FXML
    fun onButtonCancelPressed() {
        stage.close()
    }
}
