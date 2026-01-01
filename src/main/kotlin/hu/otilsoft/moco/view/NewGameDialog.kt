package hu.otilsoft.moco.view

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.SupportedGame
import javafx.beans.binding.Bindings
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.geometry.Pos
import javafx.scene.Scene
import javafx.scene.control.*
import javafx.scene.image.Image
import javafx.scene.image.ImageView
import javafx.scene.layout.HBox
import javafx.stage.Modality
import javafx.stage.Stage
import javafx.util.Callback
import java.net.URL
import java.nio.file.Paths
import java.util.*


class NewGameDialog {
    private val dialogName = "new_game"

    fun showAndWait(stage: Stage, existingGames: List<SupportedGame>): DialogResult {
        val dialog = Stage()
        val controller = NewGameController(dialog, existingGames)
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/${dialogName}.fxml"), ResourceBundle.getBundle(dialogName))
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.initOwner(stage)
        dialog.initModality(Modality.WINDOW_MODAL)

        dialog.showAndWait()

        return controller.dialogResult
    }
}


class NewGameController(val stage: Stage, val existingGames: List<SupportedGame>) : Initializable {
    var dialogResult: DialogResult = DialogResult(CANCEL)

    @FXML private lateinit var listGames: ListView<Pair<String, SupportedGame>>
    @FXML private lateinit var buttonOk: Button
    @FXML private lateinit var buttonCancel: Button

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        stage.title = resources.getString("WINDOW.TITLE")
        stage.icons.add(Image(resources.getString("WINDOW.ICON")))
        stage.onShown = OwnerCenterEventHandler()

        listGames.cellFactory = Callback {
            object : ListCell<Pair<String, SupportedGame>>() {
                private val label = Label()

                init {
                    this.alignment = Pos.TOP_LEFT
                    label.contentDisplay = ContentDisplay.LEFT
                    label.graphicTextGap = 20.0
                    graphic = label
                }

                override fun updateItem(item: Pair<String, SupportedGame>?, empty: Boolean) {
                    super.updateItem(item, empty)
                    if (!empty && item != null) {
                        val graphic = imageView(resources, "${item.second}.ICON")
                        graphic.fitWidth = 64.0
                        graphic.fitHeight = 64.0
                        label.text = item.first
                        label.graphic = graphic
                    }
                }
            }
        }

        val availableGames = listOf(
            "The Elder Scrolls III: Morrowind" to SupportedGame.MORROWIND,
            "The Elder Scrolls IV: Oblivion" to SupportedGame.OBLIVION,
            "Fallout 3" to SupportedGame.FALLOUT3,
            "Fallout: New Vegas" to SupportedGame.NEWVEGAS,
            "Skyrim Special Edition" to SupportedGame.SKYRIM,
            "Fallout 4" to SupportedGame.FALLOUT4,
            "Starfield" to SupportedGame.STARFIELD,
            "Stalker: Clear Sky" to SupportedGame.STALKER_CLEAR_SKY
        )

        listGames.items.addAll(availableGames.filter { !existingGames.contains(it.second) })

        buttonOk.text = resources.getString("BUTTON.OK")
        buttonOk.graphic = imageView(resources, "BUTTON.OK.ICON")
        buttonOk.disableProperty().bind(Bindings.isNull(listGames.selectionModel.selectedItemProperty()))

        buttonCancel.text = resources.getString("BUTTON.CANCEL")
        buttonCancel.graphic = imageView(resources, "BUTTON.CANCEL.ICON")
    }

    @FXML
    fun onOkPressed() {
        dialogResult = DialogResult(
            OK,
            mapOf("supportedGame" to listGames.selectionModel.selectedItem.second)
        )
        stage.close()
    }

    @FXML
    fun onClose() {
        stage.close()
    }
}
