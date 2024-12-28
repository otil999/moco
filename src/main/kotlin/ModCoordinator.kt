package hu.otilsoft

import hu.otilsoft.hu.otilsoft.moco.LoadOrderManager
import hu.otilsoft.hu.otilsoft.moco.Plugin
import hu.otilsoft.hu.otilsoft.moco.UnpackModController
import hu.otilsoft.hu.otilsoft.moco.UnpackModDialogResult
import javafx.application.Application
import javafx.application.Application.launch
import javafx.beans.property.BooleanProperty
import javafx.beans.property.ReadOnlyObjectWrapper
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleStringProperty
import javafx.beans.value.ChangeListener
import javafx.beans.value.ObservableValue
import javafx.collections.FXCollections
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.*
import javafx.scene.control.cell.CheckBoxTableCell
import javafx.scene.control.cell.PropertyValueFactory
import javafx.scene.image.Image
import javafx.scene.image.ImageView
import javafx.scene.input.ClipboardContent
import javafx.scene.input.DragEvent
import javafx.scene.input.MouseEvent
import javafx.scene.input.TransferMode
import javafx.stage.FileChooser
import javafx.stage.Stage
import javafx.util.Callback
import java.net.URL
import java.util.*

fun main(args: Array<String>) {
    launch(ProgressTrackerApplication::class.java, *args)
//    LoadOrderManager.backupPluginsFile()
//    val plugins = mutableMapOf<String, Boolean>()
//    providedPlugins.forEach { plugin -> plugins[plugin] = true }
//    userPlugins.forEach { plugin -> plugins[plugin] = false }
//    LoadOrderManager.writePluginsFile(plugins)

//    val mod = Mod(StarField(), "Starfield Gadgets", "1.8")
//    mod.unpack(Path.of("s:", "Modding", "Starfield", "animation", "Starfield Gadgets-8112-1-8-1718213362.rar"))
//    mod.buildContent(0)
//    mod.createMetaData()
//    mod.deploy()
//    mod.undeploy()
}

class ProgressTrackerApplication : Application() {
    override fun start(primaryStage: Stage) {
        MainView(primaryStage)
    }
}

class MainView(stage: Stage) {
    init {
        val plugins = LoadOrderManager.readPlugins()
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/main.fxml"), ResourceBundle.getBundle("main"))
        fxmlLoader.setController(MainController(stage, plugins))

        stage.scene = Scene(fxmlLoader.load())
        stage.show()
    }
}

private fun createDragDetectedEventHandler(cell: TableCell<PluginTableRowData, *>): EventHandler<MouseEvent> =
    EventHandler {
        val dragBoard = cell.startDragAndDrop(TransferMode.MOVE)
        val content = ClipboardContent()
        content.putString(cell.index.toString())
        dragBoard.setContent(content)
    }

private fun createDragOverEventHandler(cell: TableCell<PluginTableRowData, *>): EventHandler<DragEvent> =
    EventHandler { event ->
        val dragBoard = event.dragboard
        if (dragBoard.hasString()) {
            val srcIndex = dragBoard.string.toInt()
            if (cell.index != srcIndex) {
                event.acceptTransferModes(TransferMode.MOVE)
            }
        }
    }

private fun createDragDroppedEventHandler(cell: TableCell<PluginTableRowData, *>, table: TableView<PluginTableRowData>): EventHandler<DragEvent> =
    EventHandler { event ->
        val incomingIndex = event.dragboard.string.toInt()
        val incomingRow = table.items[incomingIndex]
        table.items.remove(incomingRow)
        table.items.add(cell.index, incomingRow)
        table.selectionModel.select(incomingRow)
        event.isDropCompleted = true
    }

open class SimpleTableCell(tableLoadOrder: TableView<PluginTableRowData>) : TableCell<PluginTableRowData, Any>() {
    init {
        onDragDetected = createDragDetectedEventHandler(this)
        onDragOver = createDragOverEventHandler(this)
        onDragDropped = createDragDroppedEventHandler(this, tableLoadOrder)
    }

    override fun updateItem(item: Any?, empty: Boolean) {
        super.updateItem(item, empty)
        text = if (empty) null else item.toString()
    }
}

class IndexTableCell(tableLoadOrder: TableView<PluginTableRowData>) : SimpleTableCell(tableLoadOrder) {
    override fun updateItem(item: Any?, empty: Boolean) {
        text = if (empty) null else index.toString()
    }
}

