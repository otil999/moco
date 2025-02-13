package hu.otilsoft.moco.view

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.model.Game
import javafx.fxml.FXMLLoader
import javafx.scene.Scene
import javafx.scene.image.Image
import javafx.stage.Modality
import javafx.stage.Stage
import java.util.*


class GameSettingsDialog {
    fun showAndWait(stage: Stage, game: Game): DialogResult {
        val resources = ResourceBundle.getBundle("game_settings")
        val dialog = Stage()
        val controller = hu.otilsoft.moco.controller.GameSettings(dialog, game)

        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/game_settings.fxml"), resources)
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.title = resources.getString("WINDOW.TITLE")
        dialog.initOwner(stage)
        dialog.initModality(Modality.WINDOW_MODAL)
        dialog.icons.add(Image(resources.getString("WINDOW.ICON")))
        dialog.onShown = OwnerCenterEventHandler()
        dialog.showAndWait()

        return controller.dialogResult
    }
}
