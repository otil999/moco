package hu.otilsoft.moco.view

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.controller.NewGame
import hu.otilsoft.moco.controller.ProfileSettings
import hu.otilsoft.moco.model.Profile
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.scene.Scene
import javafx.scene.image.Image
import javafx.stage.Modality
import javafx.stage.Stage
import java.util.*

class NewGameDialog {
    fun showAndWait(stage: Stage): DialogResult {
        val resources = ResourceBundle.getBundle("new_game")
        val dialog = Stage()
        val controller = NewGame(dialog)

        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/new_game.fxml"), resources)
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
