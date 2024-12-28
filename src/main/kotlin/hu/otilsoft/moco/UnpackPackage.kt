package hu.otilsoft.hu.otilsoft.moco

import javafx.application.Platform
import javafx.concurrent.Task
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.Initializable
import javafx.scene.control.Dialog
import javafx.scene.control.ProgressBar
import javafx.scene.control.TextArea
import javafx.scene.control.TextField
import javafx.scene.image.Image
import javafx.stage.Stage
import java.io.File
import java.io.OutputStream
import java.io.PrintStream
import java.net.URL
import java.util.*


data class UnpackModDialogResult(val success: Boolean, val mod: Mod?)


class UnpackModController(
    private val selectedModPackage: File,
    private val dialog: Dialog<UnpackModDialogResult>
) : Initializable {
    @FXML
    lateinit var textFieldModName: TextField

    @FXML
    lateinit var textFieldModVersion: TextField

    @FXML
    lateinit var textArea: TextArea

    @FXML
    lateinit var progressBar: ProgressBar

    override fun initialize(fxmlUrl: URL, resources: ResourceBundle) {
        dialog.title = resources.getString("WINDOW.TITLE")
        dialog.isResizable = true

        val dialogWindow = dialog.dialogPane.scene.window
        (dialogWindow as Stage).icons.add(Image(resources.getString("WINDOW.ICON")))
        dialogWindow.onCloseRequest = EventHandler { _ ->
            dialog.result = UnpackModDialogResult(false, null)
            dialog.close()
        }

        textFieldModName.text = selectedModPackage.name
        textFieldModVersion.text = selectedModPackage.name
    }

    @FXML
    fun onExtractModPackage() {
        val unpackTask = UnpackTask(
            dialog,
            textArea,
            Mod(StarField(), selectedModPackage.toPath(), textFieldModName.text, textFieldModVersion.text)
        )
        progressBar.progressProperty().bind(unpackTask.progressProperty())
        Thread(unpackTask, "UnpackTaskRunnerThread").start()
    }

    @FXML
    fun onCancel() {
        dialog.result = UnpackModDialogResult(false, null)
        dialog.close()
    }
}


class UnpackTask(private val dialog: Dialog<UnpackModDialogResult>, textArea: TextArea, private val mod: Mod) : Task<Any>() {
    private val stdOutCaptureStream = PrintStream(TextAreaContentOutputStream(textArea))

    override fun call() : Any {
        mod.unpack(stdOutCaptureStream)
        stdOutCaptureStream.close()
        return Any()
    }

    override fun succeeded() {
        updateProgress(1.0, 1.0)
        dialog.result = UnpackModDialogResult(true, mod)
        dialog.close()
    }
}


class TextAreaContentOutputStream(private val textArea: TextArea) : OutputStream() {
    override fun write(b: Int) {
        Platform.runLater { textArea.appendText(Char(b).toString()) }
    }
}
