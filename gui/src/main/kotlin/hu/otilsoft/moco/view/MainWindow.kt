package hu.otilsoft.moco.view

import hu.otilsoft.moco.*
import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.SerDeser.Companion.serDeser
import hu.otilsoft.moco.model.*
import hu.otilsoft.moco.view.table.*
import javafx.application.Platform
import javafx.beans.binding.Bindings
import javafx.beans.property.SimpleListProperty
import javafx.collections.FXCollections
import javafx.collections.transformation.FilteredList
import javafx.event.EventHandler
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.*
import javafx.scene.control.Alert.AlertType
import javafx.scene.image.Image
import javafx.scene.input.*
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
import java.util.*
import java.util.function.Predicate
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
    private val mods = FXCollections.observableArrayList(mutableListOf<Mod>())
    private val plugins = FXCollections.observableArrayList(mutableListOf<Plugin>())

    private lateinit var applicationSettings: ApplicationSettings
    private lateinit var resources: ResourceBundle
    private lateinit var game: Game
    private lateinit var modManager: ModManager
    private lateinit var saveGameManager: SaveGameManager

    @FXML private lateinit var buttonAddPackedMod: Button
    @FXML private lateinit var buttonAddUnpackedMod: Button
    @FXML private lateinit var buttonApplyLoadOrderChanges: Button
    @FXML private lateinit var buttonRefreshLoadOrder: Button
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
    @FXML private lateinit var buttonManageSaveProfiles: Button
    @FXML private lateinit var buttonManageTags: Button
    @FXML private lateinit var textFieldModFilter: TextField
    @FXML private lateinit var buttonClearModFilter: Button
    @FXML private lateinit var textFieldPluginFilter: TextField
    @FXML private lateinit var buttonClearPluginFilter: Button

    private fun createModRowDragDroppedEventHandler(row: TableRow<Mod>) = EventHandler<DragEvent> {
        val draggedMod = dragModRow(it, row, mods)

        mods.filter { it.indexProperty.value > row.index }.forEachIndexed { index, mod -> mod.indexProperty.value = row.index + index + 1 }

        game.modNames -= draggedMod.name
        game.modNames.add(row.index, draggedMod.name)
        saveGameMetadata(game)

        if (draggedMod.hasConflicts()) {
            if (draggedMod.isDeployed()) {
                deployMod(draggedMod)
            } else {
                updateAllConflicts()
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
        stage.width = 1778.0
        stage.height = 1000.0

        choiceBoxGame.converter = object : StringConverter<SupportedGame>() {
            override fun toString(supportedGame: SupportedGame?): String = supportedGame?.displayName?: ""
            override fun fromString(string: String): SupportedGame { TODO("Not yet implemented") }
        }
        choiceBoxGame.onAction = EventHandler { choiceBoxGame.value?.let { onGameSelected(it) } }
        choiceBoxGame.disableProperty().bind(Bindings.isEmpty(choiceBoxGame.itemsProperty().value))
        choiceBoxGame.items.addAll(applicationSettings.games.map { SupportedGame.of(it) })

        buttonGameStart.graphic = imageView(resources, "BUTTON.GAME_START.ICON")
        buttonGameStart.disableProperty().bind(choiceBoxGame.valueProperty().isNull)

        buttonGameDelete.graphic = imageView(resources, "BUTTON.GAME_DELETE.ICON")
        buttonGameDelete.disableProperty().bind(choiceBoxGame.valueProperty().isNull)

        buttonGameSettings.graphic = imageView(resources, "BUTTON.GAME_SETTINGS.ICON")
        buttonGameSettings.disableProperty().bind(choiceBoxGame.valueProperty().isNull)

        tablePlugin.rowFactory = Callback {
            TableRow<Plugin>().apply {
                onDragDetected = createRowDragDetectedEventHandler(this)
                onDragOver = createRowDragOverEventHandler(this)
                onDragDropped = EventHandler {
                    dragPluginRow(it, this, plugins)
                    tablePlugin
                        .items
                        .filter { plugin -> plugin.indexProperty.value > this.index }
                        .forEachIndexed { index, mod -> mod.indexProperty.value = this.index + index + 1 }
                }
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

        buttonMocoSettings.graphic = imageView(resources, "BUTTON.MOCO_SETTINGS.ICON")
        buttonGameAdd.graphic = imageView(resources, "BUTTON.GAME_ADD.ICON")
        buttonReloadSaves.graphic = imageView(resources, "BUTTON.RELOAD_SAVES.ICON")
        buttonDeployProfileSaves.graphic = imageView(resources, "BUTTON.RESTORE_SAVES.ICON")
        buttonSaveProfileSaves.graphic = imageView(resources, "BUTTON.BACKUP_SAVES.ICON")
        choiceBoxSaveProfile.onAction = EventHandler { onReloadSaves() }
        buttonManageTags.graphic = imageView(resources,"BUTTON.MANAGE_TAGS.ICON")
        buttonManageSaveProfiles.graphic = imageView(resources,"BUTTON.MANAGE_SAVE_PROFILES.ICON")
        buttonAddPackedMod.graphic = imageView(resources,"BUTTON.ADD_PACKED_MOD.ICON")
        buttonAddUnpackedMod.graphic = imageView(resources,"BUTTON.ADD_UNPACKED_MOD.ICON")
        buttonApplyLoadOrderChanges.graphic = imageView(resources,"BUTTON.APPLY_LOAD_ORDER_CHANGES.ICON")
        buttonRefreshLoadOrder.graphic = imageView(resources,"BUTTON.REFRESH_LOAD_ORDER.ICON")
        buttonDeployAllMods.graphic = imageView(resources,"BUTTON.DEPLOY_ALL.ICON")
        buttonUndeployAllMods.graphic = imageView(resources,"BUTTON.UNDEPLOY_ALL.ICON")
        buttonClearModFilter.graphic = imageView(resources, "BUTTON.CLEAR_MOD_FILTER.ICON")
        buttonClearPluginFilter.graphic = imageView(resources, "BUTTON.CLEAR_PLUGIN_FILTER.ICON")
        fileChooser.title = resources.getString("WINDOW.MOD_FILE_CHOOSER.TITLE")
        directoryChooser.title = resources.getString("WINDOW.MOD_DIRECTORY_CHOOSER.TITLE")
        tabPane.disableProperty().bind(choiceBoxGame.valueProperty().isNull)
        buttonManageTags.disableProperty().bind(choiceBoxGame.valueProperty().isNull)

        createPluginTableColumns(tablePlugin)
        createModsTableColumns(tableMods, resources)
        createSaveGameTableColumns(tableCurrentSaves, tableBackupSaves)

        tableBackupSaves.rowFactory = Callback {
            TableRow<Pair<LocalDateTime, String>>().also { createProfileSaveGamesTableRowContextMenu(it, resources) }
        }
        tableCurrentSaves.rowFactory = Callback {
            TableRow<Pair<LocalDateTime, String>>().also { createCurrentSaveGamesTableRowContextMenu(it, resources) }
        }

        Platform.runLater { choiceBoxGame.requestFocus() }
    }

    private fun createTableRowContextMenu(tableRow: TableRow<Mod>, resources: ResourceBundle) {
        val contextMenu = ContextMenu().apply {
            items.addAll(
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.VISIT_NEXUS")).apply {
                    id = "CtxMenuItemVisit"
                    graphic = imageView(resources, "TABLE_ROW.MOD.CONTEXT_MENU.VISIT_NEXUS.ICON")
                    onAction = EventHandler { _ ->
                        Desktop.getDesktop().browse(URI(modManager.externalLink(tableRow.item)))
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
                        val location = modManager.getModLocation(mod)
                        ProcessBuilder().command(*arrayOf("explorer.exe", location.toString())).start()
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.REBUILD_CONTENT")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item
                        modManager.buildModContent(mod)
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
                        val conflict = createDetailedConflicts(tableRow.item, mods)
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
            modManager = ModManager(game)
            val loadedMods = modManager.loadAllGameMods()
            loadedMods.forEachIndexed { idx, mod ->
                mod.indexProperty.value = idx + 1
                game.tags.addAll(mod.tags)
            }

            mods.clear()
            mods.addAll(loadedMods)

            tableMods.items = FilteredList(mods)
            tableMods.scrollTo(0)
            updateAllConflicts()

            fillTablePlugin()
            tablePlugin.scrollTo(0)

            saveGameManager = SaveGameManager(game)

            choiceBoxSaveProfile.items.clear()
            choiceBoxSaveProfile.itemsProperty().bind(SimpleListProperty(FXCollections.observableList(saveGameManager.availableProfiles())))
            choiceBoxSaveProfile.selectionModel.select(0)
        } catch (fse: FileSystemException) {
            ExceptionDialog().showAndWait(stage, "Unable to initialize game.", fse)
            choiceBoxGame.selectionModel.clearSelection()
        } catch (fnfe: FileNotFoundException) {
            ExceptionDialog().showAndWait(stage, "Unable to load game configuration file.", fnfe)
            choiceBoxGame.selectionModel.clearSelection()
        }
    }

    private fun fillTablePlugin() {
        val deployedMods = tableMods.items.filter { it.isDeployed() }
        val deployedPlugins = game.pluginManager.read(deployedMods)
        deployedPlugins.forEachIndexed { idx, plugin -> plugin.indexProperty.value = idx + 1 }
        plugins.clear()
        plugins.addAll(deployedPlugins)
        tablePlugin.items = FilteredList(plugins)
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
        val alert = Alert(AlertType.CONFIRMATION, resources.getString("GAME_DELETE_CONFIRMATION.TEXT"), ButtonType.YES, ButtonType.NO)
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
    fun onAddSaveProfile() {
        val profile = choiceBoxSaveProfile.selectionModel.selectedItem
        choiceBoxSaveProfile.items.add(profile)
        saveGameManager.createProfile(profile)
    }

    @FXML
    fun onDeleteSaveProfile() {
        val profile = choiceBoxSaveProfile.selectionModel.selectedItem
        saveGameManager.deleteProfile(profile)
        choiceBoxSaveProfile.items.remove(choiceBoxSaveProfile.selectionModel.selectedItem)
        choiceBoxSaveProfile.selectionModel.select(0)
    }

    @FXML
    fun onManageSaveProfiles() {
        SaveProfileManagerDialog().showAndWait(stage, saveGameManager)

        val oldSelectedProfile = choiceBoxSaveProfile.selectionModel.selectedItem
        choiceBoxSaveProfile.items.clear()
        choiceBoxSaveProfile.items.addAll(saveGameManager.availableProfiles())
        if (choiceBoxSaveProfile.items.contains(oldSelectedProfile)) {
            choiceBoxSaveProfile.selectionModel.select(oldSelectedProfile)
        } else {
            choiceBoxSaveProfile.selectionModel.select(0)
        }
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
            val result = ArchiveContentDialog().showAndWait(stage, mapOf("archive" to archive, "modNames" to game.modNames, "gameTags" to game.tags))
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
                    origin = selectedFile.toPath(),
                    tags = result.data["tags"] as MutableList<String>
                )
                modManager.buildModContent(mod)

                game.modNames += mod.name
                serDeser.save(gameSettingsFile(game.name), game)

                mods += mod
                mod.indexProperty.value = mods.indexOf(mod) + 1
                tableMods.scrollTo(mod)

                updateAllConflicts()
            }
        }
    }

    private fun deployMod(mod: Mod) {
        var conflicts: Conflict? = null
        if (mod.hasConflicts()) {
            conflicts = createDetailedConflicts(mod, mods)
        }

        OperationWindow().showAndWait(
            stage,
            ResourceBundle.getBundle("deploy_mod"),
            DeployModTask(game, mod)
        )
        mod.deployTimeProperty.value = LocalDateTime.now()
        modManager.saveModSettings(mod)

        conflicts?.let {
            OperationWindow().showAndWait(
                stage,
                ResourceBundle.getBundle("deploy_mod"),
                DeployConflictResolverTask(game, conflicts.winnerOfWinners())
            )
        }

        fillTablePlugin()
        onApplyLoadOrderChanges()
    }

    private fun undeployMod(mod: Mod) {
        var conflicts: Conflict? = null
        if (mod.hasConflicts()) {
            conflicts = createDetailedConflicts(mod, mods)
        }

        OperationWindow().showAndWait(
            stage,
            ResourceBundle.getBundle("undeploy_mod"),
            UndeployModTask(game, mod)
        )
        mod.deployTimeProperty.value = LocalDateTime.MIN
        modManager.saveModSettings(mod)

        conflicts?.let {
            OperationWindow().showAndWait(
                stage,
                ResourceBundle.getBundle("deploy_mod"),
                DeployConflictResolverTask(game, conflicts.winnerOfLosers())
            )
            OperationWindow().showAndWait(
                stage,
                ResourceBundle.getBundle("deploy_mod"),
                DeployConflictResolverTask(game, conflicts.winnerOfWinners())
            )
        }

        val modPlugins = plugins.filter { game.pluginManager.listModPluginNames(mod).contains(it.name) }
        plugins.removeAll(modPlugins)

        onApplyLoadOrderChanges()
    }

    private fun uninstallMod(mod: Mod) {
        mods -= mod
        undeployMod(mod)

        OperationWindow().showAndWait(stage, ResourceBundle.getBundle("delete_mod"), UninstallModTask(game, mod))

        game.modNames -= mod.name
        serDeser.save(gameSettingsFile(game.name), game)
        modManager.deleteModSettings(mod)

        if (mod.hasConflicts()) {
            updateAllConflicts()
        }

        mods.forEach { it.indexProperty.value = mods.indexOf(it) + 1}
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
            "externalSource" to externalSource,
            "modTags" to mod.tags,
            "gameTags" to game.tags
        ))
        if (result.action == OK) {
            val oldName = mod.name
            modManager.deleteModSettings(mod)

            mod.nameProperty.value = result.data["name"] as String
            mod.versionProperty.value = result.data["version"] as String
            mod.externalIdProperty.value = result.data["externalId"] as String
            mod.externalSource = (result.data["externalSource"] as Mod.ExternalSource).name
            mod.tagsProperty.clear()
            mod.tagsProperty.addAll(result.data["tags"] as List<String>)

            tablePlugin.items.filter { it.mod?.name == oldName }.forEach { it.mod?.name = mod.name }

            modManager.saveModSettings(mod)
            modManager.relocateModContent(oldName, mod.name)

            val idx = game.modNames.indexOf(oldName)
            game.modNames.remove(oldName)
            game.modNames.add(idx, mod.name)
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

    @FXML
    fun onKeyTypedInModFilterTextField() {
        (tableMods.items as FilteredList<Mod>).predicate = Predicate {
            value -> value.name.lowercase().contains(textFieldModFilter.text.lowercase()) or value.tags.contains(textFieldModFilter.text)
        }
    }

    @FXML
    fun onClearModFilterButtonPressed() {
        textFieldModFilter.text = ""
        onKeyTypedInModFilterTextField()
    }

    // -- MANAGING PLUGINS

    @FXML
    fun onApplyLoadOrderChanges() {
        game.pluginManager.write(tablePlugin.items)
    }
    
    @FXML
    fun onRefreshLoadOrder() {
        fillTablePlugin()
        onKeyTypedInPluginFilterTextField()
        tablePlugin.scrollTo(0)
    }

    @OptIn(ExperimentalSerializationApi::class)
    @FXML
    fun onApplySettingsChanges() {
        json.encodeToStream(applicationSettings, FileOutputStream(applicationSettingsFile))
    }

    @FXML
    fun onButtonDeployAllModsPressed() {
        tableMods.items.forEach { deployMod(it) }
    }

    @FXML
    fun onButtonUndeployAllModsPressed() {
        tableMods.items.forEach { undeployMod(it) }
    }

    @FXML
    fun onMocoSettingsPressed() {
        val dialogResult: DialogResult = MocoSettingsDialog().showAndWait(stage)
    }

    private fun updateAllConflicts() {
        val conflicts = OperationWindow().showAndWait(
            stage,
            ResourceBundle.getBundle("detect_conflicts"),
            ConflictDetectorTask(mods)
        )
        mods.forEachIndexed { index, mod -> conflicts[mod]?.let {
            conflict -> mods[index].updateConflict(conflict)
        } }
    }

    @FXML
    fun onManageTags() {
        val dialogResult = TagsManagerDialog().showAndWait(stage, game.tags)
        if (dialogResult.action == OK) {
            game.tags.addAll(dialogResult.data["tags"] as Set<String>)
        }
    }

    @FXML
    fun onKeyTypedInPluginFilterTextField() {
        (tablePlugin.items as FilteredList<Plugin>).predicate = Predicate {
            value -> value.name.lowercase().contains(textFieldPluginFilter.text.lowercase()) or (value.mod?.name?.lowercase()?.contains(textFieldPluginFilter.text) == true)
        }
    }

    @FXML
    fun onClearPluginFilterButtonPressed() {
        textFieldPluginFilter.text = ""
        onKeyTypedInPluginFilterTextField()
    }
}
