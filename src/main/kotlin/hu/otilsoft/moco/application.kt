package hu.otilsoft.moco

import javafx.application.Application.launch
import javafx.event.EventHandler
import javafx.scene.image.Image
import javafx.scene.image.ImageView
import javafx.stage.Stage
import javafx.stage.WindowEvent
import java.util.*

fun imageView(resources: ResourceBundle, id: String): ImageView = ImageView(Image(resources.getString(id)))

class OwnerCenterEventHandler : EventHandler<WindowEvent> {
    override fun handle(windowEvent: WindowEvent) {
        val window = windowEvent.source as Stage
        val owner = window.owner
        window.x = owner.x + owner.width / 2.0 - window.width / 2.0
        window.y = owner.y + owner.height / 2.0 - window.height / 2.0
    }
}


fun main(args: Array<String>) {
    launch(ModCoordinatorApplication::class.java, *args)
//    LoadOrderManager.backupPluginsFile()
//    val plugins = mutableMapOf<String, Boolean>()
//    providedPlugins.forEach { plugin -> plugins[plugin] = true }
//    userPlugins.forEach { plugin -> plugins[plugin] = false }
//    LoadOrderManager.writePluginsFile(plugins)

//    val mod = Mod(StarField(), "Starfield Gadgets", "1.8")
//    mod.unpack(Path.of("s:", "Modding", "Starfield", "animation", "Starfield Gadgets-8112-1-8-1718213362.rar"))
//    mod.buildContent(0)
//    mod.createMetaData()
//    mod.deploy()
//    mod.undeploy()
}
