package hu.otilsoft.moco.view

import hu.otilsoft.moco.*
import hu.otilsoft.moco.DialogResult.DialogAction.CANCEL
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.model.Mod
import javafx.application.Platform
import javafx.beans.binding.Bindings
import javafx.beans.property.SimpleBooleanProperty
import javafx.concurrent.Task
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.*
import javafx.scene.control.cell.CheckBoxListCell
import javafx.scene.control.cell.CheckBoxTreeCell
import javafx.stage.Modality
import javafx.stage.Stage
import javafx.util.Callback
import javafx.util.StringConverter
import java.net.URL
import java.nio.file.Path
import java.util.*
import java.util.regex.Pattern
import kotlin.io.path.nameWithoutExtension


class ArchiveContentDialog {
    fun showAndWait(stage: Stage, initials: Map<String, Any>): DialogResult {
        val dialogName = "archive_content"
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/${dialogName}.fxml"), ResourceBundle.getBundle(dialogName))
        val dialog = Stage()
        val controller = ArchiveContentController(dialog, initials)
        fxmlLoader.setController(controller)

        dialog.initOwner(stage)
        dialog.scene = Scene(fxmlLoader.load())
        dialog.onShown = OwnerCenterEventHandler()
        dialog.showAndWait()

        return controller.dialogResult
    }
}


class ArchiveContentController(private val dialog: Stage, private val initials: Map<String, Any>) : Initializable {
    val dialogResult = DialogResult(CANCEL)
    private var packageRoot: Path = defaultPath

    @FXML lateinit var textFieldModName: TextField
    @FXML lateinit var textFieldModVersion: TextField
    @FXML lateinit var textFieldModExternalId: TextField
    @FXML lateinit var choiceBoxSource: ChoiceBox<Mod.ExternalSource>
    @FXML lateinit var treeView: TreeView<IncludedFile>
    @FXML lateinit var buttonExtract: Button
    @FXML lateinit var buttonCancel: Button
    @FXML lateinit var listViewTags: ListView<Pair<String, SimpleBooleanProperty>>

    private fun parsePackageName() {
        val nexusPattern = "([\\w*,\\s]*)-(\\d*)-([\\d*,\\w*,-]*)-\\d+"
        val archiveName = (initials["archive"] as Path).nameWithoutExtension
        val matcher = Pattern.compile(nexusPattern).matcher(archiveName)
        if (matcher.matches()) {
            println("ITS A NEXUS STUFF")
            textFieldModName.text = matcher.group(1)
            textFieldModExternalId.text = matcher.group(2)
            textFieldModVersion.text = matcher.group(3).replace("-", ".")
            choiceBoxSource.selectionModel.select(Mod.ExternalSource.NEXUS)
        } else {
            textFieldModName.text = archiveName
            textFieldModVersion.text = archiveName
            choiceBoxSource.selectionModel.select(Mod.ExternalSource.LOCAL)
        }
    }

    override fun initialize(fxmlUrl: URL, resources: ResourceBundle) {
        dialog.icons.add(imageView(resources,"WINDOW.ICON").image)
        dialog.onCloseRequest = EventHandler { event ->
            if (buttonCancel.isDisable) {
                event.consume()
            }
        }
        dialog.initModality(Modality.WINDOW_MODAL)
        dialog.title = resources.getString("WINDOW.TITLE")

        buttonExtract.graphic = imageView(resources, "ICON.TRUE")
        val modNames = initials["modNames"] as List<String>
        buttonExtract.disableProperty().bind(Bindings.createBooleanBinding({ modNames.contains(textFieldModName.text) },textFieldModName.textProperty()))

        buttonCancel.graphic = imageView(resources, "ICON.FALSE")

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

        listViewTags.cellFactory = Callback {
            CheckBoxListCell(
                { item -> item.second },
                object : StringConverter<Pair<String, SimpleBooleanProperty>>() {
                    override fun toString(pair: Pair<String, SimpleBooleanProperty>) = pair.first
                    override fun fromString(value: String): Pair<String, SimpleBooleanProperty> = TODO("Not yet implemented")
                }
            )
        }
        val tags = initials["gameTags"] as Set<String>
        listViewTags.items.addAll(tags.map { it to SimpleBooleanProperty(false) })

        Thread(ScanTask(), "ScanTaskRunnerThread").start()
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
    @Suppress("unused")
    fun onCancel() {
        dialog.close()
    }

    @FXML
    @Suppress("unused")
    fun onExtract() {
        val selectedTags = listViewTags.items.filter { it.second.value }.map { it.first }
        dialogResult.action = OK
        dialogResult.data = mapOf(
            "name" to textFieldModName.text,
            "version" to textFieldModVersion.text,
            "externalId" to textFieldModExternalId.text,
            "source" to choiceBoxSource.selectionModel.selectedItem.name,
            "includes" to getIncludedFiles(),
            "packageRoot" to packageRoot,
            "tags" to selectedTags
        )
        dialog.close()
    }

    private inner class ScanTask : Task<Any>() {
        override fun call(): Any {
            val includedFile = IncludedFile("/")
            val rootItem = CheckBoxTreeItem(includedFile)
            rootItem.isSelected = true
            rootItem.selectedProperty().bindBidirectional(includedFile.includedProperty)

            val packageExtractor = createPackageExtractor(initials["archive"] as Path)
            val contentLines = packageExtractor.getContent()
            contentLines.forEach {
                createTree(rootItem, splitPath(it).toMutableList())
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

        private fun splitPath(path: Path): List<String> {
            val parts = mutableListOf<String>()
            var start = path
            while (true) {
                val parent = start.parent
                if (parent == null) {
                    parts.add(0, start.toString())
                    break
                }
                parts.add(0, parent.relativize(start).toString())
                start = parent
            }
            return parts
        }
    }

    data class IncludedFile(
        val displayFile: String,
        val path: Path = Path.of(displayFile),
        val includedProperty: SimpleBooleanProperty = SimpleBooleanProperty(true)
    )
}
