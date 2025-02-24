package hu.otilsoft.moco.controller

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.imageView
import javafx.fxml.FXML
import javafx.fxml.Initializable
import javafx.scene.control.Button
import javafx.scene.control.CheckBox
import javafx.stage.Stage
import java.net.URL
import java.util.*

class MocoSettings(val stage: Stage) : Initializable {
    val dialogResult : DialogResult = DialogResult(CANCEL)

    @FXML private lateinit var buttonOk: Button
    @FXML private lateinit var buttonCancel: Button
    @FXML private lateinit var checkBoxStartWithLast: CheckBox

    override fun initialize(url: URL, resources: ResourceBundle) {
        buttonOk.text = resources.getString("BUTTON.OK")
        buttonOk.graphic = imageView(resources, "BUTTON.OK.ICON")

        buttonCancel.text = resources.getString("BUTTON.CANCEL")
        buttonCancel.graphic = imageView(resources, "BUTTON.CANCEL.ICON")
    }

    @FXML
    fun onOkPressed() {
        dialogResult.action = OK
        dialogResult.data = mapOf("checkBoxStartWithLast" to checkBoxStartWithLast.isSelected)
        stage.close()
    }

    @FXML
    fun onCancelPressed() {
        stage.close()
    }
}
