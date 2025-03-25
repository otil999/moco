package hu.otilsoft.moco.view

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.Profile
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.Button
import javafx.scene.control.CheckBox
import javafx.scene.control.TextField
import javafx.scene.image.Image
import javafx.stage.Modality
import javafx.stage.Stage
import java.net.URL
import java.util.*


class ProfileSettingsDialog {
    private val dialogName = "profile_settings"

    fun showAndWait(stage: Stage, initials: Map<String, Any>): DialogResult {
        val dialog = Stage()
        val controller = ProfileSettingsController(dialog, initials)
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/${dialogName}.fxml"), ResourceBundle.getBundle(dialogName))
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.initOwner(stage)
        dialog.initModality(Modality.WINDOW_MODAL)
        dialog.showAndWait()

        return controller.dialogResult
    }
}


class ProfileSettingsController(val stage: Stage, private val initials: Map<String, Any>) : Initializable {
    val dialogResult: DialogResult = DialogResult(CANCEL)

    @FXML private lateinit var textFieldProfileName: TextField
    @FXML private lateinit var checkBoxProfileSaves: CheckBox
    @FXML private lateinit var checkBoxInvalidateArchives: CheckBox
    @FXML private lateinit var buttonOk: Button
    @FXML private lateinit var buttonCancel: Button

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        stage.title = resources.getString("WINDOW.TITLE")
        stage.icons.add(Image(resources.getString("WINDOW.ICON")))
        stage.onShown = OwnerCenterEventHandler()

        textFieldProfileName.text = initials["name"] as String
        textFieldProfileName.isDisable = textFieldProfileName.text == "Default"
        checkBoxProfileSaves.isSelected =  initials["profileSaves"] as Boolean
        checkBoxInvalidateArchives.isSelected =  initials["invalidateArchives"] as Boolean

        buttonOk.text = resources.getString("BUTTON.OK")
        buttonOk.graphic = imageView(resources, "BUTTON.OK.ICON")

        buttonCancel.text = resources.getString("BUTTON.CANCEL")
        buttonCancel.graphic = imageView(resources, "BUTTON.CANCEL.ICON")
    }

    @FXML
    fun onButtonOkPressed() {
        dialogResult.action = OK
        dialogResult.data = mapOf(
            "name" to textFieldProfileName.text,
            "profileSaves" to checkBoxProfileSaves.isSelected,
            "invalidateArchives" to checkBoxInvalidateArchives.isSelected
        )
        stage.close()
    }

    @FXML
    fun onButtonCancelPressed() {
        stage.close()
    }
}
