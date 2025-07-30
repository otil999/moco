package hu.otilsoft.moco.view

import hu.otilsoft.moco.DialogResult
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.Mod
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.Button
import javafx.scene.control.ChoiceBox
import javafx.scene.control.TextField
import javafx.scene.image.Image
import javafx.stage.Modality
import javafx.stage.Stage
import javafx.util.StringConverter
import java.net.URL
import java.util.*


class ModSettingsDialog {
    private val dialogName = "mod_settings"

    fun showAndWait(stage: Stage, initials: Map<String, Any>): DialogResult {
        val dialog = Stage()
        val controller = ModSettingsController(dialog, initials)
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/${dialogName}.fxml"), ResourceBundle.getBundle(dialogName))
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.initOwner(stage)
        dialog.initModality(Modality.WINDOW_MODAL)
        dialog.showAndWait()

        return controller.dialogResult
    }
}


class ModSettingsController(val stage: Stage, private val initials: Map<String, Any>) : Initializable {
    val dialogResult: DialogResult = DialogResult(CANCEL)

    @FXML private lateinit var textFieldModName: TextField
    @FXML private lateinit var textFieldModVersion: TextField
    @FXML private lateinit var textFieldModExternalId: TextField
    @FXML private lateinit var choiceBoxExternalSource: ChoiceBox<Mod.ExternalSource>
    @FXML private lateinit var buttonOk: Button
    @FXML private lateinit var buttonCancel: Button
    @FXML private lateinit var choiceBoxPrimaryTag: ChoiceBox<String>

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        stage.title = resources.getString("WINDOW.TITLE")
        stage.icons.add(Image(resources.getString("WINDOW.ICON")))
        stage.onShown = OwnerCenterEventHandler()

        textFieldModName.text = initials["name"] as String
        textFieldModVersion.text = initials["version"] as String
        textFieldModExternalId.text = initials["externalId"] as String

        choiceBoxExternalSource.items.addAll(Mod.ExternalSource.entries)
        choiceBoxExternalSource.converter = object : StringConverter<Mod.ExternalSource>() {
            override fun toString(value: Mod.ExternalSource?) = value?.internalName ?: Mod.ExternalSource.LOCAL.internalName
            override fun fromString(value: String?) = Mod.ExternalSource.of(value ?: Mod.ExternalSource.LOCAL.internalName)
        }
        choiceBoxExternalSource.selectionModel.select(initials["externalSource"] as Mod.ExternalSource)

        buttonOk.text = resources.getString("BUTTON.OK")
        buttonOk.graphic = imageView(resources, "BUTTON.OK.ICON")

        buttonCancel.text = resources.getString("BUTTON.CANCEL")
        buttonCancel.graphic = imageView(resources, "BUTTON.CANCEL.ICON")

        val modTags = initials["modTags"] as List<String>
        choiceBoxPrimaryTag.items.add(0, "")
        choiceBoxPrimaryTag.items.addAll(1, modTags)
        (initials["gameTags"] as Set<String>)
            .filter { !choiceBoxPrimaryTag.items.contains(it) }
            .forEach { choiceBoxPrimaryTag.items.add(it) }
        choiceBoxPrimaryTag.selectionModel.select(0)
    }

    @FXML
    fun onButtonOkPressed() {
        val selectedTag = choiceBoxPrimaryTag.selectionModel.selectedItem
        val tags = if (selectedTag.isEmpty()) emptyList() else listOf(selectedTag)

        dialogResult.action = OK
        dialogResult.data = mapOf(
            "name" to textFieldModName.text,
            "version" to textFieldModVersion.text,
            "externalId" to textFieldModExternalId.text,
            "externalSource" to choiceBoxExternalSource.selectionModel.selectedItem,
            "tags" to tags
        )
        stage.close()
    }

    @FXML
    fun onButtonCancelPressed() {
        stage.close()
    }
}
