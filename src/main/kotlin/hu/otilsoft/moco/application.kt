package hu.otilsoft.moco

import javafx.application.Application.launch
import javafx.event.EventHandler
import javafx.scene.image.Image
import javafx.scene.image.ImageView
import javafx.stage.Stage
import javafx.stage.WindowEvent
import java.nio.file.Path
import java.util.*

fun imageView(resources: ResourceBundle, id: String): ImageView = ImageView(Image(resources.getString(id)))

fun Path.split(): List<String> {
    var start = this
    val parts = mutableListOf(start.fileName.toString())
    while (start.parent != null) {
        start = start.parent
        start?.let { parts.add(0, start.toString()) }
    }
    return parts
}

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
}
