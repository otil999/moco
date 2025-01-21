package hu.otilsoft.moco.view

import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.controller.InstallMod
import hu.otilsoft.moco.model.FXMod
import hu.otilsoft.moco.model.Profile
import javafx.fxml.FXMLLoader
import javafx.scene.Scene
import javafx.stage.Stage
import java.nio.file.Path
import java.time.LocalDateTime
import java.util.*

class InstallMod {
    fun showAndWait(stage: Stage, selectedFile: Path, game: Game, profile: Profile): FXMod {
        val resources = ResourceBundle.getBundle("install_mod")
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/install_mod.fxml"), resources)
        val dialog = Stage()
        val controller = InstallMod(dialog, game, selectedFile)
        fxmlLoader.setController(controller)

        dialog.initOwner(stage)
        dialog.scene = Scene(fxmlLoader.load())
        dialog.onShown = OwnerCenterEventHandler()
        dialog.showAndWait()

        val registeredMod = controller.result ?: throw Exception("faszom")
        registeredMod.buildContent()
        registeredMod.settings.registrationTime = LocalDateTime.now().toString()
        registeredMod.save()
        return FXMod(registeredMod, profile)
    }
}
