package hu.otilsoft.moco

import hu.otilsoft.moco.loadorder.LoadOrderManager
import hu.otilsoft.moco.loadorder.Plugin
import hu.otilsoft.moco.mod.*
import javafx.application.Application
import javafx.beans.binding.Bindings
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleIntegerProperty
import javafx.beans.property.SimpleStringProperty
import javafx.beans.value.ObservableValue
import javafx.collections.FXCollections
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.*
import javafx.scene.control.cell.CheckBoxTableCell
import javafx.scene.image.Image
import javafx.scene.input.ClipboardContent
import javafx.scene.input.DragEvent
import javafx.scene.input.MouseEvent
import javafx.scene.input.TransferMode
import javafx.stage.DirectoryChooser
import javafx.stage.FileChooser
import javafx.stage.Stage
import javafx.util.Callback
import java.net.URL
import java.nio.file.Path
import java.time.LocalDateTime
import java.util.*
import kotlin.io.path.name


class ModCoordinatorApplication : Application() {
    override fun start(primaryStage: Stage) {
        MainView(primaryStage)
    }
}

class MainView(stage: Stage) {
    init {
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/main.fxml"), ResourceBundle.getBundle("main"))
        fxmlLoader.setController(MainController(stage))

        stage.scene = Scene(fxmlLoader.load())
        stage.show()
    }
}

private fun createRowDragDetectedEventHandler(row: TableRow<*>): EventHandler<MouseEvent> =
    EventHandler {
        val dragBoard = row.startDragAndDrop(TransferMode.MOVE)
        val content = ClipboardContent()
        content.putString(row.index.toString())
        dragBoard.setContent(content)
    }

private fun createRowDragOverEventHandler(row: TableRow<*>): EventHandler<DragEvent> =
    EventHandler { event ->
        val dragBoard = event.dragboard
        if (dragBoard.hasString()) {
            val srcIndex = dragBoard.string.toInt()
            if (row.index != srcIndex && !row.isEmpty) {
                event.acceptTransferModes(TransferMode.MOVE)
            }
        }
    }

private fun <T> createRowDragDroppedEventHandler(row: TableRow<T>): EventHandler<DragEvent> =
    EventHandler { event ->
        val incomingIndex = event.dragboard.string.toInt()
        val tableView = row.tableView
        val tableItems = tableView.items
        val incomingRow = tableItems[incomingIndex] as T
        tableItems.remove(incomingRow)
        tableItems.add(row.index, incomingRow)
        tableView.selectionModel.select(incomingRow)
        event.isDropCompleted = true
    }

open class SimpleTableCell : TableCell<Plugin, Any>() {
    override fun updateItem(item: Any?, empty: Boolean) {
        super.updateItem(item, empty)
        text = if (empty) null else item.toString()
    }
}

class IndexTableCell : SimpleTableCell() {
    override fun updateItem(item: Any?, empty: Boolean) {
        text = if (empty) null else index.toString()
    }
}

class MainController(private val stage: Stage) : Initializable {
    private val fileChooser = FileChooser()
    private val game: Game = StarField()
    private val profile = Profile(game, DEFAULT_PROFILE)
    private val modDirectoryChooser = DirectoryChooser()
    private lateinit var resources: ResourceBundle

