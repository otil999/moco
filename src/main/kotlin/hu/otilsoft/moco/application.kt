package hu.otilsoft.moco

import javafx.application.Application.launch
import javafx.scene.image.Image
import javafx.scene.image.ImageView
import java.util.*

fun imageView(resources: ResourceBundle, id: String): ImageView = ImageView(Image(resources.getString(id)))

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
