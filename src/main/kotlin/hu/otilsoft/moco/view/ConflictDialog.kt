package hu.otilsoft.moco.view

import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.imageView
//import hu.otilsoft.moco.model.Conflict
import hu.otilsoft.moco.model.DetailedConflict
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.Button
import javafx.scene.control.ListView
import javafx.scene.control.TitledPane
import javafx.stage.Modality
import javafx.stage.Stage
import java.net.URL
import java.util.*


class ConflictDialog {
//    fun showAndWait(stage: Stage, conflict: Conflict) {
    fun showAndWait(stage: Stage, conflict: DetailedConflict) {
        val resources = ResourceBundle.getBundle("conflicts")
        val dialog = Stage()
        val controller = ConflictController(dialog, conflict)

        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/conflicts.fxml"), resources)
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.initOwner(stage)
        dialog.onShown = OwnerCenterEventHandler()
        dialog.showAndWait()
    }
}


//class ConflictController(private val dialog: Stage, private val conflict: Conflict) : Initializable {
class ConflictController(private val dialog: Stage, private val conflict: DetailedConflict) : Initializable {
    @FXML lateinit var buttonClose: Button
    @FXML lateinit var listViewWinners: ListView<String>
    @FXML lateinit var listViewLosers: ListView<String>
    @FXML lateinit var listViewNoConflicts: ListView<String>
    @FXML lateinit var titledPaneWinners: TitledPane
    @FXML lateinit var titledPaneLosers: TitledPane
    @FXML lateinit var titledPaneNoConflicts: TitledPane

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        dialog.icons.add(imageView(resources,"WINDOW.ICON").image)
        dialog.title = resources.getString("WINDOW.TITLE")
        dialog.initModality(Modality.WINDOW_MODAL)
        buttonClose.graphic = imageView(resources,"ICON.TRUE")

        conflict.winners
            .forEach { listViewLosers.items.add("${it.key} [${it.value.joinToString(", ") { mod -> mod.name }}]") }
        conflict.losers
            .forEach { listViewWinners.items.add("${it.key} [${it.value.joinToString(", ") { mod -> mod.name }}]") }
        conflict.noConflicts
            .forEach { listViewNoConflicts.items.add(it.toString()) }

        titledPaneWinners.isExpanded = listViewWinners.items.isNotEmpty()
        titledPaneLosers.isExpanded = listViewLosers.items.isNotEmpty()
        titledPaneNoConflicts.isExpanded = listViewNoConflicts.items.isNotEmpty()
    }

    @FXML
    fun onClose() {
        dialog.close()
    }
}