    override fun initialize(fxmlUrl: URL, resources: ResourceBundle) {
        this.resources = resources

        game.loadSettings()
        textFieldMocoDataDir.textProperty().value = game.mocoDataDir.toString()
        textFieldMocoDataDir.textProperty().addListener { _, _, new -> game.mocoDataDir = Path.of(new) }
        textFieldGameDir.textProperty().value = game.gameRoot.toString()
        textFieldGameDir.textProperty().addListener { _, _, new -> game.gameRoot = Path.of(new) }
        textFieldGamePluginsDir.textProperty().value = game.gameModDir.toString()
        textFieldGamePluginsDir.textProperty().addListener { _, _, new -> game.gameModDir = Path.of(new) }

        choiceBoxProfile.items.add(profile.name)
        choiceBoxProfile.selectionModel.select(0)

        stage.icons.add(Image(resources.getString("WINDOW.MAIN.ICON")))
        stage.title = "${resources.getString("WINDOW.MAIN.TITLE")} [${game.name}: ${profile.name}]"
        stage.width = 1024.0
        stage.height = 768.0

        val enabledTableColumn = tableLoadOrder.columns[0] as TableColumn<Plugin, Boolean>
        val checkBoxCellFactory: Callback<TableColumn<Plugin, Boolean>, TableCell<Plugin, Boolean>> = Callback { CheckBoxTableCell() }
        enabledTableColumn.cellFactory = checkBoxCellFactory
        enabledTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<Plugin, Boolean>, ObservableValue<Boolean>> {
            data -> SimpleBooleanProperty(data.value.enabled).apply {
                addListener { _, _, newValue -> data.value.enabled = newValue }
            }
        }

        val indexTableColumn = tableLoadOrder.columns[1] as TableColumn<Plugin, Int>
        val indexCellFactory: Callback<TableColumn<Plugin, Int>, TableCell<Plugin, Int>> = Callback { IndexTableCell() as TableCell<Plugin, Int> }
        indexTableColumn.cellFactory = indexCellFactory

        val pluginTableColumn = tableLoadOrder.columns[2] as TableColumn<Plugin, String>
        val stringCellFactory: Callback<TableColumn<Plugin, String>, TableCell<Plugin, String>> = Callback { SimpleTableCell() as TableCell<Plugin, String> }
        pluginTableColumn.cellFactory = stringCellFactory
        pluginTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<Plugin, String>, ObservableValue<String>> {
            data -> SimpleStringProperty(data.value.name)
        }

        val modIndexTableColumn = tableMods.columns[0] as TableColumn<Mod, Int>
        modIndexTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<Mod, Int>, ObservableValue<Int>> {
            data -> SimpleIntegerProperty(data.tableView.items.indexOf(data.value)) as ObservableValue<Int>
        }
        val modDeployedTableColumn = tableMods.columns[1] as TableColumn<Mod, Boolean>
        val modDeployedCellFactory: Callback<TableColumn<Mod, Boolean>, TableCell<Mod, Boolean>> = Callback { CheckBoxTableCell() }
        modDeployedTableColumn.cellFactory = modDeployedCellFactory
        modDeployedTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<Mod, Boolean>, ObservableValue<Boolean>> {
            data -> SimpleBooleanProperty(profile.mods[data.value] != LocalDateTime.MIN)
        }
        val modNameTableColumn = tableMods.columns[2] as TableColumn<Mod, String>
        modNameTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<Mod, String>, ObservableValue<String>> {
                data -> SimpleStringProperty(data.value.name)
        }
        val modVersionTableColumn = tableMods.columns[3] as TableColumn<Mod, String>
        modVersionTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<Mod, String>, ObservableValue<String>> {
                data -> SimpleStringProperty(data.value.version)
        }
        val modDeployTimeTableColumn = tableMods.columns[4] as TableColumn<Mod, String>
        modDeployTimeTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<Mod, String>, ObservableValue<String>> {
            data ->
                val modDeployTime = profile.mods[data.value]
                SimpleStringProperty(if (modDeployTime == LocalDateTime.MIN) "" else modDeployTime.toString())
        }

        tableLoadOrder.rowFactory = Callback<TableView<Plugin>, TableRow<Plugin>> {
            TableRow<Plugin>().apply {
                onDragDetected = createRowDragDetectedEventHandler(this)
                onDragOver = createRowDragOverEventHandler(this)
                onDragDropped = createRowDragDroppedEventHandler(this)
            }
        }

        tableLoadOrder.items.addAll(FXCollections.observableArrayList(profile.plugins))
        tableLoadOrder.isEditable = true

        tableMods.rowFactory = Callback<TableView<Mod>, TableRow<Mod>> {
            TableRow<Mod>().also {
                createTableRowContextMenu(it, resources)
            }.apply {
                onDragDetected = createRowDragDetectedEventHandler(this)
                onDragOver = createRowDragOverEventHandler(this)
                onDragDropped = createRowDragDroppedEventHandler(this)
            }
        }
        tableMods.items.addAll(FXCollections.observableArrayList(profile.mods.keys))
        tableMods.isEditable = false

        fileChooser.title = resources.getString("WINDOW.MOD_FILE_CHOOSER.TITLE")
        buttonAddPackedMod.graphic = imageView(resources,"BUTTON.ADD_PACKED_MOD.ICON")
        buttonAddUnpackedMod.graphic = imageView(resources,"BUTTON.ADD_UNPACKED_MOD.ICON")
        buttonApplyLoadOrderChanges.graphic = imageView(resources,"BUTTON.APPLY_LOAD_ORDER_CHANGES.ICON")

        modDirectoryChooser.initialDirectory = game.mocoGameModsDir.toFile()
        modDirectoryChooser.title = resources.getString("WINDOW.MOD_DIRECTORY_CHOOSER.TITLE")

        buttonApplyGameChanges.graphic = imageView(resources,"BUTTON.APPLY_GAME_CHANGES.ICON")
    }

