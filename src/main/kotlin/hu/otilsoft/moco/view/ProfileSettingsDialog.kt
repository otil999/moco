package hu.otilsoft.moco.view

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.controller.ProfileSettings
import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.FXGame
import hu.otilsoft.moco.model.FXProfile
import javafx.fxml.FXMLLoader
import javafx.scene.Scene
import javafx.scene.image.Image
import javafx.stage.Modality
import javafx.stage.Stage
import java.util.*


class ProfileSettingsDialog {
    fun showAndWait(stage: Stage, fxProfile: FXProfile): DialogResult {
        val resources = ResourceBundle.getBundle("profile_settings")
        val dialog = Stage()
        val controller = ProfileSettings(dialog, fxProfile)

        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/profile_settings.fxml"), resources)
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
