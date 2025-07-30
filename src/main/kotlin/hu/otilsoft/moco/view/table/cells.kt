package hu.otilsoft.moco.view.table

import hu.otilsoft.moco.imageView
import hu.otilsoft.moco.model.Mod
import javafx.geometry.Pos
import javafx.scene.control.Label
import javafx.scene.control.TableCell
import javafx.scene.layout.HBox
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.*


class SimpleTableCell : TableCell<Any, Any>() {
    override fun updateItem(item: Any?, empty: Boolean) {
        super.updateItem(item, empty)
        text = if (empty) null else item.toString()
    }
}


class IndexTableCell : TableCell<Any, Any>() {
    override fun updateItem(item: Any?, empty: Boolean) {
        super.updateItem(item, empty)
        text = if (empty) null else index.toString()
    }
}


class ModIndexTableCell : TableCell<Mod, Int>() {
    override fun updateItem(item: Int?, empty: Boolean) {
        super.updateItem(item, empty)
        text = if (empty) null else (index + 1).toString()
    }
}


class LocalDateTimeCell : TableCell<Any, LocalDateTime>() {
    override fun updateItem(item: LocalDateTime?, empty: Boolean) {
        super.updateItem(item, empty)
        if (empty) {
            text = null
        } else {
            item?.let {
                text = if (it == LocalDateTime.MIN) "" else DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").format(it)
            }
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


class ModTagsTableCell : TableCell<Mod, List<String>>() {
    override fun updateItem(item: List<String>?, empty: Boolean) {
        super.updateItem(item, empty)
        if (empty) {
            text = null
        } else {
            item?.let {
                text = item.joinToString(",")
            }
        }
    }
}
