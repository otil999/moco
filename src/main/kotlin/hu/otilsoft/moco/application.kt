package hu.otilsoft.moco

import hu.otilsoft.moco.view.Main
import javafx.application.Application
import javafx.application.Application.launch
import javafx.event.EventHandler
import javafx.scene.image.Image
import javafx.scene.image.ImageView
import javafx.stage.Stage
import javafx.stage.WindowEvent
import kotlinx.serialization.json.Json
import java.nio.file.Path
import java.util.*

val defaultPath = Path.of("/")
val json = Json() { encodeDefaults = true; prettyPrint = true }

fun imageView(resources: ResourceBundle, id: String): ImageView = ImageView(Image(resources.getString(id)))

fun Path.split(): List<String> {
    val parts = mutableListOf<String>()
    var start = this
    while (true) {
        val parent = start.parent
        if (parent != null) {
            parts.add(0, parent.relativize(start).toString())
        } else {
            parts.add(0, start.toString())
        }
        if (parent == null) {
            break
        }
        start = parent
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


data class DialogResult(val action: DialogAction, val data: Map<String, Any> = emptyMap()) {
    enum class DialogAction { OK, CANCEL }
}


class ModCoordinatorApplication : Application() {
    override fun start(primaryStage: Stage) {
        Main(primaryStage)
    }
}


fun main(args: Array<String>) {
//    val s = Path.of("E:", "Modding","moco","fallout3","mods","MAIN FALLOUT 3 HD INTRO VIDEO - REWORKED VERSION-26355-v1-0-1720342826.rar","Data")
//    val sf = Path.of("E:", "Modding","moco","fallout3","mods","MAIN FALLOUT 3 HD INTRO VIDEO - REWORKED VERSION-26355-v1-0-1720342826.rar","Data","Video","kutya.bik")
//    val d = Path.of("E:", "Modding","moco","fallout3","mods","MAIN FALLOUT 3 HD INTRO VIDEO - REWORKED VERSION-26355-v1-0-1720342826.rar")
//    println(d.resolve(s.relativize(sf)))
    launch(ModCoordinatorApplication::class.java, *args)
}
