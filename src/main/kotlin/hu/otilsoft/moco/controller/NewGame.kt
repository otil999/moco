package hu.otilsoft.moco.controller

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.imageView
import javafx.fxml.FXML
import javafx.fxml.Initializable
import javafx.geometry.Pos
import javafx.scene.control.*
import javafx.scene.layout.HBox
import javafx.stage.Stage
import javafx.util.Callback
import java.net.URL
import java.util.*

class NewGame(val stage: Stage) : Initializable {
    private lateinit var resources : ResourceBundle
    var dialogResult: DialogResult = DialogResult(CANCEL)

    @FXML
    lateinit var listGames: ListView<Pair<String, String>>
    @FXML
    lateinit var buttonOk: Button
    @FXML
    lateinit var buttonCancel: Button

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        this.resources = resources

        listGames.cellFactory = Callback {
            object : ListCell<Pair<String, String>>() {
                private val label = Label()

                init {
                    this.alignment = Pos.CENTER
                    label.contentDisplay = ContentDisplay.TOP
                    graphic = label
                }

                override fun updateItem(item: Pair<String, String>?, empty: Boolean) {
                    super.updateItem(item, empty)
                    if (!empty && item != null) {
                        val graphic = imageView(resources, "${item.second}.ICON")
                        graphic.fitWidth = 320.0
                        graphic.fitHeight = 48.0
                        label.text = item.first
                        label.graphic = graphic
                    }
                }
            }
        }

        listGames.items.addAll(listOf("The Elder Scrolls III: Morrowind" to "MORROWIND"))

        buttonOk.text = resources.getString("BUTTON.OK")
        buttonOk.graphic = imageView(resources, "BUTTON.OK.ICON")

        buttonCancel.text = resources.getString("BUTTON.CANCEL")
        buttonCancel.graphic = imageView(resources, "BUTTON.CANCEL.ICON")
    }

    @FXML
    fun onOkPressed() {
        dialogResult = DialogResult(
            OK,
            mapOf("name" to listGames.selectionModel.selectedItem)
        )
        stage.close()
    }

    @FXML
    fun onClose() {
        stage.close()
    }
}
