package hu.otilsoft.moco.mod

import hu.otilsoft.moco.*
import hu.otilsoft.moco.game.Game
import javafx.application.Platform
import javafx.concurrent.Task
import javafx.event.ActionEvent
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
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
        dialog.initOwner(stage)

        val archive: Archive = createArchive(selectedFile)

        val installButton = dialog.dialogPane.lookupButton(ButtonType.OK) as Button
        installButton.text = resources.getString("BUTTON.INSTALL")
        installButton.graphic = imageView(resources, "ICON.TRUE")
        installButton.isDefaultButton = true
        installButton.addEventFilter(ActionEvent.ACTION, controller.createExtractEventHandler(archive))

        val cancelButton = dialog.dialogPane.lookupButton(ButtonType.CANCEL) as Button
        cancelButton.text = resources.getString("BUTTON.CANCEL")
        cancelButton.graphic = imageView(resources, "ICON.FALSE")

        Thread(ScanTask(archive, controller.treeView), "ScanTaskRunnerThread").start()

        dialog.showAndWait()

        return controller.mod
    }
}

class InstallModController(private val dialog: Dialog<String>, private val game: Game, private val packageFile: Path) : Initializable {
    var mod: Mod? = null
        private set

    var contentRootIndex = Int.MIN_VALUE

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
        dialog.isResizable = true
        dialog.dialogPane.scene.window.sizeToScene()

        textFieldModName.text = packageFile.name
        textFieldModVersion.text = packageFile.name

        val treeItemFactory: Callback<TreeView<String>, TreeCell<String>> = Callback { object : TreeCell<String>() {
            private val treeViewContextMenu = ContextMenu()
                .apply {
                    items.add(MenuItem(resources.getString("TREEVIEW.CONTEXT_MENU.MARK_ROOT")))
                    onAction = EventHandler { contentRootIndex = treeView.selectionModel.selectedIndex }
                }

            override fun updateItem(value: String?, empty: Boolean) {
                super.updateItem(value, empty)
                graphic = null
                if (empty) {
                    text = null
                } else {
                    text = value
                    if (treeItem != treeView.root && !treeItem.isLeaf) {
                        contextMenu = treeViewContextMenu
                    }
                }
            }
        } }
        treeView.cellFactory = treeItemFactory
    }

    fun createExtractEventHandler(archive: Archive): EventHandler<ActionEvent> {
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
        println(gridPane.rowCount)

        gridPane.scene.window.sizeToScene()

        val packageRoot = Path.of(if (contentRootIndex == Int.MIN_VALUE) "" else treeView.getTreeItem(contentRootIndex).value)
        mod = Mod(game, packageFile, textFieldModName.text, textFieldModVersion.text, contentRoot = packageRoot)

        Thread(
            UnpackTask(
                dialog,
                mod!!,
                archive.extract(mod!!.mocoModDestinationPath, packageRoot),
                PrintStream(TextAreaContentOutputStream(textArea))
            ),
            "UnpackTaskRunnerThread"
        ).start()
    }
}


private class ScanTask(private val archive: Archive, private val treeView: TreeView<String>) : Task<Any>() {
    override fun call(): Any {
        val packageFile = Regex("^(\\d{4}-\\d{2}-\\d{2}\\s\\d{2}:\\d{2}:\\d{2})\\s(.{6})\\s*(\\d*)\\s*(\\d*)\\s*(.*)$")
        val process = Runtime.getRuntime().exec(archive.list())
        process.waitFor()
        val outputLines = process.inputReader().lines()
        val contentLines = mutableListOf<String>()
        var startBlock = false
        for (line in outputLines) {
            if (startBlock) {
                contentLines.add(line)
            }
            if (line.startsWith("---")) {
                startBlock = !startBlock
            }
        }
        val rootItem = TreeItem("<CONTENT>")
        contentLines
            .filter { packageFile.matches(it) }
            .map { packageFile.matchEntire(it)?.groups?.get(5)?.value }
            .forEach {
                val pathElements = it?.split("\\")
                if (pathElements != null) {
                    createTree(rootItem, pathElements.toMutableList())
                }
            }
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
        mod.createMetaData()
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
