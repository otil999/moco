package hu.otilsoft.moco.view

import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.controller.Conflict
import javafx.fxml.FXMLLoader
import javafx.scene.Scene
import javafx.stage.Stage
import java.util.*
import hu.otilsoft.moco.model.Conflict as ModConflict

class ConflictDialog {
    fun showAndWait(stage: Stage, conflict: ModConflict) {
        val resources = ResourceBundle.getBundle("conflicts")
        val dialog = Stage()
        val controller = Conflict(dialog, conflict)

        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/conflicts.fxml"), resources)
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.initOwner(stage)
        dialog.onShown = OwnerCenterEventHandler()
        dialog.showAndWait()
    }
}
