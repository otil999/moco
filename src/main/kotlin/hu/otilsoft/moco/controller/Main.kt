package hu.otilsoft.moco.controller

import hu.otilsoft.moco.Plugin
import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.json
import hu.otilsoft.moco.model.*
import hu.otilsoft.moco.view.ConflictDialog
import hu.otilsoft.moco.view.ExceptionDialog
import hu.otilsoft.moco.view.GameSettingsDialog
import hu.otilsoft.moco.view.InstallMod
import javafx.beans.binding.Bindings
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleIntegerProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty
import javafx.beans.value.ObservableValue
import javafx.collections.FXCollections
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.Initializable
import javafx.geometry.Pos
import javafx.scene.control.*
import javafx.scene.control.cell.CheckBoxTableCell
import javafx.scene.image.Image
import javafx.scene.input.ClipboardContent
import javafx.scene.input.DragEvent
import javafx.scene.input.MouseEvent
import javafx.scene.input.TransferMode
import javafx.scene.layout.HBox
import javafx.stage.DirectoryChooser
import javafx.stage.FileChooser
import javafx.stage.Stage
import javafx.util.Callback
import javafx.util.StringConverter
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.net.URL
import java.nio.file.Path
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.*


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

private fun <T> createRowDragDroppedEventHandler(row: TableRow<T>) = EventHandler<DragEvent> { rowDragged(it, row) }

private fun <T> rowDragged(event: DragEvent, row: TableRow<T>) {
    val incomingIndex = event.dragboard.string.toInt()
    val tableView = row.tableView
    val tableItems = tableView.items
    val incomingRow = tableItems[incomingIndex] as T
    tableItems.remove(incomingRow)
    tableItems.add(row.index, incomingRow)
    tableView.selectionModel.select(incomingRow)
    event.isDropCompleted = true
}

