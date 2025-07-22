package hu.otilsoft.moco.view

import hu.otilsoft.moco.*
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.SerDeser.Companion.serDeser
import hu.otilsoft.moco.model.*
import javafx.application.Platform
import javafx.beans.binding.Bindings
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty
import javafx.beans.value.ObservableValue
import javafx.event.Event
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.geometry.Pos
import javafx.scene.Scene
import javafx.scene.control.*
import javafx.scene.control.Alert.AlertType
import javafx.scene.control.cell.CheckBoxTableCell
import javafx.scene.control.skin.TableViewSkin
import javafx.scene.image.Image
import javafx.scene.input.ClipboardContent
import javafx.scene.input.ContextMenuEvent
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
import kotlinx.serialization.json.encodeToStream
import java.awt.Desktop
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.net.URI
import java.net.URL
import java.nio.file.FileSystemException
import java.nio.file.Path
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.*
import kotlin.io.path.createDirectories


class MainWindow(stage: Stage) {
    private val windowName = "main"

    init {
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/${windowName}.fxml"), ResourceBundle.getBundle(windowName))
        fxmlLoader.setController(MainController(stage))

        stage.scene = Scene(fxmlLoader.load())
        stage.show()
    }
}


class MainController(private val stage: Stage) : Initializable {
    private val applicationSettingsFile = Path.of(System.getenv("APPDATA"), "moco", "settings.moco").toFile()
    private val fileChooser = FileChooser()
    private val directoryChooser = DirectoryChooser()

    private lateinit var applicationSettings: ApplicationSettings
    private lateinit var resources: ResourceBundle
    private lateinit var game: Game
    private lateinit var saveGameManager: SaveGameManager

    @FXML private lateinit var buttonAddPackedMod: Button
    @FXML private lateinit var buttonAddUnpackedMod: Button
    @FXML private lateinit var buttonApplyLoadOrderChanges: Button
    @FXML private lateinit var tablePlugin: TableView<Plugin>
    @FXML private lateinit var tableMods: TableView<Mod>
    @FXML private lateinit var choiceBoxGame: ChoiceBox<SupportedGame>
    @FXML private lateinit var buttonDeployAllMods: Button
    @FXML private lateinit var buttonUndeployAllMods: Button
    @FXML private lateinit var buttonGameStart: Button
    @FXML private lateinit var buttonGameAdd: Button
    @FXML private lateinit var buttonGameDelete: Button
    @FXML private lateinit var buttonGameSettings: Button
    @FXML private lateinit var buttonMocoSettings: Button
    @FXML private lateinit var tabPane: TabPane
    @FXML private lateinit var buttonReloadSaves: Button
    @FXML private lateinit var buttonDeployProfileSaves: Button
    @FXML private lateinit var buttonSaveProfileSaves: Button
    @FXML private lateinit var tableCurrentSaves: TableView<Pair<LocalDateTime, String>>
    @FXML private lateinit var tableBackupSaves: TableView<Pair<LocalDateTime, String>>
    @FXML private lateinit var choiceBoxSaveProfile: ChoiceBox<String>
    @FXML private lateinit var buttonSaveProfileAdd: Button
    @FXML private lateinit var buttonSaveProfileDelete: Button
    @FXML private lateinit var buttonSaveProfileSettings: Button

    private fun createRowDragDetectedEventHandler(row: TableRow<*>): EventHandler<MouseEvent> =
        EventHandler {
            val dragBoard = row.startDragAndDrop(TransferMode.MOVE)
            val content = ClipboardContent()
            content.putString(row.index.toString())
            dragBoard.setContent(content)
        }

    private fun <T> getVisibleRowCount(table: TableView<T>): Int {
        // Only works if the table is displayed and has been laid out
        return table
            .lookupAll(".table-row-cell")
            .filterIsInstance<TableRow<Mod>>()
            .count { !it.isEmpty && it.isVisible }
    }