data class PluginTableRowData(var plugin: Plugin) {
    var enabledProperty = SimpleBooleanProperty(plugin.enabled)

    init {
        enabledProperty.addListener(object : ChangeListener<Boolean> {
            override fun changed(observableValue: ObservableValue<out Boolean>, oldValue: Boolean, newValue: Boolean) {
                plugin.enabled = newValue
            }
        })
    }
}

class MainController(private val stage: Stage, private val plugins: List<Plugin>) : Initializable {
    private val fileChooser = FileChooser()

    private fun imageView(resources: ResourceBundle, id: String): ImageView = ImageView(Image(resources.getString(id)))

    override fun initialize(fxmlUrl: URL, resources: ResourceBundle) {
        stage.icons.add(Image(resources.getString("WINDOW.MAIN.ICON")))
        stage.title = resources.getString("WINDOW.MAIN.TITLE")
        stage.width = 1024.0
        stage.height = 768.0

        val enabledTableColumn = tableLoadOrder.columns[0] as TableColumn<PluginTableRowData, Boolean>
        val checkBoxCellFactory: Callback<TableColumn<PluginTableRowData, Boolean>, TableCell<PluginTableRowData, Boolean>> = Callback {
            CheckBoxTableCell<PluginTableRowData, Boolean>().apply {
                onDragDetected = createDragDetectedEventHandler(this)
                onDragOver = createDragOverEventHandler(this)
                onDragDropped = createDragDroppedEventHandler(this, tableLoadOrder)
            }
        }
        enabledTableColumn.cellFactory = checkBoxCellFactory
        enabledTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<PluginTableRowData, Boolean>, ObservableValue<Boolean>> {
            data -> data.value.enabledProperty
        }

        val indexTableColumn = tableLoadOrder.columns[1] as TableColumn<Plugin, Int>
        val indexCellFactory: Callback<TableColumn<Plugin, Int>, TableCell<Plugin, Int>> = Callback { IndexTableCell(tableLoadOrder) as TableCell<Plugin, Int> }
        indexTableColumn.cellFactory = indexCellFactory

        val pluginTableColumn = tableLoadOrder.columns[2] as TableColumn<PluginTableRowData, String>
        val stringCellFactory: Callback<TableColumn<PluginTableRowData, String>, TableCell<PluginTableRowData, String>> = Callback { SimpleTableCell(tableLoadOrder) as TableCell<PluginTableRowData, String> }
        pluginTableColumn.cellFactory = stringCellFactory
        pluginTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<PluginTableRowData, String>, ObservableValue<String>> {
            data -> SimpleStringProperty(data.value.plugin.name)
        }

        tableLoadOrder.items.addAll(FXCollections.observableArrayList(plugins.map { plugin -> PluginTableRowData(plugin) }.toList()))
        tableLoadOrder.isEditable = true

        fileChooser.title = resources.getString("WINDOW.MOD_FILE_CHOOSER.TITLE")
        buttonAddMod.graphic = imageView(resources,"BUTTON.ADD_MOD.ICON")
        buttonApplyLoadOrderChanges.graphic = imageView(resources,"BUTTON.APPLY_LOAD_ORDER_CHANGES.ICON")
    }

    @FXML
    lateinit var buttonAddMod: Button

    @FXML
    lateinit var buttonApplyLoadOrderChanges: Button

    @FXML
    lateinit var tableLoadOrder: TableView<PluginTableRowData>

    @FXML
    fun onAddModButtonPressed() {
        val selectedFile = FileChooser().showOpenDialog(stage)
        if (selectedFile != null) {
            val dialog = Dialog<UnpackModDialogResult>()
            val fxmlLoader = FXMLLoader(
                this.javaClass.getResource("/install_mod.fxml"),
                ResourceBundle.getBundle("install_mod")
            )
            fxmlLoader.setController(UnpackModController(selectedFile, dialog))

            dialog.dialogPane = DialogPane()
            dialog.dialogPane.content = fxmlLoader.load()

            val result = dialog.showAndWait()
            if (result.get().success) {
                result.get().mod!!.buildContent(0)
                result.get().mod!!.createMetaData()
            }
        }
    }

    @FXML
    fun onApplyLoadOrderChanges() {
        val plugins = tableLoadOrder.items.map { item -> Plugin(item.plugin.name, item.plugin.enabled)}
        LoadOrderManager.writePluginsFile(plugins)
    }
}
