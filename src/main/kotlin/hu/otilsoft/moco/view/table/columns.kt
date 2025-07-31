package hu.otilsoft.moco.view.table

import hu.otilsoft.moco.model.Plugin
import javafx.scene.control.TableCell
import javafx.scene.control.TableColumn
import javafx.scene.control.TableView


fun createPluginTableColumns(tablePlugin: TableView<Plugin>) {
    val indexTableColumn = tablePlugin.columns[0] as TableColumn<Plugin, Int>
    indexTableColumn.cellFactory = Callback { IndexTableCell() as TableCell<Plugin, Int> }
}
