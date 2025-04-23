package hu.otilsoft.moco.view

import hu.otilsoft.moco.*
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Mod
import javafx.application.Platform
import javafx.beans.property.SimpleBooleanProperty
import javafx.concurrent.Task
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.geometry.Insets
import javafx.scene.Scene
import javafx.scene.control.*
import javafx.scene.control.cell.CheckBoxTreeCell
import javafx.scene.layout.BorderPane
import javafx.scene.layout.Priority
import javafx.scene.layout.VBox
import javafx.stage.Modality
import javafx.stage.Stage
import javafx.util.Callback
import javafx.util.StringConverter
import java.io.OutputStream
import java.io.PrintStream
import java.net.URL
import java.nio.BufferOverflowException
import java.nio.file.Path
import java.util.*
import java.util.regex.Pattern
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension


class InstallModDialog {
    private val dialogName = "install_mod"

    fun showAndWait(stage: Stage, selectedFile: Path, game: Game): DialogResult {
        val resources = ResourceBundle.getBundle(dialogName)
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/${dialogName}.fxml"), resources)
        val dialog = Stage()
        val controller = InstallModController(dialog, game, selectedFile)
        fxmlLoader.setController(controller)

        dialog.initOwner(stage)
        dialog.scene = Scene(fxmlLoader.load())
        dialog.onShown = OwnerCenterEventHandler()
        dialog.showAndWait()

        return controller.dialogResult
    }
}


class InstallModController(private val dialog: Stage, private val game: Game, private val pack: Path) : Initializable {
    val dialogResult = DialogResult(CANCEL)
    private var packageRoot: Path = defaultPath
    private val packageExtractor = createPackageExtractor(pack)

    @FXML lateinit var textFieldModName: TextField
    @FXML lateinit var textFieldModVersion: TextField
    @FXML lateinit var textFieldModExternalId: TextField
    @FXML lateinit var choiceBoxSource: ChoiceBox<Mod.ExternalSource>
    @FXML lateinit var treeView: TreeView<IncludedFile>
    @FXML lateinit var buttonInstall: Button
    @FXML lateinit var buttonClose: Button
    @FXML lateinit var checkBoxAutoClose: CheckBox

    private fun parsePackageName() {
        val nexusPattern = "([\\w*,\\s]*)-(\\d*)-([\\d*,\\w*,-]*)-\\d+"
        val matcher = Pattern.compile(nexusPattern).matcher(pack.nameWithoutExtension)
        if (matcher.matches()) {
            println("ITS A NEXUS STUFF")
            textFieldModName.text = matcher.group(1)
            textFieldModExternalId.text = matcher.group(2)
            textFieldModVersion.text = matcher.group(3).replace("-", ".")
            choiceBoxSource.selectionModel.select(Mod.ExternalSource.NEXUS)
        } else {
            textFieldModName.text = pack.nameWithoutExtension
            textFieldModVersion.text = pack.nameWithoutExtension
            choiceBoxSource.selectionModel.select(Mod.ExternalSource.LOCAL)
        }
    }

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

        choiceBoxSource.converter = object : StringConverter<Mod.ExternalSource>() {
            override fun toString(value: Mod.ExternalSource?) = value?.internalName ?: Mod.ExternalSource.LOCAL.internalName
            override fun fromString(value: String?) = Mod.ExternalSource.of(value ?: Mod.ExternalSource.LOCAL.internalName)
        }
        choiceBoxSource.items.addAll(Mod.ExternalSource.entries)

        parsePackageName()

        treeView.cellFactory = Callback { object : CheckBoxTreeCell<IncludedFile>() {
            private val treeViewContextMenu = ContextMenu()
                .apply {
                    items.add(
                        MenuItem(resources.getString("TREEVIEW.CONTEXT_MENU.MARK_ROOT"))
                        .apply {
                            onAction = EventHandler {
                                packageRoot = getPackageRootPath(treeView.selectionModel.selectedItem as CheckBoxTreeItem<IncludedFile>)
                                treeView.root = treeView.selectionModel.selectedItem
                            }
                        }
                    )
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

        Thread(ScanTask(), "ScanTaskRunnerThread").start()
    }

    private fun extractPackage(game: Game, printStream: PrintStream) {
        Thread(
            UnpackTask(
                game.mocoModsDir().resolve(textFieldModName.text),
                getIncludedFiles(),
                packageRoot,
                printStream,
                checkBoxAutoClose.isSelected
            ),
            "UnpackTaskRunnerThread"
        ).start()
    }

    private fun getIncludedFiles(): Set<Path> {
        val includedFiles = mutableSetOf<Path>()
        var i = 0
        while (true) {
            val item = treeView.getTreeItem(i) ?: break
            item.isExpanded = true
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
        val logView = createLogView()
        extractPackage(game, PrintStream(TextAreaContentOutputStream(logView)))
    }

    private fun createLogView(): ListView<String> {
        val logView = ListView<String>()
        val vbox = VBox()
        vbox.isFillWidth = true
        vbox.children.add(logView)
        VBox.setMargin(logView, Insets(0.0, 5.0, 5.0, 5.0))
        VBox.setVgrow(logView, Priority.ALWAYS)

        val borderPane = dialog.scene.root as BorderPane
        borderPane.center = vbox

        buttonClose.isDisable = true
        if (checkBoxAutoClose.isSelected) {
            (borderPane.bottom as ButtonBar).isDisable = true
        } else {
            buttonInstall.isDisable = true
        }

        return logView
    }


    private inner class ScanTask : Task<Any>() {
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

        override fun failed() {
            super.failed()
            ExceptionDialog().showAndWait(dialog, "Unable to scan mod package.", exception)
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


    private inner class UnpackTask(
        private val destDir: Path,
        private val includes: Set<Path>,
        private val packageRoot: Path,
        private val printStream: PrintStream,
        private val autoClose: Boolean
    ) : Task<Any>() {
        override fun call(): Any {
            packageExtractor.extract(destDir, includes, packageRoot, printStream)
            return Any()
        }

        override fun succeeded() {
            val mod = Mod(
                textFieldModName.text,
                textFieldModVersion.text,
                textFieldModExternalId.text,
                choiceBoxSource.selectionModel.selectedItem.name,
                origin = pack
            )
            game.buildModContent(mod)
            dialogResult.data = mapOf("mod" to mod)
            dialogResult.action = OK

            if (autoClose) {
                dialog.close()
            } else {
                Platform.runLater { buttonClose.isDisable = false }
            }
        }
    }


    private inner class TextAreaContentOutputStream(private val listView: ListView<String>) : OutputStream() {
        private val buffer = ByteArray(1024)
        private var index = 0

        override fun write(b: Int) {
            if (index == buffer.size) {
                throw BufferOverflowException()
            }
            buffer[index++] = b.toByte()
            if (b.toChar() == '\n') {
                val line = String(buffer.take(index - 1).toByteArray()).replace("\r", "")
                if (line.isNotEmpty()) {
                    Platform.runLater {
                        listView.items.add(line)
                        listView.scrollTo(line)
                    }
                }
                index = 0
            }
        }
    }

    data class IncludedFile(
        val displayFile: String,
        val path: Path = Path.of(displayFile),
        val includedProperty: SimpleBooleanProperty = SimpleBooleanProperty(true)
    )
}
