package hu.otilsoft.moco.view

import hu.otilsoft.moco.controller.MainController
import javafx.fxml.FXMLLoader
import javafx.scene.Scene
import javafx.stage.Stage
import java.util.*


class Main(stage: Stage) {
    init {
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/main.fxml"), ResourceBundle.getBundle("main"))
        fxmlLoader.setController(MainController(stage))

        stage.scene = Scene(fxmlLoader.load())
        stage.show()
    }
}
