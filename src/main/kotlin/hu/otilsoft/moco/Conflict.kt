package hu.otilsoft.moco

import hu.otilsoft.moco.mod.Mod
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.Button
import javafx.scene.control.ButtonType
import javafx.scene.control.Dialog
import javafx.scene.control.TreeItem
import javafx.scene.control.TreeView
import javafx.stage.Stage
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
    @FXML lateinit var treeViewNoConflicts: TreeView<String>

    override fun initialize(fxml: URL, resources: ResourceBundle) {
        dialog.icons.add(imageView(resources,"WINDOW.ICON").image)
        buttonClose.graphic = imageView(resources,"ICON.TRUE")
        treeViewNoConflicts.root = TreeItem("/")
        mod.content
            .forEach { createTree(treeViewNoConflicts.root, mod.contentRoot.relativize(it).toString().split("\\").toMutableList()) }
    }

    @FXML
    fun onClose() {
        dialog.close()
    }

    private fun createTree(startItem: TreeItem<String>, children: MutableList<String>) {
        val foundItem = startItem.children.find { it.value == children.first() }
        if (foundItem != null) {
            children.remove(children.first())
            return createTree(foundItem, children)
        }
        var rootItem = startItem
        children.forEach {
            val currentItem = TreeItem(it)
            rootItem.children.add(currentItem)
            rootItem = currentItem
            rootItem.isExpanded = true
        }
    }
}
