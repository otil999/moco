package hu.otilsoft.moco

import hu.otilsoft.moco.view.MainWindow
import javafx.application.Application
import javafx.event.EventHandler
import javafx.scene.image.Image
import javafx.scene.image.ImageView
import javafx.stage.Stage
import javafx.stage.WindowEvent
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Path
import java.util.*
import kotlin.io.path.deleteExisting


val defaultPath: Path = Path.of("/")
val json = Json {
    encodeDefaults = true
    prettyPrint = true
    serializersModule = module
}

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

fun Path.recursiveDelete(listener: (file: String) -> Unit) {
    this.toFile().listFiles()?.forEach {
        if (it.isDirectory()) {
            println("Entering $it...")
            it.toPath().recursiveDelete(listener)
        } else {
            listener(it.toString())
        }
        println("Deleting $it...")
        it.delete()
    }
    this.deleteExisting()
}

class OwnerCenterEventHandler : EventHandler<WindowEvent> {
    override fun handle(windowEvent: WindowEvent) {
        val window = windowEvent.source as Stage
        val owner = window.owner
        window.x = owner.x + owner.width / 2.0 - window.width / 2.0
        window.y = owner.y + owner.height / 2.0 - window.height / 2.0
    }
}


data class DialogResult(var action: DialogAction, var data: Map<String, Any> = emptyMap()) {
    enum class DialogAction { OK, CANCEL }
}


class ModCoordinatorApplication : Application() {
    override fun start(primaryStage: Stage) {
        MainWindow(primaryStage)
    }
}


@Serializable
data class ApplicationSettings(
    var autoStartWithLastGameProfile: Boolean = false,
    var games: MutableSet<String> = mutableSetOf()
)


fun main(args: Array<String>) {
    Application.launch(ModCoordinatorApplication::class.java/*, *args*/)
//    runBlocking {
//        val job = launch {
//            cucc()
//        }
//        println("Done") // main coroutine continues while a previous one is delayed
//    }
}

suspend fun cucc() = coroutineScope {
    launch {
        delay(1500L)

    }
    launch {
        delay(2000L)
        println("World2")
    }
    launch {
        delay(1000L)
        println("World1")
    }
    println("Hello")
}
