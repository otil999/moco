package hu.otilsoft.moco.view.table

import hu.otilsoft.moco.model.Mod
import javafx.collections.ObservableList
import javafx.event.EventHandler
import javafx.scene.control.TableRow
import javafx.scene.control.TableView
import javafx.scene.input.ClipboardContent
import javafx.scene.input.DragEvent
import javafx.scene.input.MouseEvent
import javafx.scene.input.TransferMode


fun <T> getVisibleRowCount(table: TableView<T>) =
    // Only works if the table is displayed and has been laid out
    table
        .lookupAll(".table-row-cell")
        .filterIsInstance<TableRow<T>>()
        .count { !it.isEmpty && it.isVisible }


fun createRowDragDetectedEventHandler(row: TableRow<*>) = EventHandler<MouseEvent> {
    val dragBoard = row.startDragAndDrop(TransferMode.MOVE)
    val content = ClipboardContent()
    content.putString(row.index.toString())
    dragBoard.setContent(content)
}


fun createRowDragOverEventHandler(row: TableRow<*>) = EventHandler<DragEvent> { event ->
        val dragBoard = event.dragboard
        if (dragBoard.hasString()) {
            val eventY = event.sceneY
            val tableView = row.tableView
            val sceneY = tableView.localToScene(0.0, 0.0).y
            if (eventY - sceneY < 45.0) {
                tableView.scrollTo(row.index - 1)
            } else if (sceneY + tableView.height - 45.0 < eventY) {
                val visibleRowCount = getVisibleRowCount(row.tableView)
                val scrollToValue = row.index - visibleRowCount + 3
                if (scrollToValue <= row.tableView.items.size - visibleRowCount) {
                    tableView.scrollTo(scrollToValue)
                }
            }

            val srcIndex = dragBoard.string.toInt()
            if (row.index != srcIndex && !row.isEmpty) {
                event.acceptTransferModes(TransferMode.MOVE)
            }
        }
    }


fun <T> createRowDragDroppedEventHandler(row: TableRow<T>) = EventHandler<DragEvent> { dragRow(it, row) }


fun <T> dragRow(event: DragEvent, row: TableRow<T>): T {
    val incomingIndex = event.dragboard.string.toInt()
    val tableView = row.tableView
    val tableItems = tableView.items

    val incomingValue = tableItems[incomingIndex]
    tableItems.remove(incomingValue)
    tableItems.add(row.index, incomingValue)
    tableView.selectionModel.select(incomingValue)

    event.isDropCompleted = true

    return incomingValue
}

fun dragModRow(event: DragEvent, row: TableRow<Mod>, mods: ObservableList<Mod>): Mod {
    val incomingIndex = event.dragboard.string.toInt()
    val tableView = row.tableView

    val incomingValue = mods[incomingIndex]
    mods.remove(incomingValue)
    mods.add(row.index, incomingValue)
    tableView.selectionModel.select(incomingValue)

    event.isDropCompleted = true

    return incomingValue
}
