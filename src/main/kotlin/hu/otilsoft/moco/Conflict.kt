package hu.otilsoft.moco

import hu.otilsoft.moco.mod.Mod
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.*
import javafx.stage.Stage
import javafx.stage.WindowEvent
import java.net.URL
import java.nio.file.Path
import java.util.*

class ConflictView {
    fun showAndWait(stage: Stage, mod: Mod) {
        val resources = ResourceBundle.getBundle("conflicts")
        val dialog = Stage()
        val controller = ConflictController(dialog, mod)

        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/conflicts.fxml"), resources)
        fxmlLoader.setController(controller)

        dialog.scene = Scene(fxmlLoader.load())
        dialog.initOwner(stage)
        dialog.onShown = OwnerCenterEventHandler()
        dialog.showAndWait()
    }
}

class ConflictController(private val dialog: Stage, private val mod: Mod) : Initializable {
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
        buttonClose.graphic = imageView(resources,"ICON.TRUE")

        mod.winningConflicts
            .forEach { listViewWinners.items.add("${it.key} [${it.value.joinToString(", ") { mod -> mod.name }}]") }
        mod.losingConflicts
            .forEach { listViewLosers.items.add("${it.key} [${it.value.joinToString(", ") { mod -> mod.name }}]") }
        mod.noConflicts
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
