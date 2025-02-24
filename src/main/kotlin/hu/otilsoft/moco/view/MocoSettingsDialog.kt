package hu.otilsoft.moco.view

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.OwnerCenterEventHandler
import javafx.fxml.FXMLLoader
import javafx.scene.Scene
import javafx.scene.image.Image
import javafx.stage.Modality
import javafx.stage.Stage
import java.util.*

class MocoSettingsDialog {
    fun showAndWait(stage: Stage): DialogResult {
        val resources = ResourceBundle.getBundle("moco_settings")
        val dialog = Stage()
        val controller = hu.otilsoft.moco.controller.MocoSettings(dialog)

        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/moco_settings.fxml"), resources)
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