    private fun createTableRowContextMenu(tableRow: TableRow<Mod>, resources: ResourceBundle) {
        val contextMenu = ContextMenu().apply {
            items.addAll(
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.DEPLOY")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item
                        profile.deployMod(mod)
                        tableRow.tableView.refresh()

                        val modPlugins = mod.masters.map { Plugin(it.name)}
                        tableLoadOrder.items.addAll(modPlugins)
                        tableLoadOrder.refresh()
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.UNDEPLOY")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item
                        profile.undeployMod(mod)
                        tableRow.tableView.refresh()

                        val modPlugins = mod.masters.map { Plugin(it.name)}
                        tableLoadOrder.items.removeAll(modPlugins)
                        tableLoadOrder.refresh()
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.CHECK_CONFLICT")).apply {
                    onAction = EventHandler { _ -> run {
                        val conflictingMods = tableRow.item.checkConflicts(tableRow.tableView.items)
                        conflictingMods
                            .map { it.value.name }
                            .toSet()
                            .forEach { println(it) }
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.UNINSTALL")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item
                        profile.uninstallMod(mod)
                        tableRow.tableView.items.remove(mod)
                        tableRow.tableView.refresh()
                    } }
                }
            )
        }
        tableRow.contextMenuProperty().bind(
            Bindings.`when`(tableRow.emptyProperty()).then(null as ContextMenu?).otherwise(contextMenu)
        )
    }

    @FXML
    lateinit var buttonAddPackedMod: Button

    @FXML
    lateinit var buttonAddUnpackedMod: Button

    @FXML
    lateinit var buttonApplyLoadOrderChanges: Button

    @FXML
    lateinit var tableLoadOrder: TableView<Plugin>

    @FXML
    lateinit var tableMods: TableView<Mod>

    @FXML
    lateinit var choiceBoxProfile: ChoiceBox<String>

    @FXML
    lateinit var textFieldMocoDataDir: TextField

    @FXML
    lateinit var textFieldGameDir: TextField

    @FXML
    lateinit var textFieldGamePluginsDir: TextField

    @FXML
    lateinit var buttonApplyGameChanges: Button

    @FXML
    fun onAddPackedModButtonPressed() {
        val selectedFile = FileChooser().showOpenDialog(stage)
        if (selectedFile != null) {
            val mod = InstallModView().showAndWait(stage, selectedFile.toPath(), game)
            if (mod != null) {
                profile.addMod(mod)
                tableMods.items.add(mod)
            }
        }
    }

    @FXML
    fun onAddUnpackedModButtonPressed() {
//        val selectedFolder = modDirectoryChooser.showDialog(stage)
//        if (selectedFolder != null) {
//            val dialog = Dialog<InstallModDialogResult>()
//            val fxmlLoader = FXMLLoader(
//                this.javaClass.getResource("/install_mod.fxml"),
//                ResourceBundle.getBundle("install_mod")
//            )
//            val controller = UnpackModController(selectedFile, dialog).apply { game = starfield }
//            fxmlLoader.setController(controller)
//
//            dialog.dialogPane = DialogPane()
//            dialog.dialogPane.content = fxmlLoader.load()
//
//            val result = dialog.showAndWait()
//            if (result.get().success) {
//
//            val mod = Mod(starfield, selectedFolder.toPath(), selectedFolder.name, "1.0.0")
//            val profileMod = ProfileMod(starfield, profile, mod, tableMods.items.size)
//            profileMod.install()
//            tableMods.items.add(profileMod)
//        }
    }

    @FXML
    fun onApplyLoadOrderChanges() {
        profile.plugins = tableLoadOrder.items.map { item -> Plugin(item.name, item.enabled) }
        profile.writePlugins()
    }

    @FXML
    fun onApplySettingsChanges() {
    }

    @FXML
    fun onApplyGameChanges() {
        game.saveSettings()
    }
}
