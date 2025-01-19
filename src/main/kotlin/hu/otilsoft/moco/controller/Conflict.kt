package hu.otilsoft.moco.controller

import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.Conflict
import javafx.fxml.FXML
import javafx.fxml.Initializable
import javafx.scene.control.Button
import javafx.scene.control.ListView
import javafx.scene.control.TitledPane
import javafx.stage.Modality
import javafx.stage.Stage
import java.net.URL
import java.util.*

class Conflict(private val dialog: Stage, private val modConflict: Conflict) : Initializable {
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

        modConflict.winners
            .forEach { listViewWinners.items.add("${it.key} [${it.value.joinToString(", ") { mod -> mod.settings.name }}]") }
        modConflict.losers
            .forEach { listViewLosers.items.add("${it.key} [${it.value.joinToString(", ") { mod -> mod.settings.name }}]") }
        modConflict.noConflicts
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
