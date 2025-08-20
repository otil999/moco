package hu.otilsoft.moco.view.table

import hu.otilsoft.moco.model.Mod
import hu.otilsoft.moco.model.Plugin
import javafx.beans.binding.Bindings
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty
import javafx.scene.control.TableCell
import javafx.scene.control.TableColumn
import javafx.scene.control.TableView
import javafx.scene.control.cell.CheckBoxTableCell
import javafx.util.Callback
import java.time.LocalDateTime
import java.util.ResourceBundle


fun createPluginTableColumns(tablePlugin: TableView<Plugin>) {
    val indexTableColumn = tablePlugin.columns[0] as TableColumn<Plugin, Int>
    indexTableColumn.cellFactory = Callback { IndexTableCell() as TableCell<Plugin, Int> }

    val enabledTableColumn = tablePlugin.columns[1] as TableColumn<Plugin, Boolean>
    enabledTableColumn.cellFactory = Callback { CheckBoxTableCell() }
    enabledTableColumn.cellValueFactory = Callback { it.value.enabledProperty }

    val pluginTableColumn = tablePlugin.columns[2] as TableColumn<Plugin, String>
    pluginTableColumn.cellFactory = Callback { SimpleTableCell() as TableCell<Plugin, String> }
    pluginTableColumn.cellValueFactory = Callback { it.value.nameProperty }

    val modTableColumn = tablePlugin.columns[3] as TableColumn<Plugin, String>
    modTableColumn.cellFactory = Callback { SimpleTableCell() as TableCell<Plugin, String> }
    modTableColumn.cellValueFactory = Callback { it.value.modNameProperty }
}


fun createModsTableColumns(tableMods: TableView<Mod>, resources: ResourceBundle) {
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

    val modTagsColumn = tableMods.columns[7] as TableColumn<Mod, List<String>>
    modTagsColumn.cellFactory = Callback { ModTagsTableCell() }
    modTagsColumn.cellValueFactory = Callback {
        val listProperty = (it.value as Mod).tagsProperty
        Bindings.createObjectBinding({ listProperty.toList() }, listProperty)
    }
}


fun createSaveGameTableColumns(
    tableCurrentSaves: TableView<Pair<LocalDateTime, String>>,
    tableBackupSaves: TableView<Pair<LocalDateTime, String>>
) {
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
}
