package hu.otilsoft.moco.view

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.model.FXMod
import hu.otilsoft.moco.view.UninstallModController.Mode.*
import javafx.application.Platform
import javafx.concurrent.Task
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.Label
import javafx.scene.control.ProgressBar
import javafx.scene.image.Image
import javafx.stage.Modality
import javafx.stage.Stage
import java.net.URL
import java.util.*

class UninstallModDialog {
    fun showAndWaitDeploy(stage: Stage, fxMod: FXMod): DialogResult = common(stage, fxMod, DEPLOY)

    private fun common(stage: Stage, fxMod: FXMod, mode: UninstallModController.Mode): DialogResult {
        val resources = ResourceBundle.getBundle("uninstall_mod")
        val dialog = Stage()
        val controller = UninstallModController(dialog, fxMod, mode)

        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/uninstall_mod.fxml"), resources)
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.initOwner(stage)
        dialog.initModality(Modality.WINDOW_MODAL)
        dialog.showAndWait()

        return controller.dialogResult
    }

    fun showAndWaitUndeploy(stage: Stage, fxMod: FXMod): DialogResult = common(stage, fxMod, UNDEPLOY)

    fun showAndWaitUninstall(stage: Stage, fxMod: FXMod): DialogResult = common(stage, fxMod, UNINSTALL)
}


class UninstallModController(private val stage: Stage, private val fxMod: FXMod, private val deployMode: Mode) : Initializable {
    val dialogResult: DialogResult = DialogResult(CANCEL)

    @FXML
    private lateinit var labelMod: Label
    @FXML
    private lateinit var progressBar: ProgressBar

    override fun initialize(url: URL, resources: ResourceBundle) {
        Thread(UndeployTask()).start()

        Platform.runLater {
            stage.title = resources.getString(when (deployMode) {
                DEPLOY -> "WINDOW.TITLE_DEPLOY"
                UNDEPLOY -> "WINDOW.TITLE_UNDEPLOY"
                UNINSTALL -> "WINDOW.TITLE_UNINSTALL"
            })
            stage.icons.add(Image(resources.getString("WINDOW.ICON")))
        }
    }

    enum class Mode { DEPLOY, UNDEPLOY, UNINSTALL }

    inner class UndeployTask : Task<Any>() {
        private var counter = 0

        override fun call(): Any {
            when (deployMode) {
                DEPLOY -> fxMod.deploy(this::progress)
                UNDEPLOY -> fxMod.undeploy(this::progress)
                UNINSTALL -> fxMod.uninstall(this::progress)
            }
            return Any()
        }

        private fun progress(file: String) {
            val size = fxMod.mod.settings.files.size
            if (counter > size) {
                counter = 0
            }
            val progress = counter++.toDouble() / fxMod.mod.settings.files.size
            Platform.runLater {
                labelMod.text = "${fxMod.mod.settings.name}: $file"
                progressBar.progress = progress
            }
        }

        override fun succeeded() {
            Platform.runLater {
                progressBar.progress = 1.0
                stage.close()
            }
        }
    }
}
