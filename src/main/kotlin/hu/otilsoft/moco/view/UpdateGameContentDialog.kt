package hu.otilsoft.moco.view

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.GameContentManager
import hu.otilsoft.moco.model.FXMod
import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Mod
import hu.otilsoft.moco.model.Profile
import hu.otilsoft.moco.view.UpdateGameContentController.Action.*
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


class UpdateGameContentDialog {
    private val dialogName = "update_game_content"

    fun showAndWait(stage: Stage, game: Game, profile: Profile, fxMod: FXMod, action: UpdateGameContentController.Action, gameContentManager: GameContentManager): DialogResult {
        val resources = ResourceBundle.getBundle(dialogName)
        val dialog = Stage()
        val controller = UpdateGameContentController(dialog, game, profile, fxMod, action, gameContentManager)

        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/${dialogName}.fxml"), resources)
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.initOwner(stage)
        dialog.initModality(Modality.WINDOW_MODAL)
        dialog.showAndWait()

        return controller.dialogResult
    }
}


class UpdateGameContentController(
    private val stage: Stage,
    private val game: Game,
    private val profile: Profile,
    private val fxMod: FXMod,
    private val action: Action,
    private val gameContentManager: GameContentManager
) : Initializable {
    val dialogResult: DialogResult = DialogResult(CANCEL)
    private lateinit var resources: ResourceBundle

    @FXML private lateinit var labelAction: Label
    @FXML private lateinit var labelMod: Label
    @FXML private lateinit var labelFile: Label
    @FXML private lateinit var progressBar: ProgressBar

    override fun initialize(url: URL, resources: ResourceBundle) {
        this.resources = resources
        Thread(UndeployTask()).start()
        labelMod.text = "${resources.getString("LABEL.MOD")}: ${fxMod.mod.name}"
        stage.icons.add(Image(resources.getString("WINDOW.ICON")))
        stage.title = resources.getString("WINDOW.TITLE")
    }

    enum class Action { DEPLOY, UNDEPLOY, UNINSTALL }

    inner class UndeployTask : Task<Any>() {
        private var counter = 0

        override fun call(): Any {
            when (action) {
                DEPLOY -> gameContentManager.deployMod(fxMod, profile, this::progress)
                UNDEPLOY -> {
                    gameContentManager.undeployMod(fxMod, profile, this::progress)
                    val mod = fxMod.mod
                    val profile = fxMod.profile
//                    profile.conflicts[mod]?.getLosers()?.forEach { deployConflictingMod(it) }
//                    profile.conflicts[mod]?.getWinners()?.forEach { deployConflictingMod(it) }
                }
                UNINSTALL -> {
                    gameContentManager.undeployMod(fxMod, profile, this::progress)
                    val mod = fxMod.mod
                    val profile = fxMod.profile
//                    profile.conflicts[mod]?.getLosers()?.forEach { deployConflictingMod(it) }
//                    profile.conflicts[mod]?.getWinners()?.forEach { deployConflictingMod(it) }
                    gameContentManager.deleteMod(game, profile, fxMod.mod, this::progress)
                }
            }
            return Any()
        }

        private fun deployConflictingMod(mod: Mod) {
            counter = 0
            Platform.runLater { labelMod.text = "${resources.getString("LABEL.MOD")}: ${mod.name}" }
            gameContentManager.deployMod(fxMod, profile, this::progress)
        }

        private fun progress(action: Action, file: String) {
            val actionKey = "LABEL.ACTION_$action"
            val progress = counter++.toDouble() / fxMod.mod.files.size
            Platform.runLater {
                progressBar.progress = progress
                labelAction.text = "${resources.getString("LABEL.ACTION")}: ${resources.getString(actionKey)}"
                labelFile.text = "${resources.getString("LABEL.FILE")}: $file"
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
