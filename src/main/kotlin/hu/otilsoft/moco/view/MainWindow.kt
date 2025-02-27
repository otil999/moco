package hu.otilsoft.moco.view

import hu.otilsoft.moco.*
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.model.*
import hu.otilsoft.moco.model.SerDeser.Companion.serDeser
import javafx.application.Platform
import javafx.beans.binding.Bindings
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleStringProperty
import javafx.beans.value.ObservableValue
import javafx.collections.FXCollections
import javafx.concurrent.Task
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.geometry.Pos
import javafx.scene.Scene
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URL
import java.nio.file.Path
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.*
import kotlin.io.path.deleteExisting
import kotlin.io.path.isDirectory
import kotlin.io.path.name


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
    private val applicationSettingsFile = Path.of(System.getenv("APPDATA"), "moco.json").toFile()
    private val fileChooser = FileChooser()
    private val directoryChooser = DirectoryChooser()
    private val conflictManager = ConflictManager()
//    private var conflicts: MutableMap<Mod, Conflict> = mutableMapOf()

    private lateinit var applicationSettings: ApplicationSettings
    private lateinit var resources: ResourceBundle
    private lateinit var gameContentManager: GameContentManager
    private lateinit var game: Game
    private lateinit var profile: Profile

    @FXML private lateinit var buttonAddPackedMod: Button
    @FXML private lateinit var buttonAddUnpackedMod: Button
    @FXML private lateinit var buttonApplyLoadOrderChanges: Button
    @FXML private lateinit var tableLoadOrder: TableView<Plugin>
    @FXML private lateinit var tableMods: TableView<FXMod>
    @FXML private lateinit var choiceBoxProfile: ChoiceBox<String>
    @FXML private lateinit var choiceBoxGame: ChoiceBox<SupportedGame>
    @FXML private lateinit var buttonDeployAllMods: Button
    @FXML private lateinit var buttonUndeployAllMods: Button
    @FXML private lateinit var buttonGameStart: Button
    @FXML private lateinit var buttonGameAdd: Button
    @FXML private lateinit var buttonGameDelete: Button
    @FXML private lateinit var buttonGameSettings: Button
    @FXML private lateinit var buttonProfileAdd: Button
    @FXML private lateinit var buttonProfileDelete: Button
    @FXML private lateinit var buttonProfileSettings: Button
    @FXML private lateinit var buttonMocoSettings: Button
    @FXML private lateinit var toolBarModding: ToolBar
    @FXML private lateinit var tabPane: TabPane

    fun gameSettingsFile(gameName: String) = Path.of(System.getenv("APPDATA"), "moco-${gameName}.json").toFile()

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
        val incomingRow = tableItems[incomingIndex]
        tableItems.remove(incomingRow)
        tableItems.add(row.index, incomingRow)
        tableView.selectionModel.select(incomingRow)

        event.isDropCompleted = true
    }

    private fun createModRowDragDroppedEventHandler(row: TableRow<FXMod>) = EventHandler<DragEvent> {
        rowDragged(it, row)

        val incomingIndex = it.dragboard.string.toInt()
        val profileMod = profile.mods[incomingIndex]
        profile.mods.removeAt(incomingIndex)
        profile.mods.add(row.index, profileMod)
        serDeser.save(game.profileSettingsFile(profile.name), profile)

        val movedMod = game.findModByName(profileMod.modName)!!
        val conflict = conflictManager.createBriefConflicts(movedMod, game.listModsInProfile(profile))
        row.tableView.items[row.index].updateConflict(conflict)

        var i = row.index + 1
        for (affectedMod in game.profileModsSublistFromMod(profile, movedMod)) {
            val newConflict = conflictManager.createBriefConflicts(affectedMod, game.listModsInProfile(profile))
            row.tableView.items[i].updateConflict(newConflict)
            i++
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

    class ModIndexTableCell : TableCell<FXMod, Int>() {
        override fun updateItem(item: Int?, empty: Boolean) {
            text = if (empty) null else index.toString()
        }
    }

    class LocalDateTimeCell : TableCell<FXMod, LocalDateTime>() {
        override fun updateItem(item: LocalDateTime?, empty: Boolean) {
            if (empty) {
                text = null
            } else {
                item?.let { text = if (it == LocalDateTime.MIN) "" else DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").format(it) }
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

    private fun initializeMocoSettings() {
        if (applicationSettingsFile.isFile) {
            applicationSettings = serDeser.load<ApplicationSettings>(applicationSettingsFile)
        } else {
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
        choiceBoxGame.items.addAll(applicationSettings.games.map { SupportedGame.internalNameOf(it) })

        choiceBoxProfile.disableProperty().bind(Bindings.isEmpty(choiceBoxProfile.itemsProperty().value))
        choiceBoxProfile.onAction = EventHandler {
            val selectedProfileName = choiceBoxProfile.value
            selectedProfileName?.let { onProfileSelected(selectedProfileName) }
        }

        buttonMocoSettings.graphic = imageView(resources, "BUTTON.MOCO_SETTINGS.ICON")
        buttonGameAdd.graphic = imageView(resources, "BUTTON.GAME_ADD.ICON")

        buttonGameStart.graphic = imageView(resources, "BUTTON.GAME_START.ICON")
        buttonGameStart.disableProperty().bind(choiceBoxProfile.valueProperty().isNull)

        buttonGameDelete.graphic = imageView(resources, "BUTTON.GAME_DELETE.ICON")
        buttonGameDelete.disableProperty().bind(choiceBoxGame.valueProperty().isNull)

        buttonGameSettings.graphic = imageView(resources, "BUTTON.GAME_SETTINGS.ICON")
        buttonGameSettings.disableProperty().bind(choiceBoxGame.valueProperty().isNull)

        buttonProfileAdd.graphic = imageView(resources, "BUTTON.GAME_ADD.ICON")
        buttonProfileAdd.disableProperty().bind(choiceBoxGame.valueProperty().isNull)

        buttonProfileDelete.graphic = imageView(resources, "BUTTON.GAME_DELETE.ICON")
        buttonProfileDelete.disableProperty().bind(choiceBoxProfile.valueProperty().isNull)

        buttonProfileSettings.graphic = imageView(resources, "BUTTON.GAME_SETTINGS.ICON")
        buttonProfileSettings.disableProperty().bind(choiceBoxProfile.valueProperty().isNull)

        val indexTableColumn = tableLoadOrder.columns[0] as TableColumn<Plugin, Int>
        val indexCellFactory: Callback<TableColumn<Plugin, Int>, TableCell<Plugin, Int>> = Callback { IndexTableCell() as TableCell<Plugin, Int> }
        indexTableColumn.cellFactory = indexCellFactory

        val enabledTableColumn = tableLoadOrder.columns[1] as TableColumn<Plugin, Boolean>
        val checkBoxCellFactory: Callback<TableColumn<Plugin, Boolean>, TableCell<Plugin, Boolean>> = Callback { CheckBoxTableCell() }
        enabledTableColumn.cellFactory = checkBoxCellFactory
        enabledTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<Plugin, Boolean>, ObservableValue<Boolean>> {
                data -> SimpleBooleanProperty(data.value.enabled).apply {
            addListener { _, _, newValue -> data.value.enabled = newValue }
        }
        }

        val managedTableColumn = tableLoadOrder.columns[2] as TableColumn<Plugin, Boolean>
        managedTableColumn.cellFactory = checkBoxCellFactory
        managedTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<Plugin, Boolean>, ObservableValue<Boolean>> {
                data -> SimpleBooleanProperty(data.value.managed).apply {
            addListener { _, _, newValue -> data.value.managed = newValue }
        }
        }

        val pluginTableColumn = tableLoadOrder.columns[3] as TableColumn<Plugin, String>
        val stringCellFactory: Callback<TableColumn<Plugin, String>, TableCell<Plugin, String>> = Callback { SimpleTableCell() as TableCell<Plugin, String> }
        pluginTableColumn.cellFactory = stringCellFactory
        pluginTableColumn.cellValueFactory = Callback<TableColumn.CellDataFeatures<Plugin, String>, ObservableValue<String>> {
                data -> SimpleStringProperty(data.value.name)
        }

        val modIndexTableColumn = tableMods.columns[0] as TableColumn<FXMod, Int>
        modIndexTableColumn.cellFactory = Callback { ModIndexTableCell() }

        val modDeployedTableColumn = tableMods.columns[1] as TableColumn<FXMod, Boolean>
        modDeployedTableColumn.cellFactory = Callback { CheckBoxTableCell() }
        modDeployedTableColumn.cellValueFactory = Callback { it.value.deployedProperty }

        val modConflictTableColumn = tableMods.columns[2] as TableColumn<FXMod, Pair<Boolean, Boolean>>
        modConflictTableColumn.cellFactory = Callback { ConflictTableCell(resources) }
        modConflictTableColumn.cellValueFactory = Callback { it.value.modConflictsProperty }

        val modNameTableColumn = tableMods.columns[3] as TableColumn<FXMod, String>
        modNameTableColumn.cellValueFactory = Callback { it.value.modNameProperty }

        val modVersionTableColumn = tableMods.columns[4] as TableColumn<FXMod, String>
        modVersionTableColumn.cellValueFactory = Callback { it.value.modVersionProperty }

        val modRegisteredTimeTableColumn = tableMods.columns[5] as TableColumn<FXMod, LocalDateTime>
        modRegisteredTimeTableColumn.cellFactory = Callback { LocalDateTimeCell() }
        modRegisteredTimeTableColumn.cellValueFactory = Callback { it.value.registrationTimeProperty }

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
        toolBarModding.disableProperty().bind(choiceBoxProfile.valueProperty().isNull)
        tabPane.disableProperty().bind(choiceBoxProfile.valueProperty().isNull)

        Platform.runLater { choiceBoxGame.requestFocus() }
    }

    private fun createTableRowContextMenu(tableRow: TableRow<FXMod>, resources: ResourceBundle) {
        val contextMenu = ContextMenu().apply {
            items.addAll(
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.VIEW_CONTENT")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item.mod
                        ProcessBuilder().command(*arrayOf("explorer.exe", gameContentManager.modLocation(game!!, mod).toString())).start()
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.REBUILD_CONTENT")).apply {
                    onAction = EventHandler { _ -> run {
//                        val mod = tableRow.item.mod
//                        mod.buildContent()
//                        mod.save()
//                        choiceBoxProfile.value.createConflicts(mod)
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.DEPLOY")).apply {
                    onAction = EventHandler { _ -> deployMod(tableRow.item) }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.UNDEPLOY")).apply {
                    onAction = EventHandler { _ -> undeployMod(tableRow.item) }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.UNINSTALL")).apply {
                    onAction = EventHandler { _ -> uninstallMod(tableRow.item) }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.SHOW_CONFLICTS")).apply {
//                    onAction = EventHandler { _ -> run {
//                        conflicts[tableRow.item.mod]?.let { ConflictDialog().showAndWait(stage, it) }
//                    } }
                    graphic = imageView(resources, "TABLE_ROW.MOD.CONTEXT_MENU.SHOW_CONFLICTS.ICON")
                }
            )
        }
        tableRow.contextMenuProperty().bind(
            Bindings.`when`(tableRow.emptyProperty()).then(null as ContextMenu?).otherwise(contextMenu)
        )
    }

    // -- GAME MANAGEMENT

    private fun onGameSelected(supportedGame: SupportedGame) {
        game = serDeser.load<Game>(gameSettingsFile(supportedGame.name))
        gameContentManager = GameContentManager(game)
        game.initialize()
        choiceBoxProfile.items.clear()
        choiceBoxProfile.items.addAll(game.availableProfileNames())
        choiceBoxProfile.selectionModel.select(0)
    }

    @FXML
    fun onAddGame() {
        val result = NewGameDialog().showAndWait(stage)
        if (result.action == OK) {
            val supportedGame = result.data["supportedGame"] as SupportedGame
            game = supportedGame.newInstance()
            game.setDefaults()
            serDeser.save(gameSettingsFile(game.internalName), game)
            game.initialize()

            applicationSettings.games.add(supportedGame.internalName)
            serDeser.save(applicationSettingsFile, applicationSettings)

            val profile = Profile("Default")
            serDeser.save(game.profileSettingsFile(profile.name), profile)

            choiceBoxGame.items.add(supportedGame)
            choiceBoxProfile.items.clear()
            choiceBoxProfile.items.add(profile.name)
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
            choiceBoxProfile.items.clear()
            choiceBoxGame.items.remove(choiceBoxGame.value)
            choiceBoxGame.value = null

            game.delete()
            gameSettingsFile(game.internalName).delete()
            applicationSettings.games.remove(choiceBoxGame.value.internalName)
            serDeser.save(applicationSettingsFile, applicationSettings)
        }
    }

    @FXML
    fun onButtonGameSettingsPressed() {
        val result = GameSettingsDialog().showAndWait(stage, game)
        if (result.action == OK) {
            game.gameDir = Path.of(result.data["gameDir"] as String)
            game.gameModDir = Path.of(result.data["gameModDir"] as String)
            game.useHardLinks = result.data["useHardLinks"] as Boolean
            game.mocoDataDir = Path.of(result.data["mocoDataDir"] as String)
            serDeser.save(gameSettingsFile(game.internalName), game)
        }
    }

    @FXML
    fun onStartGame() {
        stage.scene.root.isDisable = true
        Thread(LaunchGameTask(stage.scene, profile, game)).start()
    }

    private class LaunchGameTask(private val scene: Scene, private val profile: Profile, private val game: Game) : Task<Any>() {
        private val saveGameManager = SaveGameManager(game, profile)

        override fun call(): Any {
            try {
                saveGameManager.installSaves()
                game.launch()
            } catch (ex: Exception) {
                ex.printStackTrace()
            }
            return Any()
        }

        override fun succeeded() {
            saveGameManager.backupSaves()
            Platform.runLater {
                scene.root.isDisable = false
            }
        }
    }

    // -- PROFILE MANAGEMENT

    private fun onProfileSelected(profileName: String) {
        profile = serDeser.load(game.profileSettingsFile(profileName))
        val conflicts = conflictManager.createAllBriefConflicts(game.listModsInProfile(profile)).toMutableMap()
        tableMods.items.clear()
        for (profileMod in profile.mods) {
            val mod = game.findModByName(profileMod.modName)
            mod?.let {
                tableMods.items.addAll(FXMod(mod, profileMod, conflicts[mod] ?: BriefConflict(mod)))
            }
        }
        tableLoadOrder.items.clear()
        tableLoadOrder.items.addAll(profile.plugins)
    }

    @FXML
    fun onAddProfile() {
        val profile = Profile()
        val result = ProfileSettingsDialog().showAndWait(stage, profile)
        if (result.action == OK) {
            profile.name = result.data["name"] as String
            profile.useProfileSaves = result.data["profileSaves"] as Boolean
            profile.plugins.addAll(game.pluginManager.defaults())
            serDeser.save(game.profileSettingsFile(profile.name), profile)

            choiceBoxProfile.items.add(profile.name)
            choiceBoxProfile.selectionModel.select(profile.name)
        }
    }

    @FXML
    fun onDeleteProfile() {
        val alert = Alert(Alert.AlertType.CONFIRMATION, resources.getString("PROFILE_DELETE_CONFIRMATION.TEXT"), ButtonType.YES, ButtonType.NO)
        alert.headerText = "Are you sure?"
        (alert.dialogPane.scene.window as Stage).icons.add(imageView(resources, "WINDOW.MAIN.ICON").image)
        (alert.dialogPane.lookupButton(ButtonType.YES) as Button).graphic = imageView(resources, "BUTTON.YES.ICON")
        (alert.dialogPane.lookupButton(ButtonType.NO) as Button).graphic = imageView(resources, "BUTTON.NO.ICON")
        if (alert.showAndWait().get() == ButtonType.YES) {
            choiceBoxProfile.items.remove(profile.name)
            game.profileSettingsFile(profile.name).delete()
            val mocoProfileSavesDir = game.mocoSavesDir().resolve(profile.name)
            if (mocoProfileSavesDir.isDirectory()) {
                mocoProfileSavesDir.recursiveDelete { _, _ -> }
            }
            if (choiceBoxProfile.items.isNotEmpty()) {
                choiceBoxProfile.selectionModel.select(0)
            }
        }
    }

    @FXML
    fun onButtonProfileSettingsPressed() {
        val result = ProfileSettingsDialog().showAndWait(stage, profile)
        if (result.action == OK) {
            val oldProfileName = profile.name
            game.profileSettingsFile(oldProfileName).delete()
            val selectedProfileIndex = choiceBoxProfile.selectionModel.selectedIndex

            val newProfileName = result.data["name"] as String
            profile.name = newProfileName
            profile.useProfileSaves = result.data["profileSaves"] as Boolean
            serDeser.save(game.profileSettingsFile(newProfileName), profile)

            choiceBoxProfile.itemsProperty().value[selectedProfileIndex] = choiceBoxProfile.value
            choiceBoxProfile.selectionModel.select(selectedProfileIndex)
        }
    }

    // -- MOD MANAGEMENT

    @FXML
    fun onAddPackedModButtonPressed() {
        val selectedFile = FileChooser().showOpenDialog(stage)
        selectedFile?.let {
            val result = InstallModDialog().showAndWait(stage, selectedFile.toPath(), game)
            if (result.action == OK) {
                val registeredMod = result.data["mod"] as Mod
                serDeser.save(game.modSettingsFile(registeredMod.name), registeredMod)
                game.mods.add(registeredMod)

                profile.addMod(registeredMod)
                serDeser.save(game.profileSettingsFile(profile.name), profile)

                val profileMods = game.listModsInProfile(profile)
                val conflict = conflictManager.createBriefConflicts(registeredMod, profileMods)

                tableMods.items.add(FXMod(registeredMod, profile.getProfileModByModName(registeredMod.name), conflict))
                tableLoadOrder.items.addAll(profile.listPlugins(registeredMod))
            }
        }
    }

    private fun deployMod(fxMod: FXMod) {
        UpdateGameContentDialog().showAndWait(stage, game, profile, fxMod, UpdateGameContentController.Action.DEPLOY, gameContentManager)
        fxMod.deployTimeProperty.value = LocalDateTime.now()
        val mod = fxMod.mod
        profile.addPlugins(mod)
        serDeser.save(game.profileSettingsFile(profile.name), profile)
        tableLoadOrder.items.addAll(profile.listPlugins(mod))
    }

    private fun undeployMod(fxMod: FXMod) {
        UpdateGameContentDialog().showAndWait(stage, game, profile, fxMod, UpdateGameContentController.Action.UNDEPLOY, gameContentManager)
        fxMod.deployTimeProperty.value = LocalDateTime.MIN
        val mod = fxMod.mod
        tableLoadOrder.items.removeAll(profile.listPlugins(mod))
        profile.removePlugins(mod)
        serDeser.save(game.profileSettingsFile(profile.name), profile)
//                    val mod = fxMod.mod
//                    profile.conflicts[mod]?.getLosers()?.forEach { deployConflictingMod(it) }
//                    profile.conflicts[mod]?.getWinners()?.forEach { deployConflictingMod(it) }
//        val mod = fxMod.mod
//        val modPlugins = mod.listPlugins().map { Plugin(it.toString()) }
//        tableLoadOrder.items.removeAll(modPlugins)
//        val modMasters = mod.listMasters().map { Plugin(it.toString()) }
//        tableLoadOrder.items.removeAll(modMasters)
//        tableLoadOrder.items.clear()
//        tableLoadOrder.items.addAll(profile.plugins)
    }

    private fun uninstallMod(fxMod: FXMod) {
        UpdateGameContentDialog().showAndWait(stage, game, profile, fxMod, UpdateGameContentController.Action.UNINSTALL, gameContentManager)
        val mod = fxMod.mod
        profile.removeMod(mod)
        serDeser.save(game.profileSettingsFile(profile.name), profile)

        game.mods.remove(mod)
        game.modSettingsFile(mod.name).delete()

        tableMods.items.remove(fxMod)

//        game.pluginManager.write(profile.plugins)
//
//        modSettingsFile(game, modSettingsFileName(mod)).delete()
//        profile.removePlugins(mod)
//        serDeser.save(profileSettingsFile(game, profileSettingsFileName(profile.name)), profile)
//        reorderMods(profile)

//                    val mod = fxMod.mod
//                    profile.conflicts[mod]?.getLosers()?.forEach { deployConflictingMod(it) }
//                    profile.conflicts[mod]?.getWinners()?.forEach { deployConflictingMod(it) }

//        val mod = fxMod.mod
//        val modPlugins = mod.listPluginNames().map { Plugin(it) }
//        tableLoadOrder.items.removeAll(modPlugins)
//        tableLoadOrder.refresh()
//
//        tableMods.items.remove(fxMod)
//        tableMods.refresh()
//
//        profile.mods.remove(profile.findProfileModByName(mod.name))
//        serDeser.save(game.profileSettingsFile(profile.name), profile)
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

    // -- MANAGING PLUGINS

    @FXML
    fun onApplyLoadOrderChanges() {
        profile.plugins.clear()
        profile.plugins.addAll(tableLoadOrder.items)
        game.pluginManager.write(profile.plugins)
        serDeser.save(game.profileSettingsFile(profile.name), profile)
    }

    @OptIn(ExperimentalSerializationApi::class)
    @FXML
    fun onApplySettingsChanges() {
        json.encodeToStream(applicationSettings, FileOutputStream(applicationSettingsFile))
    }

    @FXML
    fun onApplyGameChanges() {
//        game!!.save()
    }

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

    // -- CONFLICT MANAGEMENT

    @Serializable
    private data class ApplicationSettings(
        var autoStartWithLastGameProfile: Boolean = false,
        var games: MutableSet<String> = mutableSetOf()
    )
}
