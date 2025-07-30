package hu.otilsoft.moco.view

import hu.otilsoft.moco.*
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import javafx.beans.binding.Bindings
import javafx.collections.FXCollections
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.*
import javafx.scene.layout.HBox
import javafx.scene.layout.Priority
import javafx.stage.Modality
import javafx.stage.Stage
import javafx.util.Callback
import java.net.URL
import java.util.*


class TagsManagerDialog {
    fun showAndWait(stage: Stage, gameMods: Set<String>): DialogResult {
        val dialogName = "manage_tags"
        val resources = ResourceBundle.getBundle(dialogName)
        val dialog = Stage()
        val controller = TagsController(dialog, gameMods)

        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/$dialogName.fxml"), resources)
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.initOwner(stage)
        dialog.onShown = OwnerCenterEventHandler()
        dialog.showAndWait()

        return controller.dialogResult
    }
}


class TagsController(private val dialog: Stage, private val gameMods: Set<String>) : Initializable {
    val dialogResult = DialogResult(CANCEL)

    @FXML lateinit var listViewTags: ListView<String>
    @FXML lateinit var textFieldNewTag: TextField
    @FXML lateinit var buttonAdd: Button
    @FXML lateinit var buttonOk: Button
    @FXML lateinit var buttonCancel: Button

    private class TagListCell(private val resources: ResourceBundle) : ListCell<String>() {
        private val hbox = HBox().apply { spacing = 5.0 }
        private val textField = TextField()

        private val renameButton = Button().apply {
            text = resources.getString("BUTTON.RENAME")
            onAction = EventHandler { userData = textField.text }
        }

        private val deleteButton = Button().apply {
            text = resources.getString("BUTTON.DELETE")
            graphic = imageView(resources, "BUTTON.DELETE.ICON")
            onAction = EventHandler { listView.items.remove(userData) }
        }

        init {
            hbox.children.addAll(textField, renameButton, deleteButton)
            HBox.setHgrow(textField, Priority.ALWAYS)
        }

        override fun updateItem(value: String?, empty: Boolean) {
            super.updateItem(value, empty)
            if (!empty) {
                graphic = hbox

                value?.let {
                    textField.text = it
                    renameButton.userData = value
                    deleteButton.userData = value
                }

                renameButton.disableProperty().bind(Bindings.createBooleanBinding(
                    { listView.items.contains(textField.text) },
                    textField.textProperty(),
                    listView.itemsProperty()
                ))
            } else {
                graphic = null
            }
        }
    }

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        dialog.icons.add(imageView(resources,"WINDOW.ICON").image)
        dialog.title = resources.getString("WINDOW.TITLE")
        dialog.initModality(Modality.WINDOW_MODAL)

        buttonAdd.graphic = imageView(resources, "BUTTON.ADD.ICON")
        buttonAdd.disableProperty().bind(
            Bindings.createBooleanBinding({
                val textToAdd = textFieldNewTag.text
                textToAdd.isEmpty() || listViewTags.items.contains(textToAdd)
            }, textFieldNewTag.textProperty(), listViewTags.itemsProperty())
        )

        buttonOk.graphic = imageView(resources,"BUTTON.OK.ICON")
        buttonCancel.graphic = imageView(resources,"BUTTON.CANCEL.ICON")
        listViewTags.cellFactory = Callback<ListView<String>, ListCell<String>> {
            TagListCell(resources)
        }
        listViewTags.items.addAll(FXCollections.observableSet(gameMods))
    }

    @FXML
    fun onAddTag() {
        listViewTags.items.add(textFieldNewTag.text)
        textFieldNewTag.text = ""
    }

    @FXML
    fun onOk() {
        dialogResult.action = OK
        dialogResult.data = mapOf("tags" to listViewTags.items.filter { it.isNotEmpty() }.toSet())
        dialog.close()
    }

    @FXML
    fun onCancel() {
        dialog.close()
    }
}
