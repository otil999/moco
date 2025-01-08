package hu.otilsoft.moco.mod

import hu.otilsoft.moco.*
import javafx.application.Platform
import javafx.concurrent.Task
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.geometry.Insets
import javafx.scene.Scene
import javafx.scene.control.*
import javafx.scene.layout.BorderPane
import javafx.scene.layout.Priority
import javafx.scene.layout.VBox
import javafx.stage.Modality
import javafx.stage.Stage
import javafx.util.Callback
import java.io.OutputStream
import java.io.PrintStream
import java.net.URL
import java.nio.file.Path
import java.util.*
import kotlin.io.path.name


class InstallModView {
    fun showAndWait(stage: Stage, selectedFile: Path, game: Game): Mod? {
        val archive: Archive = createArchive(selectedFile)
        val resources = ResourceBundle.getBundle("install_mod")
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/install_mod.fxml"), resources)
        val dialog = Stage()
        val controller = InstallModController(dialog, game, archive)
        fxmlLoader.setController(controller)

        dialog.initOwner(stage)
        dialog.scene = Scene(fxmlLoader.load())
        dialog.onShown = OwnerCenterEventHandler()

        Thread(ScanTask(archive, controller.treeView), "ScanTaskRunnerThread").start()

        dialog.showAndWait()

        return controller.result
    }
}

class InstallModController(private val dialog: Stage, private val game: Game, private val archive: Archive) : Initializable {
    private var packageRoot: Path = Path.of("")

    var result: Mod? = null
        private set
    private lateinit var textArea: TextArea

    @FXML lateinit var textFieldModName: TextField
    @FXML lateinit var textFieldModVersion: TextField
    @FXML lateinit var treeView: TreeView<String>
    @FXML lateinit var buttonInstall: Button
    @FXML lateinit var buttonClose: Button
    @FXML lateinit var checkBoxAutoClose: CheckBox

    override fun initialize(fxmlUrl: URL, resources: ResourceBundle) {
        dialog.icons.add(imageView(resources,"WINDOW.ICON").image)
        dialog.onCloseRequest = EventHandler { event ->
            if (buttonClose.isDisable) {
                event.consume()
            }
        }
        dialog.initModality(Modality.WINDOW_MODAL)
        dialog.title = resources.getString("WINDOW.TITLE")

        buttonInstall.graphic = imageView(resources, "ICON.TRUE")
        buttonClose.graphic = imageView(resources, "ICON.FALSE")

        textFieldModName.text = archive.pack.name
        textFieldModVersion.text = archive.pack.name

        val treeItemFactory: Callback<TreeView<String>, TreeCell<String>> = Callback { object : TreeCell<String>() {
            private val treeViewContextMenu = ContextMenu()
                .apply {
                    items.add(MenuItem(resources.getString("TREEVIEW.CONTEXT_MENU.MARK_ROOT")))
                    onAction = EventHandler {
                        packageRoot = getPackageRootPath(treeView.selectionModel.selectedItem)
                        treeView.root = treeView.selectionModel.selectedItem
                        treeView.root.value = "/"
                    }
                }

            override fun updateItem(value: String?, empty: Boolean) {
                super.updateItem(value, empty)
                graphic = null
                if (empty) {
                    text = null
                } else {
                    text = value
                    contextMenu = null
                    if (treeItem != treeView.root && !treeItem.isLeaf) {
                        contextMenu = treeViewContextMenu
                    }
                }
            }

            private fun getPackageRootPath(treeItem: TreeItem<String>): Path {
                val parentsToRoot = emptyList<String>().toMutableList()
                var item = treeItem
                while (item.parent != null) {
                    parentsToRoot.add(0, item.value)
                    item = item.parent
                }
                return Path.of("", *parentsToRoot.toTypedArray())
            }
        } }
        treeView.cellFactory = treeItemFactory
    }

    private fun extractAndInstallPackage(game: Game, archive: Archive): Mod {
        val mod = Mod(game, textFieldModName.text, textFieldModVersion.text, archive.pack, contentRoot = packageRoot)

        Thread(
            UnpackTask(
                dialog,
                mod,
                archive.getCommandOfExtract(mod.mocoModDestinationPath),
                PrintStream(TextAreaContentOutputStream(textArea)),
                checkBoxAutoClose.isSelected
            ),
            "UnpackTaskRunnerThread"
        ).start()

        return mod
    }

    @FXML
    fun onClose() {
        dialog.close()
    }

    @FXML
    fun onInstall() {
        textArea = TextArea()
        textArea.isEditable = false
        val vbox = VBox()
        vbox.isFillWidth = true
        vbox.children.add(textArea)
        VBox.setMargin(textArea, Insets(0.0, 5.0, 5.0, 5.0))
        VBox.setVgrow(textArea, Priority.ALWAYS)

        val borderPane = dialog.scene.root as BorderPane
        borderPane.center = vbox

        if (checkBoxAutoClose.isSelected) {
            (borderPane.bottom as ButtonBar).isDisable = true
        } else {
            buttonInstall.isDisable = true
        }

        this.result = extractAndInstallPackage(game, archive)
    }
}


private class ScanTask(private val archive: Archive, private val treeView: TreeView<String>) : Task<Any>() {
    override fun call(): Any {
        val process = Runtime.getRuntime().exec(archive.getCommandOfList())
        process.waitFor()
        val contentLines = archive.getFilesByOutputOfListCommand(process.inputReader().readLines())
        println(contentLines)
        val rootItem = TreeItem("/")
        contentLines
            .map { it.toString() }
            .forEach { createTree(rootItem, it.split("\\").toMutableList()) }
        Platform.runLater { treeView.root = rootItem.apply { isExpanded = true } }
        return Any()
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


private class UnpackTask(
    private val dialog: Stage,
    private val mod: Mod,
    private val unpackingCommand: Array<String>,
    private val stdOutCaptureStream: PrintStream = System.out,
    private val autoClose: Boolean
) : Task<Any>() {
    override fun call(): Any {
        mod.unpack(unpackingCommand, stdOutCaptureStream)
        mod.buildContent()
        mod.save()
        return Any()
    }

    override fun succeeded() {
        if (autoClose) {
            dialog.close()
        }
    }
}


private class TextAreaContentOutputStream(private val textArea: TextArea) : OutputStream() {
    override fun write(b: Int) {
        Platform.runLater { textArea.appendText(Char(b).toString()) }
    }
}
