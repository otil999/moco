package hu.otilsoft.moco.view

import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.SaveGameManager
import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.saveGameMetadata
import javafx.beans.binding.Bindings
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


class SaveProfileManagerDialog {
    fun showAndWait(stage: Stage, saveGameManager: SaveGameManager) {
        val dialogName = "manage_save_profiles"
        val resources = ResourceBundle.getBundle(dialogName)
        val dialog = Stage()
        val controller = SaveProfileController(dialog, saveGameManager)

        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/$dialogName.fxml"), resources)
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.initOwner(stage)
        dialog.onShown = OwnerCenterEventHandler()
        dialog.showAndWait()
    }
}


class SaveProfileController(private val dialog: Stage, private val saveGameManager: SaveGameManager) : Initializable {
    @FXML lateinit var listViewProfiles: ListView<String>
    @FXML lateinit var textFieldAddSaveProfile: TextField
    @FXML lateinit var buttonAdd: Button
    @FXML lateinit var buttonOk: Button

    private class SaveProfileListCell(
        private val resources: ResourceBundle,
        private val saveGameManager: SaveGameManager
    ) : ListCell<String>() {
        private val hbox = HBox().apply { spacing = 5.0 }
        private val textField = TextField()

        private val renameButton = Button().apply {
            text = resources.getString("BUTTON.RENAME")
            onAction = EventHandler {
                saveGameManager.renameProfile(userData as String, textField.text)
                userData = textField.text
            }
        }

        private val deleteButton = Button().apply {
            text = resources.getString("BUTTON.DELETE")
            graphic = imageView(resources, "BUTTON.DELETE.ICON")
            onAction = EventHandler {
                saveGameManager.deleteProfile(userData as String)
                listView.items.remove(userData)
            }
        }

        init {
            hbox.children.addAll(textField, renameButton, deleteButton)
            HBox.setHgrow(textField, Priority.ALWAYS)
        }

        override fun updateItem(value: String?, empty: Boolean) {
            super.updateItem(value, empty)
            if (!empty) {
                graphic = hbox

                println("UPD:$value")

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

                deleteButton.disableProperty().bind(Bindings.size(listView.items).lessThanOrEqualTo(1))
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
                val textToAdd = textFieldAddSaveProfile.text
                textToAdd.isEmpty() || listViewProfiles.items.contains(textToAdd)
            }, textFieldAddSaveProfile.textProperty(), listViewProfiles.itemsProperty())
        )

        buttonOk.graphic = imageView(resources,"BUTTON.OK.ICON")
        listViewProfiles.cellFactory = Callback<ListView<String>, ListCell<String>> {
            SaveProfileListCell(resources, saveGameManager)
        }
        listViewProfiles.items.addAll(saveGameManager.availableProfiles())
    }

    @FXML
    fun onAddSaveProfile() {
        listViewProfiles.items.add(textFieldAddSaveProfile.text)
        saveGameManager.createProfile(textFieldAddSaveProfile.text)
    }

    @FXML
    fun onOk() {
        dialog.close()
    }
}
