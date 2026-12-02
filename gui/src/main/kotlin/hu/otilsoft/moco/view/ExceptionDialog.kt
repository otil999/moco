package hu.otilsoft.moco.view

import javafx.scene.control.Alert
import javafx.scene.control.Alert.AlertType
import javafx.scene.control.Label
import javafx.scene.control.TextArea
import javafx.scene.layout.GridPane
import javafx.scene.layout.Priority
import javafx.stage.Stage


class ExceptionDialog {
    fun showAndWait(owner: Stage, headerText: String, throwable: Throwable) {
        val alert = Alert(AlertType.ERROR, throwable.message).apply {
            initOwner(owner)
            title = "Exception"
            this.headerText = headerText
        }
        val label = Label("The exception stacktrace was:")
        val textArea = TextArea(throwable.stackTraceToString()).apply {
            isEditable = false
            isWrapText = true
            maxWidth = Double.MAX_VALUE
            maxHeight = Double.MAX_VALUE
        }

        GridPane.setVgrow(textArea, Priority.ALWAYS)
        GridPane.setHgrow(textArea, Priority.ALWAYS)

        val expContent = GridPane()
        expContent.maxWidth = Double.MAX_VALUE
        expContent.add(label, 0, 0)
        expContent.add(textArea, 0, 1)

        alert.dialogPane.expandableContent = expContent
        alert.showAndWait()
    }
}
