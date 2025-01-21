package hu.otilsoft.moco.controller

import hu.otilsoft.moco.Archive
import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.FXMod
import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Mod
import hu.otilsoft.moco.model.Profile
import hu.otilsoft.moco.split
import javafx.application.Platform
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.value.ChangeListener
import javafx.beans.value.ObservableValue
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

class InstallMod(private val dialog: Stage, private val game: Game, private val profile: Profile, private val archive: Archive) : Initializable {
    private var packageRoot: Path = Path.of("")

    var result: FXMod? = null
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

        textFieldModName.text = archive.pack.name
        textFieldModVersion.text = archive.pack.name

        val treeItemFactory: Callback<TreeView<IncludedFile>, TreeCell<IncludedFile>> = Callback { object : CheckBoxTreeCell<IncludedFile>() {
            private val treeViewContextMenu = ContextMenu()
                .apply {
                    items.add(MenuItem(resources.getString("TREEVIEW.CONTEXT_MENU.MARK_ROOT")))
                    onAction = EventHandler {
                        packageRoot = getPackageRootPath(treeView.selectionModel.selectedItem as CheckBoxTreeItem<IncludedFile>)
                        treeView.root = treeView.selectionModel.selectedItem
                    }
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
                val parentsToRoot = emptyList<String>().toMutableList()
                var item = treeItem
                while (item.parent != null) {
                    parentsToRoot.add(0, item.value.displayFile)
                    item = item.parent as CheckBoxTreeItem<IncludedFile>
                }
                return Path.of("", *parentsToRoot.toTypedArray())
            }
        } }
        treeView.cellFactory = treeItemFactory

        Thread(ScanTask(archive, treeView), "ScanTaskRunnerThread").start()
    }

    private fun extractAndInstallPackage(game: Game, archive: Archive): FXMod {
        val mod = Mod(game, textFieldModName.text, textFieldModVersion.text, archive.pack, contentRoot = packageRoot)

        Thread(
            UnpackTask(
                dialog,
                mod,
                archive.getCommandOfExtract(mod.mocoModDestinationPath),
                getExcludedFiles(),
                PrintStream(TextAreaContentOutputStream(textArea)),
                checkBoxAutoClose.isSelected
            ),
            "UnpackTaskRunnerThread"
        ).start()
        return FXMod(mod, profile)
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


data class IncludedFile(
    val displayFile: String,
    val path: Path = Path.of(displayFile),
    val includedProperty: SimpleBooleanProperty = SimpleBooleanProperty(true)
)


private class ScanTask(private val archive: Archive, private val treeView: TreeView<IncludedFile>) : Task<Any>() {
    private var excludedFiles = mutableSetOf<Path>()

    override fun call(): Any {
        val process = Runtime.getRuntime().exec(archive.getCommandOfList())
        process.waitFor()

        val includedFile = IncludedFile("/")

        val rootItem = CheckBoxTreeItem(includedFile)
        rootItem.isSelected = true
        rootItem.selectedProperty().bindBidirectional(includedFile.includedProperty)

        val contentLines = archive.getFilesByOutputOfListCommand(process.inputReader().readLines())
        contentLines.forEach {
            createTree(rootItem, it, it.split().toMutableList())
        }

        Platform.runLater { treeView.root = rootItem.apply { isExpanded = true } }

        return Any()
    }

    private fun createTree(startItem: CheckBoxTreeItem<IncludedFile>, path: Path, children: MutableList<String>) {
        var rootItem = startItem
        children.forEach { child ->
            val foundItem: CheckBoxTreeItem<IncludedFile>? = rootItem.children.find { it.value.displayFile == child } as CheckBoxTreeItem?
            if (foundItem != null) {
                rootItem = foundItem
            } else {
                val includedFile = IncludedFile(child, path)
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
    private val mod: Mod,
    private val unpackingCommand: Array<String>,
    private val exludedFiles: Set<Path>,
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
