package hu.otilsoft.moco.view

import hu.otilsoft.moco.imageView
import javafx.concurrent.Task
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.Label
import javafx.scene.control.ProgressBar
import javafx.stage.Modality
import javafx.stage.Stage
import javafx.stage.StageStyle
import java.net.URL
import java.util.*


class OperationWindow {
    fun <T> showAndWait(owner: Stage, resources: ResourceBundle, task: OperationTask<T>) : T {
        val stage = Stage()
        val controller = OperationController(stage, task)
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/operation.fxml"), resources)
        fxmlLoader.setController(controller)

        stage.scene = Scene(fxmlLoader.load())
        stage.initOwner(owner)
        stage.initModality(Modality.WINDOW_MODAL)
        stage.initStyle(StageStyle.UTILITY)
        stage.showAndWait()

        return task.get()
    }
}


class OperationController<T>(private val stage: Stage, private val task: OperationTask<T>) : Initializable {
    @FXML
    private lateinit var progressBar: ProgressBar

    @FXML
    private lateinit var labelOperation: Label

    @FXML
    private lateinit var labelTask: Label

    override fun initialize(url: URL, resources: ResourceBundle) {
        stage.icons.add(imageView(resources,"WINDOW.ICON").image)
        stage.title = resources.getString("WINDOW.TITLE")

        task.stage = stage
        task.resources = resources
        task.progressBar = progressBar
        task.labelOperation = labelOperation
        task.labelTask = labelTask

        Thread(task, "OperationTask").start()
    }
}


abstract class OperationTask<T> : Task<T>() {
    lateinit var resources: ResourceBundle
    lateinit var stage: Stage
    lateinit var progressBar: ProgressBar
    lateinit var labelOperation: Label
    lateinit var labelTask: Label
}
