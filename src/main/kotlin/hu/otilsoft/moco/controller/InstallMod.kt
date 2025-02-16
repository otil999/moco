package hu.otilsoft.moco.controller

import hu.otilsoft.moco.PackageExtractor
import hu.otilsoft.moco.createPackageExtractor
import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Mod
import hu.otilsoft.moco.split
import javafx.application.Platform
import javafx.beans.property.SimpleBooleanProperty
import javafx.concurrent.Task
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.Initializable
import javafx.geometry.Insets
import javafx.scene.control.*
import javafx.scene.control.cell.CheckBoxTreeCell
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

class InstallMod(private val dialog: Stage, private val game: Game, private val pack: Path) : Initializable {
    private var packageRoot: Path = Path.of("")
    private val packageExtractor = createPackageExtractor(pack)

    var result: Mod? = null
        private set
    private lateinit var textArea: TextArea

    @FXML lateinit var textFieldModName: TextField
    @FXML lateinit var textFieldModVersion: TextField
    @FXML lateinit var treeView: TreeView<IncludedFile>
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

        textFieldModName.text = pack.name
        textFieldModVersion.text = pack.name

        val treeItemFactory: Callback<TreeView<IncludedFile>, TreeCell<IncludedFile>> = Callback { object : CheckBoxTreeCell<IncludedFile>() {
            private val treeViewContextMenu = ContextMenu()
                .apply {
                    items.add(MenuItem(resources.getString("TREEVIEW.CONTEXT_MENU.MARK_ROOT"))
                        .apply {
                            onAction = EventHandler {
                                packageRoot = getPackageRootPath(treeView.selectionModel.selectedItem as CheckBoxTreeItem<IncludedFile>)
                                treeView.root = treeView.selectionModel.selectedItem
                            }
                        }
                    )
//                    items.add(MenuItem(resources.getString("TREEVIEW.CONTEXT_MENU.RENAME")))
                }

            override fun updateItem(value: IncludedFile?, empty: Boolean) {
                super.updateItem(value, empty)
                if (empty) {
                    text = null
                } else {
                    text = value?.displayFile
                    contextMenu = null
                    if (treeItem != treeView.root && !treeItem.isLeaf) {
                        contextMenu = treeViewContextMenu
                    }
                }
            }

            private fun getPackageRootPath(treeItem: CheckBoxTreeItem<IncludedFile>): Path {
                val parentsToRoot = mutableListOf<String>()
                var item = treeItem
                while (item.parent != null) {
                    parentsToRoot.add(0, item.value.displayFile)
                    item = item.parent as CheckBoxTreeItem<IncludedFile>
                }
                return Path.of("", *parentsToRoot.toTypedArray())
            }
        } }
        treeView.cellFactory = treeItemFactory

        Thread(ScanTask(packageExtractor, treeView), "ScanTaskRunnerThread").start()
    }

    private fun extractAndInstallPackage(game: Game, printStream: PrintStream): Mod {
        Thread(
            UnpackTask(
                dialog,
                packageExtractor,
                game.mocoModsDir().resolve(textFieldModName.text),
//                getExcludedFiles(),
                getIncludedFiles(),
                packageRoot,
                printStream,
                checkBoxAutoClose.isSelected
            ),
            "UnpackTaskRunnerThread"
        ).start()

        return Mod(game, textFieldModName.text, textFieldModVersion.text, pack)
    }

    private fun getExcludedFiles(): Set<Path> {
        val excludedFiles = mutableSetOf<Path>()
        var i = 0
        while (true) {
            val item = treeView.getTreeItem(i) ?: break
            if (!item.value.includedProperty.value) {
                excludedFiles.add(item.value.path)
            }
            i++
        }
        return excludedFiles
    }

    private fun getIncludedFiles(): Set<Path> {
        val includedFiles = mutableSetOf<Path>()
        var i = 0
        while (true) {
            val item = treeView.getTreeItem(i) ?: break
            if (item.isLeaf && item.value.includedProperty.value) {
                includedFiles.add(item.value.path)
            }
            i++
        }
        return includedFiles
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
        this.result = extractAndInstallPackage(game, PrintStream(TextAreaContentOutputStream(textArea)))
    }
}


data class IncludedFile(
    val displayFile: String,
    val path: Path = Path.of(displayFile),
    val includedProperty: SimpleBooleanProperty = SimpleBooleanProperty(true)
)


private class ScanTask(private val packageExtractor: PackageExtractor, private val treeView: TreeView<IncludedFile>) : Task<Any>() {
    override fun call(): Any {
        val includedFile = IncludedFile("/")
        val rootItem = CheckBoxTreeItem(includedFile)
        rootItem.isSelected = true
        rootItem.selectedProperty().bindBidirectional(includedFile.includedProperty)

        val contentLines = packageExtractor.getContent()
        contentLines.forEach {
            createTree(rootItem, it.split().toMutableList())
        }

        Platform.runLater { treeView.root = rootItem.apply { isExpanded = true } }

        return Any()
    }

    private fun createTree(startItem: CheckBoxTreeItem<IncludedFile>, children: MutableList<String>) {
        var rootItem = startItem
        var myPath: Path? = null
        children.forEach { child ->
            myPath = myPath?.resolve(child) ?: Path.of(child)
            val foundItem: CheckBoxTreeItem<IncludedFile>? = rootItem.children.find { it.value.displayFile == child } as CheckBoxTreeItem?
            if (foundItem != null) {
                rootItem = foundItem
            } else {
                val includedFile = IncludedFile(child, myPath!!)
                val currentItem = CheckBoxTreeItem(includedFile)
                currentItem.isSelected = true
                currentItem.selectedProperty().bindBidirectional(includedFile.includedProperty)
                rootItem.children.add(currentItem)
                rootItem = currentItem
                rootItem.isExpanded = true
            }
        }
    }
}


private class UnpackTask(
    private val dialog: Stage,
    private val packageExtractor: PackageExtractor,
    private val destDir: Path,
//    private val excludes: Set<Path>,
    private val includes: Set<Path>,
    private val packageRoot: Path,
    private val printStream: PrintStream,
    private val autoClose: Boolean
) : Task<Any>() {
    override fun call(): Any {
//        packageExtractor.extract(destDir, excludes, packageRoot, printStream)
        packageExtractor.extract(destDir, includes, packageRoot, printStream)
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
