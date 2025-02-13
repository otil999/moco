package hu.otilsoft.moco.controller

import hu.otilsoft.moco.DialogResult.DialogAction.OK
import hu.otilsoft.moco.Plugin
import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.json
import hu.otilsoft.moco.model.ApplicationSettings
import hu.otilsoft.moco.model.FXMod
import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Profile
import hu.otilsoft.moco.view.ConflictDialog
import hu.otilsoft.moco.view.GameSettingsDialog
import hu.otilsoft.moco.view.InstallMod
import hu.otilsoft.moco.view.ProfileSettingsDialog
import javafx.application.Platform
import javafx.beans.binding.Bindings
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleStringProperty
import javafx.beans.value.ObservableValue
import javafx.collections.FXCollections
import javafx.concurrent.Task
import javafx.event.EventHandler
import javafx.fxml.FXML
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
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.FileInputStream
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

private fun createModRowDragDroppedEventHandler(row: TableRow<FXMod>, profile: Profile) = EventHandler<DragEvent> {
    rowDragged(it, row)
    profile.reorderMods(row.tableView.items.map { fxMod -> fxMod.mod })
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


class MainController(private val stage: Stage) : Initializable {
    private val applicationSettingsFile = Path.of(System.getenv("APPDATA"), "moco.json").toFile()
    private lateinit var applicationSettings: ApplicationSettings
    private lateinit var resources: ResourceBundle
    private val fileChooser = FileChooser()
    private val directoryChooser = DirectoryChooser()

    private fun initializeMocoSettings() {
        if (applicationSettingsFile.isFile) {
            loadMocoSettings()
        } else {
            applicationSettings = ApplicationSettings()
            saveMocoSettings()
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    private fun loadMocoSettings() {
        val fis = FileInputStream(applicationSettingsFile)
        AutoCloseable { fis.close() }.use { applicationSettings = json.decodeFromStream(fis) }
    }

    @OptIn(ExperimentalSerializationApi::class)
    private fun saveMocoSettings() {
        val fos = FileOutputStream(applicationSettingsFile)
        AutoCloseable { fos.close() }.use { json.encodeToStream(applicationSettings, fos) }
    }

    override fun initialize(fxmlUrl: URL, resources: ResourceBundle) {
        this.resources = resources
        initializeMocoSettings()

        checkBoxStartWithLast.selectedProperty().bindBidirectional(applicationSettings.autoStartWithLastGameProfileProperty)

//        if (applicationSettings.autoStartWithLastGameProfileProperty.value) {
//            choiceBoxGame.selectionModel.select(0)
//            // TODO: setting last profile
//            choiceBoxProfile.selectionModel.select(0)
//        }

        stage.icons.add(Image(resources.getString("WINDOW.MAIN.ICON")))
        stage.title = resources.getString("WINDOW.MAIN.TITLE")
        stage.width = 1024.0
        stage.height = 768.0

        choiceBoxGame.converter = object : StringConverter<Game>() {
            override fun toString(game: Game?): String = game?.name?: ""
            override fun fromString(string: String): Game {
                TODO("Not yet implemented")
            }
        }
        choiceBoxGame.onAction = EventHandler {
            choiceBoxGame.value?.let {
                it.initialize()
                choiceBoxProfile.items.clear()
                choiceBoxProfile.items.addAll(it.availableProfiles())
                choiceBoxProfile.selectionModel.select(0)
            }
        }
        choiceBoxGame.disableProperty().bind(Bindings.isEmpty(choiceBoxGame.itemsProperty().value))
        choiceBoxGame.items.addAll(applicationSettings.games.map { Game(it) })

        choiceBoxProfile.disableProperty().bind(choiceBoxGame.valueProperty().isNull)
        choiceBoxProfile.converter = object : StringConverter<Profile>() {
            override fun toString(profile: Profile?): String = profile?.name ?: ""
            override fun fromString(string: String): Profile {
                TODO("Not yet implemented")
            }
        }
        choiceBoxProfile.onAction = EventHandler {
            tableMods.items.addAll(FXCollections.observableArrayList())
            choiceBoxProfile.value?.let {
                it.initialize()
                val fxMods = it.listModsInProfile().map { mod -> FXMod(mod, it) }
                fxMods.forEach { mod -> mod.initialize() }
                tableMods.items.clear()
                tableMods.items.addAll(fxMods)
                tableLoadOrder.items.addAll(FXCollections.observableArrayList(it.plugins))
            }
        }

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
                onDragDropped = createModRowDragDroppedEventHandler(this, choiceBoxProfile.selectionModel.selectedItem)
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
    }

    private fun createTableRowContextMenu(tableRow: TableRow<FXMod>, resources: ResourceBundle) {
        val contextMenu = ContextMenu().apply {
            items.addAll(
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.VIEW_CONTENT")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item.mod
                        ProcessBuilder().command(*arrayOf("explorer.exe", mod.mocoModDestinationPath.toString())).start()
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.REBUILD_CONTENT")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item.mod
                        mod.buildContent()
                        mod.save()
                        choiceBoxProfile.value.createConflicts(mod)
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.DEPLOY")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item
                        mod.deploy()

                        val modMasters = mod.mod.settings.masters.map { Plugin(it) }
                        tableLoadOrder.items.addAll(modMasters)
                        val modPlugins = mod.mod.settings.plugins.map { Plugin(it) }
                        tableLoadOrder.items.addAll(modPlugins)

                        tableLoadOrder.refresh()
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.UNDEPLOY")).apply {
                    onAction = EventHandler { _ -> run {
                        val mod = tableRow.item
                        mod.undeploy()

                        val modPlugins = mod.mod.settings.plugins.map { Plugin(it) }
                        tableLoadOrder.items.removeAll(modPlugins)
                        tableLoadOrder.refresh()
                    } }
                },
                MenuItem(resources.getString("TABLE_ROW.MOD.CONTEXT_MENU.SHOW_CONFLICTS")).apply {
                    onAction = EventHandler { _ -> run {
                        val modConflicts = choiceBoxProfile.value.conflicts[tableRow.item.mod]!!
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

                        choiceBoxGame.value.mods.remove(mod.mod)
                        choiceBoxProfile.value.reorderMods(tableMods.items.map { it.mod })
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
    @FXML lateinit var choiceBoxProfile: ChoiceBox<Profile>
    @FXML lateinit var checkBoxUseHardLinks: CheckBox

    @FXML
    lateinit var checkBoxStartWithLast: CheckBox

    @FXML lateinit var choiceBoxGame: ChoiceBox<Game>

    @FXML
    lateinit var buttonDeployAllMods: Button

    @FXML
    lateinit var buttonUndeployAllMods: Button

    @FXML lateinit var buttonGameStart: Button
    @FXML lateinit var buttonGameAdd: Button
    @FXML lateinit var buttonGameDelete: Button
    @FXML lateinit var buttonGameSettings: Button
    @FXML lateinit var buttonProfileAdd: Button
    @FXML lateinit var buttonProfileDelete: Button
    @FXML lateinit var buttonProfileSettings: Button

    @FXML
    fun onAddPackedModButtonPressed() {
        val selectedFile = FileChooser().showOpenDialog(stage)
        if (selectedFile != null) {
            val game = choiceBoxGame.value
            val fxMod = InstallMod().showAndWait(stage, selectedFile.toPath(), game, choiceBoxProfile.value)
            if (fxMod != null) {
                game.mods.add(fxMod.mod)
                choiceBoxProfile.value.addMod(fxMod.mod)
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
        val selectedProfile = choiceBoxProfile.value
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
    fun onButtonDeployAllModsPressed() {
        tableMods.items.forEach {
            it.deploy()
            val modMasters = it.mod.settings.masters.map { master -> Plugin(master) }
            tableLoadOrder.items.addAll(modMasters)
            val modPlugins = it.mod.settings.plugins.map { plugin -> Plugin(plugin) }
            tableLoadOrder.items.addAll(modPlugins)
        }
        tableLoadOrder.refresh()
        choiceBoxGame.value.pluginManager?.write(tableLoadOrder.items)
    }

    @FXML
    fun onButtonUndeployAllModsPressed() {
        tableMods.items.forEach {
            it.undeploy()

            val modPlugins = it.mod.settings.masters.map { master -> Plugin(master) }
            tableLoadOrder.items.removeAll(modPlugins)
            tableLoadOrder.refresh()

            choiceBoxGame.value.pluginManager?.write(tableLoadOrder.items)
        }
    }

    @FXML
    fun onAddGame() {
//        val game = Game("starfield")
//        game.settings.gameDir = Path.of(System.getenv("USERPROFILE"), "Starfield")
//        game.settings.gameExecutable = game.settings.gameDir.resolve("Starfield.exe")
//        game.settings.gameModDir = game.settings.gameDir.resolve("Data")
//        game.settings.savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Starfield", "Saves")
//        game.settings.mocoDataDir = game.settings.mocoDataDir.resolve(game.name)
//        game.save()
//        game.initialize()

        val game = Game("Morrowind")
        game.settings.gameDir = Path.of("E:", "SteamLibrary", "steamapps", "common", "Morrowind")
        game.settings.gameExecutable = game.settings.gameDir.resolve("Morrowind.exe")
        game.settings.gameModDir = game.settings.gameDir.resolve("Data Files")
        game.settings.savesDir = game.settings.gameDir.resolve("Saves")
        game.settings.mocoDataDir = Path.of("E:", "Modding", "moco", game.name)
        game.save()
        game.initialize()

        applicationSettings.games.add(game.name)
        saveMocoSettings()

        choiceBoxGame.items.add(game)

        val profile = Profile(game, "Default")
        profile.save()
        profile.initialize()
        choiceBoxProfile.items.clear()
        choiceBoxProfile.items.add(profile)

        choiceBoxGame.selectionModel.select(game)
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
            val game = choiceBoxGame.value
            game.delete()
            choiceBoxGame.items.remove(game)
            choiceBoxGame.value = null
            applicationSettings.games.remove(game.name)
            saveApplicationSettings()
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    private fun saveApplicationSettings() {
        val fos = FileOutputStream(applicationSettingsFile)
        AutoCloseable { fos.close() }.use { json.encodeToStream(applicationSettings, fos) }
    }

    @FXML
    fun onButtonGameSettingsPressed() {
        val game = choiceBoxGame.value
        val result = GameSettingsDialog().showAndWait(stage, choiceBoxGame.value)
        if (result.action == OK) {
            game.settings.gameDir = Path.of(result.data["gameDir"] as String)
            game.settings.gameModDir = Path.of(result.data["gameModDir"] as String)
            game.settings.useHardLinks = result.data["useHardLinks"] as Boolean
            game.settings.mocoDataDir = Path.of(result.data["mocoDataDir"] as String)
            game.save()
        }
    }

    @FXML
    fun onStartGame() {
        stage.scene.root.isDisable = true
        Thread(LaunchGameTask(stage.scene, choiceBoxProfile.value, choiceBoxGame.value)).start()
    }

    private class LaunchGameTask(private val scene: Scene, private val profile: Profile, private val game: Game) : Task<Any>() {
        override fun call(): Any {
            println("START")
            profile.installProfileSaves()
            game.startGame()
            return Any()
        }

        override fun succeeded() {
            Platform.runLater {
                profile.backupProfileSaves()
                scene.root.isDisable = false
            }
            println("END")
        }
    }

    @FXML
    fun onAddProfile() {
        val selectedGame = choiceBoxGame.value
        val profile = Profile(selectedGame, "New Profile")
        val result = ProfileSettingsDialog().showAndWait(stage, profile)
        if (result.action == OK) {
            profile.name = result.data["name"] as String
            profile.settings.useProfileSaves = result.data["profileSaves"] as Boolean
            profile.save()

            choiceBoxProfile.items.add(profile)
            choiceBoxProfile.selectionModel.select(profile)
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
            choiceBoxProfile.value.delete()
            choiceBoxProfile.items.remove(choiceBoxProfile.value)
        }
    }

    @FXML
    fun onButtonProfileSettingsPressed() {
        val selectedProfileIndex = choiceBoxProfile.selectionModel.selectedIndex
        val selectedProfile = choiceBoxProfile.value
        val result = ProfileSettingsDialog().showAndWait(stage, selectedProfile)
        if (result.action == OK) {
            selectedProfile.oldName = selectedProfile.name
            selectedProfile.name = result.data["name"] as String
            selectedProfile.settings.useProfileSaves = result.data["profileSaves"] as Boolean
            selectedProfile.save()

            choiceBoxProfile.itemsProperty().value[selectedProfileIndex] = choiceBoxProfile.value
            choiceBoxProfile.selectionModel.select(selectedProfileIndex)
        }
    }
}