private fun createModRowDragDroppedEventHandler(row: TableRow<FXMod>, profile: Profile): EventHandler<DragEvent> =
    EventHandler {
        rowDragged(it, row)
        profile.reorderMods(row.tableView.items.map { it.mod })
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

class LocalDateTimeCell : TableCell<FXMod, LocalDateTime>() {
    override fun updateItem(item: LocalDateTime?, empty: Boolean) {
        if (empty) {
            text = null
        } else {
            item?.let { text = if (it == LocalDateTime.MIN) "" else DateTimeFormatter.ofPattern("yyyy-MM-dd hh:mm:ss").format(it) }
        }
    }
}

class ConflictTableCell(private val resources: ResourceBundle): TableCell<FXMod, Pair<Boolean, Boolean>>() {
    private val hbox = HBox()

    init {
        hbox.alignment = Pos.CENTER
        graphic = hbox
    }

    override fun updateItem(item: Pair<Boolean, Boolean>?, empty: Boolean) {
        super.updateItem(item, empty)
        hbox.children.clear()
        if (!empty && item != null) {
            val label1 = Label()
            if (!item.first && !item.second) {
                label1.graphic = imageView(resources, "TABLE_ROW.MOD.CONFLICT_NONE.ICON")
                hbox.children.add(label1)
            } else {
                if (item.first) {
                    label1.graphic = imageView(resources, "TABLE_ROW.MOD.CONFLICT_WIN.ICON")
                    hbox.children.add(label1)
                }
                if (item.second) {
                    val label2 = Label()
                    label2.graphic = imageView(resources, "TABLE_ROW.MOD.CONFLICT_LOSE.ICON")
                    hbox.children.add(label2)
                }
            }
        }
    }
}

class PathConverter : StringConverter<Path>() {
    override fun toString(path: Path?): String = path?.toString() ?: ""
    override fun fromString(string: String?): Path = Path.of(string ?: "")
}

class MainController(private val stage: Stage) : Initializable {
    private val applicationSettingsFile = Path.of(System.getenv("APPDATA"), "moco.json").toFile()
    private lateinit var applicationSettings: ApplicationSettings
    private lateinit var resources: ResourceBundle
    private val fileChooser = FileChooser()
    private val directoryChooser = DirectoryChooser()

    private fun initChoiceBoxGames(games: List<FXGame>) {
        choiceBoxGame.converter = object : StringConverter<FXGame>() {
            override fun toString(fxGame: FXGame?): String = fxGame?.game?.name?: ""
            override fun fromString(string: String): FXGame {
                TODO("Not yet implemented")
            }
        }
        choiceBoxGame.onAction = EventHandler {
            initSettingsBindings()
            val selectedFxGame = choiceBoxGame.selectionModel.selectedItem
            try {
                selectedFxGame.initialize()

                // TODO: load all profiles of the game
                initChoiceBoxProfile(listOf(FXProfile(Profile(selectedFxGame.game))))
            } catch (ex: Exception) {
                ExceptionDialog().showAndWait(stage, ex)
            }
        }
        choiceBoxGame.items.addAll(games)
    }

    private fun initChoiceBoxProfile(profiles: List<FXProfile>) {
        choiceBoxProfile.converter = object : StringConverter<FXProfile>() {
            override fun toString(fxProfile: FXProfile?): String = fxProfile?.profile?.name?: ""
            override fun fromString(string: String): FXProfile {
                TODO("Not yet implemented")
            }
        }
        choiceBoxProfile.onAction = EventHandler {
            tableMods.items.addAll(FXCollections.observableArrayList())
            val selectedFxProfile = choiceBoxProfile.selectionModel.selectedItem
            selectedFxProfile.initialize()
            tableMods.items.addAll(selectedFxProfile.fxMods)
            tableLoadOrder.items.addAll(FXCollections.observableArrayList(selectedFxProfile.profile.plugins))
        }
        choiceBoxProfile.items.addAll(profiles)
        choiceBoxProfile.selectionModel.select(0)
    }

    private fun initSettingsBindings() {
        val fxGame = choiceBoxGame.selectionModel.selectedItem
        textFieldMocoDataDir.textProperty().bindBidirectional(fxGame.mocoDataDirProperty)
        textFieldGameDir.textProperty().bindBidirectional(fxGame.gameDirProperty)
        textFieldGamePluginsDir.textProperty().bindBidirectional(fxGame.gameModDirProperty)
        checkBoxUseHardLinks.selectedProperty().bindBidirectional(fxGame.useHardLinksProperty)
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun initialize(fxmlUrl: URL, resources: ResourceBundle) {
        this.resources = resources

        try {
            applicationSettings = json.decodeFromStream(FileInputStream(applicationSettingsFile))
        } catch (ex: FileNotFoundException) {
            applicationSettings = ApplicationSettings()
            json.encodeToStream(applicationSettings, FileOutputStream(applicationSettingsFile))
        }
        initChoiceBoxGames(applicationSettings.games.map { FXGame(Game(it)) })

        checkBoxStartWithLast.selectedProperty().bindBidirectional(applicationSettings.autoStartWithLastGameProfileProperty)

        if (applicationSettings.autoStartWithLastGameProfileProperty.value) {
            choiceBoxGame.selectionModel.select(0)
            // TODO: setting last profile
            choiceBoxProfile.selectionModel.select(0)
        }

        stage.icons.add(Image(resources.getString("WINDOW.MAIN.ICON")))
        stage.title = resources.getString("WINDOW.MAIN.TITLE")
        stage.width = 1024.0
        stage.height = 768.0

        buttonGameAdd.graphic = imageView(resources, "BUTTON.GAME_ADD.ICON")
        buttonGameSettings.graphic = imageView(resources, "BUTTON.GAME_SETTINGS.ICON")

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

        val modIndexTableColumn = tableMods.columns[0] as TableColumn<FXMod, Int>
        modIndexTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<FXMod, Int>, ObservableValue<Int>> {
            data -> SimpleIntegerProperty(choiceBoxProfile.selectionModel.selectedItem.getModIndex(data.value)) as ObservableValue<Int>
        }
        val modDeployedTableColumn = tableMods.columns[1] as TableColumn<FXMod, Boolean>
        val modDeployedCellFactory: Callback<TableColumn<FXMod, Boolean>, TableCell<FXMod, Boolean>> = Callback { CheckBoxTableCell() }
        modDeployedTableColumn.cellFactory = modDeployedCellFactory
        modDeployedTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<FXMod, Boolean>, ObservableValue<Boolean>> { it.value.deployedProperty }
        val modConflictTableColumn = tableMods.columns[2] as TableColumn<FXMod, Pair<Boolean, Boolean>>
        val modConflictCellFactory: Callback<TableColumn<FXMod, Pair<Boolean, Boolean>>, TableCell<FXMod, Pair<Boolean, Boolean>>> = Callback { ConflictTableCell(resources) }
        modConflictTableColumn.cellFactory = modConflictCellFactory
        modConflictTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<FXMod, Pair<Boolean, Boolean>>, ObservableValue<Pair<Boolean, Boolean>>> {
                data -> run {
                    val modConflicts = choiceBoxProfile.selectionModel.selectedItem.profile.conflicts[data.value.mod]!!
                    SimpleObjectProperty(modConflicts.winners.isNotEmpty() to modConflicts.losers.isNotEmpty())
                }
        }
        val modNameTableColumn = tableMods.columns[3] as TableColumn<FXMod, String>
        modNameTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<FXMod, String>, ObservableValue<String>> {
                data -> SimpleStringProperty(data.value.mod.settings.name)
        }
        val modVersionTableColumn = tableMods.columns[4] as TableColumn<FXMod, String>
        modVersionTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<FXMod, String>, ObservableValue<String>> {
                data -> SimpleStringProperty(data.value.mod.settings.version)
        }

        val modRegisteredTimeTableColumn = tableMods.columns[5] as TableColumn<FXMod, LocalDateTime>
        modRegisteredTimeTableColumn.cellFactory = Callback { LocalDateTimeCell() }
        modRegisteredTimeTableColumn.cellValueFactory = Callback { SimpleObjectProperty(LocalDateTime.parse(it.value.mod.settings.registrationTime)) }

        val modDeployTimeTableColumn = tableMods.columns[6] as TableColumn<FXMod, LocalDateTime>
        modDeployTimeTableColumn.cellFactory = Callback { LocalDateTimeCell() }
        modDeployTimeTableColumn.cellValueFactory = Callback { it.value.deployTimeProperty }

        tableLoadOrder.rowFactory = Callback<TableView<Plugin>, TableRow<Plugin>> {
            TableRow<Plugin>().apply {
                onDragDetected = createRowDragDetectedEventHandler(this)
                onDragOver = createRowDragOverEventHandler(this)
                onDragDropped = createRowDragDroppedEventHandler(this)
            }
        }

        tableLoadOrder.isEditable = true

        tableMods.rowFactory = Callback<TableView<FXMod>, TableRow<FXMod>> {
            TableRow<FXMod>().also {
                createTableRowContextMenu(it, resources)
            }.apply {
                onDragDetected = createRowDragDetectedEventHandler(this)
                onDragOver = createRowDragOverEventHandler(this)
                onDragDropped = createModRowDragDroppedEventHandler(this, choiceBoxProfile.selectionModel.selectedItem.profile)
            }
        }
        tableMods.isEditable = false

        fileChooser.title = resources.getString("WINDOW.MOD_FILE_CHOOSER.TITLE")
        buttonAddPackedMod.graphic = imageView(resources,"BUTTON.ADD_PACKED_MOD.ICON")
        buttonAddUnpackedMod.graphic = imageView(resources,"BUTTON.ADD_UNPACKED_MOD.ICON")
        buttonApplyLoadOrderChanges.graphic = imageView(resources,"BUTTON.APPLY_LOAD_ORDER_CHANGES.ICON")
        buttonDeployAllMods.graphic = imageView(resources,"BUTTON.DEPLOY_ALL.ICON")
        buttonUndeployAllMods.graphic = imageView(resources,"BUTTON.UNDEPLOY_ALL.ICON")

        directoryChooser.title = resources.getString("WINDOW.MOD_DIRECTORY_CHOOSER.TITLE")

        buttonApplyGameChanges.graphic = imageView(resources,"BUTTON.APPLY_GAME_CHANGES.ICON")
    }

    private fun createTableRowContextMenu(tableRow: TableRow<FXMod>, resources: ResourceBundle) {
        val contextMenu = ContextMenu().apply {
            items.addAll(
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.DEPLOY")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item
                        mod.deploy()

                        val modPlugins = mod.mod.settings.masters.map { Plugin(it) }
                        tableLoadOrder.items.addAll(modPlugins)
                        tableLoadOrder.refresh()

                        choiceBoxProfile.selectionModel.selectedItem.profile.loadOrderManager.writePluginsFile(tableLoadOrder.items)
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.UNDEPLOY")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item
                        mod.undeploy()

                        val modPlugins = mod.mod.settings.masters.map { Plugin(it) }
                        tableLoadOrder.items.removeAll(modPlugins)
                        tableLoadOrder.refresh()

                        choiceBoxProfile.selectionModel.selectedItem.profile.loadOrderManager.writePluginsFile(tableLoadOrder.items)
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.SHOW_CONFLICTS")).apply {
                    onAction = EventHandler { _ -> run {
                        val modConflicts = choiceBoxProfile.selectionModel.selectedItem.profile.conflicts[tableRow.item.mod]!!
                        ConflictDialog().showAndWait(stage, modConflicts)
                    } }
                    graphic = imageView(resources, "TABLE_ROW.MOD.CONTEXT_MENU.SHOW_CONFLICTS.ICON")
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.UNINSTALL")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item
                        mod.mod.delete()

                        tableRow.tableView.items.remove(mod)
                        tableRow.tableView.refresh()

                        val modPlugins = mod.mod.settings.masters.map { Plugin(it) }
                        tableLoadOrder.items.removeAll(modPlugins)
                        tableLoadOrder.refresh()

                        val fxGame = choiceBoxGame.selectionModel.selectedItem
                        fxGame.game.mods.remove(mod.mod)
                        choiceBoxProfile.selectionModel.selectedItem.profile.reorderMods(tableMods.items.map { it.mod })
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

    @FXML lateinit var tableMods: TableView<FXMod>
    @FXML lateinit var choiceBoxProfile: ChoiceBox<FXProfile>
    @FXML lateinit var checkBoxUseHardLinks: CheckBox

    @FXML
    lateinit var textFieldMocoDataDir: TextField

    @FXML
    lateinit var textFieldGameDir: TextField

    @FXML
    lateinit var textFieldGamePluginsDir: TextField

    @FXML
    lateinit var checkBoxStartWithLast: CheckBox

    @FXML
    lateinit var buttonApplyGameChanges: Button

    @FXML lateinit var choiceBoxGame: ChoiceBox<FXGame>

    @FXML
    lateinit var buttonDeployAllMods: Button

    @FXML
    lateinit var buttonUndeployAllMods: Button

    @FXML lateinit var buttonGameAdd: Button
    @FXML lateinit var buttonGameSettings: Button

    @FXML
    fun onAddPackedModButtonPressed() {
        val selectedFile = FileChooser().showOpenDialog(stage)
        if (selectedFile != null) {
            val game = choiceBoxGame.selectionModel.selectedItem.game
            val fxMod = InstallMod().showAndWait(stage, selectedFile.toPath(), game)
            if (fxMod != null) {
                game.mods.add(fxMod.mod)
                choiceBoxProfile.selectionModel.selectedItem.addMod(fxMod)
                tableMods.items.add(fxMod)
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
        val selectedProfile = choiceBoxProfile.selectionModel.selectedItem.profile
        selectedProfile.plugins.clear()
        selectedProfile.plugins.addAll(tableLoadOrder.items)
        selectedProfile.writePlugins()
    }

    @OptIn(ExperimentalSerializationApi::class)
    @FXML
    fun onApplySettingsChanges() {
        json.encodeToStream(applicationSettings, FileOutputStream(applicationSettingsFile))
    }

    @FXML
    fun onApplyGameChanges() {
        choiceBoxGame.selectionModel.selectedItem.save()
    }

    @FXML
    fun onMocoDataDirChoose() {
        val game = choiceBoxGame.selectionModel.selectedItem
        chooseDirectory(game.mocoDataDirProperty)
    }

    @FXML
    fun onGameDirChoose() {
        val game = choiceBoxGame.selectionModel.selectedItem
        chooseDirectory(game.gameDirProperty)
    }

    @FXML
    fun onGamePluginsDirChoose() {
        val game = choiceBoxGame.selectionModel.selectedItem
        chooseDirectory(game.gameModDirProperty)
    }

    private fun chooseDirectory(property: SimpleStringProperty) {
        directoryChooser.initialDirectory = Path.of(System.getenv("USERPROFILE")).toFile()
        directoryChooser.title = resources.getString("WINDOW.DIRECTORY_CHOOSER.TITLE")
        directoryChooser.showDialog(stage.owner)?.let { property.value = it.toString() }
    }

    @FXML
    fun onButtonDeployAllModsPressed() {
        val profile = choiceBoxProfile.selectionModel.selectedItem
        profile.fxMods.forEach {
            it.deploy()
            val modPlugins = it.mod.settings.masters.map { master -> Plugin(master) }
            tableLoadOrder.items.addAll(modPlugins)

        }
        tableLoadOrder.refresh()
        choiceBoxProfile.selectionModel.selectedItem.profile.loadOrderManager.writePluginsFile(tableLoadOrder.items)
    }

    @FXML
    fun onButtonUndeployAllModsPressed() {
        val profile = choiceBoxProfile.selectionModel.selectedItem
        profile.fxMods.forEach {
            it.undeploy()

            val modPlugins = it.mod.settings.masters.map { master -> Plugin(master) }
            tableLoadOrder.items.removeAll(modPlugins)
            tableLoadOrder.refresh()

            choiceBoxProfile.selectionModel.selectedItem.profile.loadOrderManager.writePluginsFile(tableLoadOrder.items)
        }
    }

    @FXML
    fun onButtonGameSettingsPressed() {
        GameSettingsDialog().showAndWait(stage, choiceBoxGame.selectionModel.selectedItem)
    }
}
