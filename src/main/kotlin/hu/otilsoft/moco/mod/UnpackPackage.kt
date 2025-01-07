package hu.otilsoft.moco.mod

import hu.otilsoft.moco.*
import javafx.application.Platform
import javafx.concurrent.Task
import javafx.event.ActionEvent
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Node
import javafx.scene.control.*
import javafx.scene.layout.GridPane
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
        val resources = ResourceBundle.getBundle("install_mod")
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/install_mod.fxml"), resources)
        val dialog = Dialog<String>()
        val controller = InstallModController(dialog, game, selectedFile)
        fxmlLoader.setController(controller)
        dialog.dialogPane = fxmlLoader.load()
        dialog.dialogPane.expandableContent = controller.scrollPaneTreeView
        dialog.initOwner(stage)

        val archive: Archive = createArchive(selectedFile)

        val installButton = dialog.dialogPane.lookupButton(ButtonType.OK) as Button
        installButton.text = resources.getString("BUTTON.INSTALL")
        installButton.graphic = imageView(resources, "ICON.TRUE")
        installButton.isDefaultButton = true
        installButton.addEventFilter(ActionEvent.ACTION, controller.createExtractEventHandler(game, archive))

        val cancelButton = dialog.dialogPane.lookupButton(ButtonType.CANCEL) as Button
        cancelButton.text = resources.getString("BUTTON.CANCEL")
        cancelButton.graphic = imageView(resources, "ICON.FALSE")

        Thread(ScanTask(archive, controller.treeView), "ScanTaskRunnerThread").start()

        dialog.showAndWait()

        return controller.mod
    }
}

class InstallModController(private val dialog: Dialog<String>, private val game: Game, private val packageFile: Path) : Initializable {
    private var packageRoot: Path = Path.of("")

    var mod: Mod? = null
        private set

    @FXML
    lateinit var textFieldModName: TextField

    @FXML
    lateinit var textFieldModVersion: TextField

    @FXML
    lateinit var textArea: TextArea

    @FXML
    lateinit var scrollPaneTreeView: ScrollPane

    @FXML
    lateinit var scrollPaneTextArea: ScrollPane

    @FXML
    lateinit var treeView: TreeView<String>

    @FXML
    lateinit var gridPane: GridPane

    override fun initialize(fxmlUrl: URL, resources: ResourceBundle) {
        gridPane.children.remove(scrollPaneTextArea)

        (dialog.dialogPane.scene.window as Stage).icons.add(imageView(resources,"WINDOW.ICON").image)
        (dialog.dialogPane.scene.window as Stage).onCloseRequest = EventHandler { event ->
            if (dialog.dialogPane.lookupButton(ButtonType.OK).isDisable) {
                event.consume()
            }
        }
        dialog.title = resources.getString("WINDOW.TITLE")
//        dialog.isResizable = true
        dialog.dialogPane.scene.window.sizeToScene()

        textFieldModName.text = packageFile.name
        textFieldModVersion.text = packageFile.name

        val treeItemFactory: Callback<TreeView<String>, TreeCell<String>> = Callback { object : TreeCell<String>() {
            private val treeViewContextMenu = ContextMenu()
                .apply {
                    items.add(MenuItem(resources.getString("TREEVIEW.CONTEXT_MENU.MARK_ROOT")))
                    onAction = EventHandler {
                        packageRoot = getPackageRootPath(treeView.selectionModel.selectedItem)
                        println(packageRoot)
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

    fun createExtractEventHandler(game: Game, archive: Archive): EventHandler<ActionEvent> {
        return EventHandler<ActionEvent> { event ->
            if (mod == null) {
                event.consume()
                textFieldModName.isDisable = true
                textFieldModVersion.isDisable = true
                val dialogPane = dialog.dialogPane
                dialogPane.buttonTypes.forEach { dialogPane.lookupButton(it).isDisable = true }
                extractAndInstallPackage(game, archive)
            }
        }
    }

    fun extractAndInstallPackage(game: Game, archive: Archive) {
        gridPane.children.remove(scrollPaneTreeView)
        gridPane.children.add(scrollPaneTextArea)
        scrollPaneTextArea.properties["gridpane-col-span"] = GridPane.REMAINING
        scrollPaneTextArea.properties["gridpane-row-span"] = GridPane.REMAINING

        gridPane.scene.window.sizeToScene()

        mod = Mod(game, textFieldModName.text, textFieldModVersion.text, packageFile, contentRoot = packageRoot)

        Thread(
            UnpackTask(
                dialog,
                mod!!,
                archive.getCommandOfExtract(mod!!.mocoModDestinationPath),
                PrintStream(TextAreaContentOutputStream(textArea))
            ),
            "UnpackTaskRunnerThread"
        ).start()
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
    private val dialog: Dialog<*>,
    private val mod: Mod,
    private val unpackingCommand: Array<String>,
    private val stdOutCaptureStream: PrintStream = System.out
) : Task<Any>() {
    override fun call(): Any {
        mod.unpack(unpackingCommand, stdOutCaptureStream)
        mod.buildContent()
        mod.save()
        return Any()
    }

    override fun succeeded() {
        dialog.close()
    }
}


private class TextAreaContentOutputStream(private val textArea: TextArea) : OutputStream() {
    override fun write(b: Int) {
        Platform.runLater { textArea.appendText(Char(b).toString()) }
    }
}