    private fun createRowDragOverEventHandler(row: TableRow<*>): EventHandler<DragEvent> =
        EventHandler { event ->
            val dragBoard = event.dragboard
            if (dragBoard.hasString()) {
                val eventY = event.sceneY
                val sceneY = tableMods.localToScene(0.0, 0.0).y
                if (eventY - sceneY < 45.0) {
                    tableMods.scrollTo(row.index - 1)
                } else if (sceneY + tableMods.height - 45.0 < eventY) {
                    val visibleRowCount = getVisibleRowCount(row.tableView)
                    val scrollToValue = row.index - visibleRowCount + 3
                    if (scrollToValue <= row.tableView.items.size - visibleRowCount) {
                        tableMods.scrollTo(scrollToValue)
                    }
                }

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
        val incomingRow = tableItems[incomingIndex]
        tableItems.remove(incomingRow)
        tableItems.add(row.index, incomingRow)
        tableView.selectionModel.select(incomingRow)

        event.isDropCompleted = true
    }

    private fun createModRowDragDroppedEventHandler(row: TableRow<Mod>) = EventHandler<DragEvent> {
        rowDragged(it, row)

        val incomingIndex = it.dragboard.string.toInt()
        val modName = game.modNames[incomingIndex]
        game.modNames -= modName
        game.modNames.add(row.index, modName)
        saveGameMetadata(game)

        val mod = row.item
        if (mod.hasConflicts()) {
            updateAllConflicts()
            if (mod.isDeployed()) {
                deployMod(mod)
            }
        }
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

    class ModIndexTableCell : TableCell<Mod, Int>() {
        override fun updateItem(item: Int?, empty: Boolean) {
            text = if (empty) null else (index + 1).toString()
        }
    }

    class LocalDateTimeCell : TableCell<Any, LocalDateTime>() {
        override fun updateItem(item: LocalDateTime?, empty: Boolean) {
            if (empty) {
                text = null
            } else {
                item?.let { text = if (it == LocalDateTime.MIN) "" else DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").format(it) }
            }
        }
    }

    class ConflictTableCell(private val resources: ResourceBundle): TableCell<Mod, Pair<Boolean, Boolean>>() {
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

    private fun initializeMocoSettings() {
        if (applicationSettingsFile.isFile) {
            applicationSettings = serDeser.load<ApplicationSettings>(applicationSettingsFile)
        } else {
            applicationSettingsFile.toPath().parent.createDirectories()
            applicationSettings = ApplicationSettings()
            serDeser.save(applicationSettingsFile, applicationSettings)
        }
    }

    override fun initialize(fxmlUrl: URL, resources: ResourceBundle) {
        this.resources = resources
        initializeMocoSettings()

//        checkBoxStartWithLast.selectedProperty().bindBidirectional(applicationSettings.autoStartWithLastGameProfileProperty)

//        if (applicationSettings.autoStartWithLastGameProfileProperty.value) {
//            choiceBoxGame.selectionModel.select(0)
//            // TODO: setting last profile
//            choiceBoxProfile.selectionModel.select(0)
//        }

        stage.icons.add(Image(resources.getString("WINDOW.MAIN.ICON")))
        stage.title = resources.getString("WINDOW.MAIN.TITLE")
        stage.width = 1024.0
        stage.height = 768.0

        choiceBoxGame.converter = object : StringConverter<SupportedGame>() {
            override fun toString(supportedGame: SupportedGame?): String = supportedGame?.displayName?: ""
            override fun fromString(string: String): SupportedGame {
                TODO("Not yet implemented")
            }
        }
        choiceBoxGame.onAction = EventHandler {
            val selectedGame = choiceBoxGame.value
            selectedGame?.let { onGameSelected(selectedGame) }
        }
        choiceBoxGame.disableProperty().bind(Bindings.isEmpty(choiceBoxGame.itemsProperty().value))
        choiceBoxGame.items.addAll(applicationSettings.games.map { SupportedGame.of(it) })

        buttonMocoSettings.graphic = imageView(resources, "BUTTON.MOCO_SETTINGS.ICON")
        buttonGameAdd.graphic = imageView(resources, "BUTTON.GAME_ADD.ICON")

        buttonGameStart.graphic = imageView(resources, "BUTTON.GAME_START.ICON")
        buttonGameStart.disableProperty().bind(choiceBoxGame.valueProperty().isNull)

        buttonGameDelete.graphic = imageView(resources, "BUTTON.GAME_DELETE.ICON")
        buttonGameDelete.disableProperty().bind(choiceBoxGame.valueProperty().isNull)

        buttonGameSettings.graphic = imageView(resources, "BUTTON.GAME_SETTINGS.ICON")
        buttonGameSettings.disableProperty().bind(choiceBoxGame.valueProperty().isNull)

        buttonReloadSaves.graphic = imageView(resources, "BUTTON.RELOAD_SAVES.ICON")
        buttonDeployProfileSaves.graphic = imageView(resources, "BUTTON.RESTORE_SAVES.ICON")
        buttonSaveProfileSaves.graphic = imageView(resources, "BUTTON.BACKUP_SAVES.ICON")

        val indexTableColumn = tablePlugin.columns[0] as TableColumn<Plugin, Int>
        indexTableColumn.cellFactory = Callback { IndexTableCell() as TableCell<Plugin, Int> }

        val enabledTableColumn = tablePlugin.columns[1] as TableColumn<Plugin, Boolean>
        enabledTableColumn.cellFactory = Callback { CheckBoxTableCell() }
        enabledTableColumn.cellValueFactory = Callback { data ->
            SimpleBooleanProperty(data.value.enabled).apply {
                addListener { _, _, newValue -> data.value.enabled = newValue }
            }
        }

        val pluginTableColumn = tablePlugin.columns[2] as TableColumn<Plugin, String>
        pluginTableColumn.cellFactory = Callback { SimpleTableCell() as TableCell<Plugin, String> }
        pluginTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<Plugin, String>, ObservableValue<String>> {
                data -> SimpleStringProperty(data.value.name)
        }

        val modTableColumn = tablePlugin.columns[3] as TableColumn<Plugin, String>
        modTableColumn.cellFactory = Callback { SimpleTableCell() as TableCell<Plugin, String> }
        modTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<Plugin, String>, ObservableValue<String>> {
                data -> SimpleStringProperty(data.value.mod?.name ?: resources.getString("UNMANAGED_PLUGIN"))
        }

        val modIndexTableColumn = tableMods.columns[0] as TableColumn<Mod, Int>
        modIndexTableColumn.cellFactory = Callback { ModIndexTableCell() }

        val modDeployedTableColumn = tableMods.columns[1] as TableColumn<Mod, Boolean>
        modDeployedTableColumn.cellFactory = Callback { CheckBoxTableCell() }
        modDeployedTableColumn.cellValueFactory = Callback { it.value.deployedProperty }

        val modConflictTableColumn = tableMods.columns[2] as TableColumn<Mod, Pair<Boolean, Boolean>>
        modConflictTableColumn.cellFactory = Callback { ConflictTableCell(resources) }
        modConflictTableColumn.cellValueFactory = Callback { it.value.conflictsProperty }

        val modNameTableColumn = tableMods.columns[3] as TableColumn<Mod, String>
        modNameTableColumn.cellValueFactory = Callback { it.value.nameProperty }

        val modVersionTableColumn = tableMods.columns[4] as TableColumn<Mod, String>
        modVersionTableColumn.cellValueFactory = Callback { it.value.versionProperty }

        val modRegisteredTimeTableColumn = tableMods.columns[5] as TableColumn<Any, LocalDateTime>
        modRegisteredTimeTableColumn.cellFactory = Callback { LocalDateTimeCell() }
        modRegisteredTimeTableColumn.cellValueFactory = Callback { (it.value as Mod).registrationTimeProperty }

        val modDeployTimeTableColumn = tableMods.columns[6] as TableColumn<Any, LocalDateTime>
        modDeployTimeTableColumn.cellFactory = Callback { LocalDateTimeCell() }
        modDeployTimeTableColumn.cellValueFactory = Callback { (it.value as Mod).deployTimeProperty }

        tablePlugin.rowFactory = Callback {
            TableRow<Plugin>().apply {
                onDragDetected = createRowDragDetectedEventHandler(this)
                onDragOver = createRowDragOverEventHandler(this)
                onDragDropped = createRowDragDroppedEventHandler(this)
            }
        }

        tablePlugin.isEditable = true

        tableMods.rowFactory = Callback {
            TableRow<Mod>().also {
                createTableRowContextMenu(it, resources)
            }.apply {
                onContextMenuRequested = createTableRowContextMenuRequestedEventHandler()
                onDragDetected = createRowDragDetectedEventHandler(this)
                onDragOver = createRowDragOverEventHandler(this)
                onDragDropped = createModRowDragDroppedEventHandler(this)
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
        tabPane.disableProperty().bind(choiceBoxGame.valueProperty().isNull)

        val currentSavesTimeColumn = tableCurrentSaves.columns[0] as TableColumn<Any, LocalDateTime>
        currentSavesTimeColumn.cellFactory = Callback { LocalDateTimeCell() }
        currentSavesTimeColumn.cellValueFactory = Callback { SimpleObjectProperty((it.value as Pair<LocalDateTime, String>).first) }

        val currentSavesNameColumn = tableCurrentSaves.columns[1] as TableColumn<Any, String>
        currentSavesNameColumn.cellValueFactory = Callback { SimpleStringProperty((it.value as Pair<LocalDateTime, String>).second) }

        val backupSavesTimeColumn = tableBackupSaves.columns[0] as TableColumn<Any, LocalDateTime>
        backupSavesTimeColumn.cellFactory = Callback { LocalDateTimeCell() }
        backupSavesTimeColumn.cellValueFactory = Callback { SimpleObjectProperty((it.value as Pair<LocalDateTime, String>).first) }

        val backupSavesNameColumn = tableBackupSaves.columns[1] as TableColumn<Any, String>
        backupSavesNameColumn.cellValueFactory = Callback { SimpleStringProperty((it.value as Pair<LocalDateTime, String>).second) }

        tableBackupSaves.rowFactory = Callback {
            TableRow<Pair<LocalDateTime, String>>().also { createProfileSaveGamesTableRowContextMenu(it, resources) }
        }
        tableCurrentSaves.rowFactory = Callback {
            TableRow<Pair<LocalDateTime, String>>().also { createCurrentSaveGamesTableRowContextMenu(it, resources) }
        }

        buttonSaveProfileAdd.graphic = imageView(resources,"BUTTON.GAME_ADD.ICON")
        buttonSaveProfileDelete.graphic = imageView(resources,"BUTTON.GAME_DELETE.ICON")
        buttonSaveProfileSettings.graphic = imageView(resources,"BUTTON.GAME_SETTINGS.ICON")

        Platform.runLater { choiceBoxGame.requestFocus() }
    }

    private fun createTableRowContextMenu(tableRow: TableRow<Mod>, resources: ResourceBundle) {
        val contextMenu = ContextMenu().apply {
            items.addAll(
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.VISIT_NEXUS")).apply {
                    id = "CtxMenuItemVisit"
                    graphic = imageView(resources, "TABLE_ROW.MOD.CONTEXT_MENU.VISIT_NEXUS.ICON")
                    onAction = EventHandler { _ ->
                        Desktop.getDesktop().browse(URI(externalLink(game, tableRow.item)))
                    }
                },
                SeparatorMenuItem(),
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.EDIT_PROPERTIES")).apply {
                    graphic = imageView(resources, "BUTTON.MOCO_SETTINGS.ICON")
                    onAction = EventHandler { _ -> editModProperties(tableRow.item) }
                },
                SeparatorMenuItem(),
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.VIEW_CONTENT")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item
                        val location = getModLocation(game, mod)
                        ProcessBuilder().command(*arrayOf("explorer.exe", location.toString())).start()
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.REBUILD_CONTENT")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item
                        buildModContent(game, mod)
                        updateAllConflicts()
                    } }
                },
                SeparatorMenuItem(),
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.DEPLOY")).apply {
                    onAction = EventHandler { _ -> deployMod(tableRow.item) }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.UNDEPLOY")).apply {
                    onAction = EventHandler { _ -> undeployMod(tableRow.item) }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.UNINSTALL")).apply {
                    onAction = EventHandler { _ -> uninstallMod(tableRow.item) }
                },
                SeparatorMenuItem(),
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.SHOW_CONFLICTS")).apply {
                    onAction = EventHandler { _ -> run {
                        val conflict = createDetailedConflicts(tableRow.item, tableMods.items)
                        ConflictDialog().showAndWait(stage, conflict)
                    } }
                    graphic = imageView(resources, "TABLE_ROW.MOD.CONTEXT_MENU.SHOW_CONFLICTS.ICON")
                }
            )
        }
        tableRow.contextMenuProperty().bind(
            Bindings.`when`(tableRow.emptyProperty()).then(null as ContextMenu?).otherwise(contextMenu)
        )
    }

    private fun createTableRowContextMenuRequestedEventHandler() = EventHandler<ContextMenuEvent> {
        val tableRow = it.source as TableRow<Mod>

        tableRow
            .contextMenu
            .items
            .first { menuItem -> menuItem.id == "CtxMenuItemVisit" }
            .disableProperty().bind(tableRow.item.externalIdProperty.isEmpty)
    }

    private fun createProfileSaveGamesTableRowContextMenu(tableRow: TableRow<Pair<LocalDateTime, String>>, resources: ResourceBundle) {
        val contextMenu = ContextMenu().apply {
            items.addAll(
                MenuItem(resources.getString("TABLE_ROW.BACKUP_SAVE.CONTEXT_MENU.DELETE")).apply {
                    onAction = EventHandler { _ ->
                        val profile = choiceBoxSaveProfile.selectionModel.selectedItem
                        saveGameManager.deleteProfileSave(profile, tableRow.item.second)
                        tableBackupSaves.items.clear()
                        tableBackupSaves.items.addAll(saveGameManager.listProfileSaves(profile))
                    }
                }
            )
        }
        tableRow.contextMenuProperty().bind(
            Bindings.`when`(tableRow.emptyProperty()).then(null as ContextMenu?).otherwise(contextMenu)
        )
    }

    private fun createCurrentSaveGamesTableRowContextMenu(tableRow: TableRow<Pair<LocalDateTime, String>>, resources: ResourceBundle) {
        val contextMenu = ContextMenu().apply {
            items.addAll(
                MenuItem(resources.getString("TABLE_ROW.BACKUP_SAVE.CONTEXT_MENU.DELETE")).apply {
                    onAction = EventHandler { _ ->
                        saveGameManager.deleteCurrentSave(tableRow.item.second)
                        tableCurrentSaves.items.clear()
                        tableCurrentSaves.items.addAll(saveGameManager.listCurrentSaves())
                    }
                }
            )
        }
        tableRow.contextMenuProperty().bind(
            Bindings.`when`(tableRow.emptyProperty()).then(null as ContextMenu?).otherwise(contextMenu)
        )
    }

    // -- GAME MANAGEMENT

    private fun onGameSelected(supportedGame: SupportedGame) {
        try {
            game = loadGameFromMetadata(supportedGame.internalName).apply { initialize() }
            val mods = loadAllGameMods(game)
            val conflicts = OperationWindow().showAndWait(
                stage,
                ResourceBundle.getBundle("detect_conflicts"),
                ConflictDetectorTask(mods)
            )
            mods.forEach { it.updateConflict(conflicts[it] ?: BriefConflict(it)) }

            tableMods.items.clear()
            tableMods.items.addAll(mods)
            tableMods.scrollTo(0)

            tablePlugin.items.clear()
            tablePlugin.items.addAll(game.pluginManager.read(mods))
            tablePlugin.scrollTo(0)

            saveGameManager = SaveGameManager(game)
            saveGameManager.createProfile("default")

            choiceBoxSaveProfile.items.clear()
            saveGameManager.availableProfiles()?.let {
                choiceBoxSaveProfile.items.addAll(it)
                choiceBoxSaveProfile.selectionModel.select(0)
                onReloadSaves()
            }
        } catch (fse: FileSystemException) {
            ExceptionDialog().showAndWait(stage, "Unable to initialize game.", fse)
            choiceBoxGame.selectionModel.clearSelection()
        } catch (fnfe: FileNotFoundException) {
            ExceptionDialog().showAndWait(stage, "Unable to load game configuration file.", fnfe)
            choiceBoxGame.selectionModel.clearSelection()
        }
    }

    @FXML
    fun onAddGame() {
        val result = NewGameDialog().showAndWait(stage, choiceBoxGame.items)
        if (result.action == OK) {
            val supportedGame = result.data["supportedGame"] as SupportedGame
            game = supportedGame.newInstance()
            game.initialize()

            applicationSettings.games.add(supportedGame.internalName)
            serDeser.save(applicationSettingsFile, applicationSettings)

            saveGameMetadata(game)

            choiceBoxGame.items.add(supportedGame)
            choiceBoxGame.selectionModel.select(supportedGame)
        }
    }

    @FXML
    fun onDeleteGame() {
        val alert = Alert(Alert.AlertType.CONFIRMATION, resources.getString("GAME_DELETE_CONFIRMATION.TEXT"), ButtonType.YES, ButtonType.NO)
        alert.initOwner(stage)
        alert.headerText = "Are you sure?"
        (alert.dialogPane.scene.window as Stage).icons.add(imageView(resources, "WINDOW.MAIN.ICON").image)
        (alert.dialogPane.lookupButton(ButtonType.YES) as Button).graphic = imageView(resources, "BUTTON.YES.ICON")
        (alert.dialogPane.lookupButton(ButtonType.NO) as Button).graphic = imageView(resources, "BUTTON.NO.ICON")
        if (alert.showAndWait().get() == ButtonType.YES) {
            applicationSettings.games.remove(choiceBoxGame.value.internalName)
            serDeser.save(applicationSettingsFile, applicationSettings)

            deleteGameMetadata(game)

            choiceBoxGame.items.remove(choiceBoxGame.value)
            choiceBoxGame.value = null

            game.delete()
        }
    }

    @FXML
    fun onButtonGameSettingsPressed() {
        val oldMocoDir = game.mocoDataDir
        val result = GameSettingsDialog().showAndWait(
            stage,
            mapOf(
                "mocoDataDir" to game.mocoDataDir.toString(),
                "gameDir" to game.gameDir.toString(),
                "gameModDir" to game.gameModDir.toString(),
                "gameLaunchExecutable" to game.gameLaunchExecutable.toString(),
                "gameLaunchStartDir" to game.gameLaunchStartDir.toString(),
                "gameLaunchArguments" to game.gameLaunchArguments,
                "gameSavesDir" to game.savesDir.toString(),
                "useHardLinks" to game.useHardLinks,
                "invalidateArchives" to game.invalidateArchives
            )
        )
        if (result.action == OK) {
            game.gameDir = Path.of(result.data["gameDir"] as String)
            game.gameModDir = Path.of(result.data["gameModDir"] as String)
            game.useHardLinks = result.data["useHardLinks"] as Boolean
            game.gameLaunchExecutable = Path.of(result.data["gameLaunchExecutable"] as String)
            game.gameLaunchStartDir = Path.of(result.data["gameLaunchStartDir"] as String)
            game.gameLaunchArguments = result.data["gameLaunchArguments"] as String
            game.savesDir = Path.of(result.data["gameSavesDir"] as String)
            game.invalidateArchives = result.data["invalidateArchives"] as Boolean

            if (oldMocoDir.toString() != result.data["mocoDataDir"] as String) {
                val alert = Alert(
                    AlertType.CONFIRMATION,
                    "You have changed the Mod Coordinator data directory for this game instance. Do you want to reset it with this folder content?",
                    ButtonType.YES,
                    ButtonType.NO
                ).apply {
                    initOwner(stage)
                    title = "Confirmation"
                    headerText = "Do you want to reset game instance?"
                }
                alert.showAndWait()
                if (alert.result == ButtonType.YES) {
                    game.mocoDataDir = Path.of(result.data["mocoDataDir"] as String)
                    serDeser.save(gameSettingsFile(game.name), game)
                    onGameSelected(choiceBoxGame.value)
                }
            } else {
                serDeser.save(gameSettingsFile(game.name), game)
            }
        }
    }

    @FXML
    fun onStartGame() {
        Thread(LaunchGameTask(stage.scene, game)).start()
    }

    // -- SAVE PROFILE MANAGEMENT

    @FXML
    fun onAddSaveProfile() {}

    @FXML
    fun onDeleteSaveProfile() {}

    @FXML
    fun onSaveProfileSettingsPressed() {}

    private fun onProfileSelected(profileName: String) {
//        profile = game.getProfile(profileName)
//        saveGameManager = SaveGameManager(game, profile)
//        val profileMods = game.listModsInProfile(profile)
//        val conflicts = conflictManager.createAllBriefConflicts(profileMods).toMutableMap()
//        val fxMods = profileMods.map {
//            FXMod(it, profile.getProfileModByModName(it.name)).apply { updateConflict(conflicts[it] ?: BriefConflict(it)) }
//        }
//
//        tableMods.items.clear()
//        tableMods.items.addAll(fxMods)
//
//        tableLoadOrder.items.clear()
//        tableLoadOrder.items.addAll(
//            game.pluginManager.read().map { updatePluginManagedState(it) }
//        )
    }

    @FXML
    fun onAddProfile() {
//        val profile = Profile()
//        val result = ProfileSettingsDialog().showAndWait(
//            stage,
//            mapOf(
//                "name" to profile.name,
//                "profileSaves" to profile.useProfileSaves,
//                "invalidateArchives" to profile.invalidateArchives
//            )
//        )
//        if (result.action == OK) {
//            profile.name = result.data["name"] as String
//            profile.useProfileSaves = result.data["profileSaves"] as Boolean
//            profile.invalidateArchives = result.data["invalidateArchives"] as Boolean
//            profile.plugins.addAll(game.pluginManager.defaults())

//            game.profiles.add(profile)
//            serDeser.save(gameSettingsFile(game.internalName), game)
//
//            choiceBoxProfile.items.add(profile.name)
//            choiceBoxProfile.selectionModel.select(profile.name)
//        }
    }

    @FXML
    fun onDeleteProfile() {
//        val alert = Alert(Alert.AlertType.CONFIRMATION, resources.getString("PROFILE_DELETE_CONFIRMATION.TEXT"), ButtonType.YES, ButtonType.NO)
//        alert.headerText = "Are you sure?"
//        (alert.dialogPane.scene.window as Stage).icons.add(imageView(resources, "WINDOW.MAIN.ICON").image)
//        (alert.dialogPane.lookupButton(ButtonType.YES) as Button).graphic = imageView(resources, "BUTTON.YES.ICON")
//        (alert.dialogPane.lookupButton(ButtonType.NO) as Button).graphic = imageView(resources, "BUTTON.NO.ICON")
//        if (alert.showAndWait().get() == ButtonType.YES) {
//            choiceBoxProfile.items.remove(profile.name)
//            serDeser.save(gameSettingsFile(game.internalName), game)
//            val mocoProfileSavesDir = game.mocoSavesDir().resolve(profile.name)
//            if (mocoProfileSavesDir.isDirectory()) {
//                mocoProfileSavesDir.recursiveDelete { _, _ -> }
//            }
//            if (choiceBoxProfile.items.isNotEmpty()) {
//                choiceBoxProfile.selectionModel.select(0)
//            }
//        }
    }

    @FXML
    fun onButtonProfileSettingsPressed() {
//        val result = ProfileSettingsDialog().showAndWait(
//            stage,
//            mapOf(
//                "name" to profile.name,
//                "profileSaves" to profile.useProfileSaves,
//                "invalidateArchives" to profile.invalidateArchives
//            )
//        )
//        if (result.action == OK) {
//            val selectedProfileIndex = choiceBoxProfile.selectionModel.selectedIndex
//
//            val newProfileName = result.data["name"] as String
//            profile.name = newProfileName
//            profile.useProfileSaves = result.data["profileSaves"] as Boolean
//            profile.invalidateArchives = result.data["invalidateArchives"] as Boolean
//            serDeser.save(gameSettingsFile(game.internalName), game)
//
//            choiceBoxProfile.itemsProperty().value[selectedProfileIndex] = choiceBoxProfile.value
//            choiceBoxProfile.selectionModel.select(selectedProfileIndex)
//        }
    }

    @FXML
    fun onCloneProfile() {
    }

    // -- SAVES MANAGEMENT

    @FXML
    fun onReloadSaves() {
        loadCurrentSaves()
        loadBackupSaves()
    }

    private fun loadCurrentSaves() {
        tableCurrentSaves.items.clear()
        tableCurrentSaves.items.addAll(saveGameManager.listCurrentSaves())
    }

    private fun loadBackupSaves() {
        tableBackupSaves.items.clear()
        val selectedSaveGameProfile = choiceBoxSaveProfile.selectionModel.selectedItem
        selectedSaveGameProfile?.let {
            tableBackupSaves.items.addAll(saveGameManager.listProfileSaves(it))
        }
    }

    @FXML
    fun onDeployProfileSaves() {
        val alert = Alert(AlertType.CONFIRMATION, resources.getString("OVERWRITE_SAVES_CONFIRMATION.TEXT"), ButtonType.YES, ButtonType.NO)
        alert.headerText = "Are you sure?"
        (alert.dialogPane.scene.window as Stage).icons.add(imageView(resources, "WINDOW.MAIN.ICON").image)
        (alert.dialogPane.lookupButton(ButtonType.YES) as Button).graphic = imageView(resources, "BUTTON.YES.ICON")
        (alert.dialogPane.lookupButton(ButtonType.NO) as Button).graphic = imageView(resources, "BUTTON.NO.ICON")
        if (alert.showAndWait().get() == ButtonType.YES) {
            saveGameManager.deployProfileSaves(choiceBoxSaveProfile.selectionModel.selectedItem)
            loadCurrentSaves()
        }
    }

    @FXML
    fun onSaveProfileSaves() {
        saveGameManager.takeProfileSaves(choiceBoxSaveProfile.selectionModel.selectedItem)
        loadBackupSaves()
    }

    // -- MOD MANAGEMENT

    @FXML
    fun onAddPackedModButtonPressed() {
        val selectedFile = FileChooser().showOpenDialog(stage)
        selectedFile?.let {
            val archive = selectedFile.toPath()
            val result = ArchiveContentDialog().showAndWait(stage, archive)
            if (result.action == OK) {
                val modName = result.data["name"] as String
                OperationWindow().showAndWait(
                    stage,
                    ResourceBundle.getBundle("extract_archive"),
                    UnpackTask(
                        archive,
                        game.mocoModsDir().resolve(modName),
                        result.data["includes"] as Set<Path>,
                        result.data["packageRoot"] as Path
                    )
                )

                val mod = Mod(
                    modName,
                    result.data["version"] as String,
                    result.data["externalId"] as String,
                    result.data["source"] as String,
                    origin = selectedFile.toPath()
                )
                buildModContent(game, mod)

                game.modNames += mod.name
                serDeser.save(gameSettingsFile(game.name), game)

                tableMods.items += mod
                tableMods.scrollTo(mod)

                updateAllConflicts()
            }
        }
    }

    private fun deployMod(mod: Mod) {
        OperationWindow().showAndWait(
            stage,
            ResourceBundle.getBundle("deploy_mod"),
            DeployModTask(game, mod)
        )
        mod.deployTimeProperty.value = LocalDateTime.now()
        saveModSettings(game, mod)

        if (mod.hasConflicts()) {
            createBriefConflict(mod, tableMods.items)
                .listWinnerMods()
                .filter { it.isDeployed() }
                .forEach {
                    winnerMod -> OperationWindow().showAndWait(stage, ResourceBundle.getBundle("deploy_mod"), DeployModTask(game, winnerMod))
                }
        }

        val modPlugins = mod.listPluginNames().map { Plugin(it, true, mod) }
        if (!tablePlugin.items.containsAll(modPlugins)) {
            tablePlugin.items.addAll(modPlugins)
        }
    }

    private fun undeployMod(mod: Mod) {
        OperationWindow().showAndWait(
            stage,
            ResourceBundle.getBundle("undeploy_mod"),
            UndeployModTask(game, mod)
        )
        mod.deployTimeProperty.value = LocalDateTime.MIN
        saveModSettings(game, mod)

        if (mod.hasConflicts()) {
            val conflicts = createBriefConflict(mod, tableMods.items)
            conflicts
                .listLoserMods()
                .filter { it.isDeployed() }
                .forEach {
                    loserMod -> OperationWindow().showAndWait(stage, ResourceBundle.getBundle("deploy_mod"), DeployModTask(game, loserMod))
                }
            conflicts
                .listWinnerMods()
                .filter { it.isDeployed() }
                .forEach {
                    winnerMod -> OperationWindow().showAndWait(stage, ResourceBundle.getBundle("deploy_mod"), DeployModTask(game, winnerMod))
                }
        }

        val modPluginNames = mod.listPluginNames()
        val modPlugins = tablePlugin.items.filter { modPluginNames.contains(it.name) }
        tablePlugin.items.removeAll(modPlugins)
    }

    private fun uninstallMod(mod: Mod) {
        tableMods.items.remove(mod)
        undeployMod(mod)

        OperationWindow().showAndWait(stage, ResourceBundle.getBundle("delete_mod"), UninstallModTask(game, mod))

        game.modNames -= mod.name
        serDeser.save(gameSettingsFile(game.name), game)

        game.pluginManager.write(tablePlugin.items)
        deleteModSettings(game, mod)

        if (mod.hasConflicts()) {
            updateAllConflicts()
        }
    }

    private fun editModProperties(mod: Mod) {
        val externalSource =
            if (Mod.ExternalSource.entries.map { it.name }.toSet().contains(mod.externalSource))
                Mod.ExternalSource.valueOf(mod.externalSource)
            else
                Mod.ExternalSource.LOCAL
        val result = ModSettingsDialog().showAndWait(stage, mapOf(
            "name" to mod.name,
            "version" to mod.version,
            "externalId" to mod.externalId,
            "externalSource" to externalSource
        ))
        if (result.action == OK) {
            val oldName = mod.name
            deleteModSettings(game, mod)

            mod.nameProperty.value = result.data["name"] as String
            mod.versionProperty.value = result.data["version"] as String
            mod.externalIdProperty.value = result.data["externalId"] as String
            mod.externalSource = (result.data["externalSource"] as Mod.ExternalSource).name

            tablePlugin.items.filter { it.mod?.name == oldName }.forEach { it.mod?.name = mod.name }

            saveModSettings(game, mod)
            relocateModContent(game, oldName, mod.name)

            serDeser.save(gameSettingsFile(game.name), game)
        }
    }

    @FXML
    fun onAddUnpackedModButtonPressed() {
//        val selectedFolder = modDirectoryChooser.showDialog(stage)
//        if (selectedFolder != null) {
//            val dialog = Dialog<InstallModDialogResult>()
//            val fxmlLoader = FXMLLoader(
//                this.javaClass.getResource("/archive_content.fxml"),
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

    // -- MANAGING PLUGINS

    @FXML
    fun onApplyLoadOrderChanges() {
        game.pluginManager.write(tablePlugin.items, game.invalidateArchives)
    }

    @OptIn(ExperimentalSerializationApi::class)
    @FXML
    fun onApplySettingsChanges() {
        json.encodeToStream(applicationSettings, FileOutputStream(applicationSettingsFile))
    }

//    @FXML
//    fun onApplyGameChanges() {
//        game!!.save()
//    }

    @FXML
    fun onButtonDeployAllModsPressed() {
//        tableMods.items.forEach {
//            it.deploy()
//            val modMasters = it.mod.settings.masters.map { master -> Plugin(master) }
//            tableLoadOrder.items.addAll(modMasters)
//            val modPlugins = it.mod.settings.plugins.map { plugin -> Plugin(plugin) }
//            tableLoadOrder.items.addAll(modPlugins)
//        }
//        tableLoadOrder.refresh()
//        game!!.pluginManager.write(tableLoadOrder.items)
    }

    @FXML
    fun onButtonUndeployAllModsPressed() {
//        tableMods.items.forEach {
//            it.undeploy()
//
//            val modPlugins = it.mod.settings.masters.map { master -> Plugin(master) }
//            tableLoadOrder.items.removeAll(modPlugins)
//            tableLoadOrder.refresh()
//
//            game!!.pluginManager.write(tableLoadOrder.items)
//        }
    }

    @FXML
    fun onMocoSettingsPressed() {
        val dialogResult: DialogResult = MocoSettingsDialog().showAndWait(stage)
    }

    private fun updateAllConflicts(): Map<Mod, Conflict> {
        val allGameMods = tableMods.items
        val conflicts = OperationWindow().showAndWait(
            stage,
            ResourceBundle.getBundle("detect_conflicts"),
            ConflictDetectorTask(allGameMods)
        )
        allGameMods.forEachIndexed { index, mod -> conflicts[mod]?.let {
            conflict -> allGameMods[index].updateConflict(conflict)
        } }
        return conflicts
    }
}
