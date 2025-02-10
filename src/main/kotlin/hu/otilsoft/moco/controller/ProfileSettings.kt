package hu.otilsoft.moco.controller

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.FXProfile
import javafx.fxml.FXML
import javafx.fxml.Initializable
import javafx.scene.control.Button
import javafx.scene.control.CheckBox
import javafx.scene.control.TextField
import javafx.stage.Stage
import java.net.URL
import java.util.*


class ProfileSettings(val stage: Stage, private val fxProfile: FXProfile) : Initializable {
    private lateinit var resources: ResourceBundle
    var dialogResult: DialogResult = DialogResult(CANCEL)

    @FXML lateinit var textFieldProfileName: TextField
    @FXML lateinit var checkBoxProfileSaves: CheckBox
    @FXML lateinit var buttonOk: Button
    @FXML lateinit var buttonCancel: Button

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        this.resources = resources

        textFieldProfileName.text = fxProfile.nameProperty.value
        checkBoxProfileSaves.isSelected =  fxProfile.profileSavesProperty.value

        buttonOk.text = resources.getString("BUTTON.OK")
        buttonOk.graphic = imageView(resources, "BUTTON.OK.ICON")

        buttonCancel.text = resources.getString("BUTTON.CANCEL")
        buttonCancel.graphic = imageView(resources, "BUTTON.CANCEL.ICON")
    }

    @FXML
    fun onButtonOkPressed() {
        dialogResult = DialogResult(OK, mapOf(
            "name" to textFieldProfileName.text,
            "profileSaves" to checkBoxProfileSaves.isSelected
        ))
        stage.close()
    }

    @FXML
    fun onButtonCancelPressed() {
        stage.close()
    }
}
