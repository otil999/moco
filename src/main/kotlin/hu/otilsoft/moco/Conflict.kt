package hu.otilsoft.moco

import hu.otilsoft.moco.mod.Mod
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.control.Button
import javafx.scene.control.ButtonType
import javafx.scene.control.Dialog
import javafx.stage.Stage
import java.net.URL
import java.util.*

class ConflictView {
    fun showAndWait(stage: Stage) {
        val resources = ResourceBundle.getBundle("conflicts")
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/conflicts.fxml"), resources)
        val dialog = Dialog<Unit>()
        val controller = ConflictController()
        fxmlLoader.setController(controller)
        dialog.dialogPane = fxmlLoader.load()
        dialog.initOwner(stage)

        val closeButton = dialog.dialogPane.lookupButton(ButtonType.CLOSE) as Button
        closeButton.text = resources.getString("BUTTON.CLOSE")
        closeButton.graphic = imageView(resources, "ICON.TRUE")
        closeButton.isDefaultButton = true

        dialog.showAndWait()
    }
}

class ConflictController : Initializable {
    @FXML lateinit var kk: Button

    override fun initialize(fxml: URL, resources: ResourceBundle) {
    }
}
