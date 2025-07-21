package hu.otilsoft.moco

import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.view.ExceptionDialog
import javafx.application.Platform
import javafx.concurrent.Task
import javafx.scene.Scene
import javafx.stage.Stage
import java.io.File
import java.io.IOException
import java.nio.file.Path
import kotlin.io.path.name


fun launch(game: Game) {
    val command = mutableListOf(game.gameLaunchExecutable.toString())
    if (game.gameLaunchArguments.isNotBlank()) {
        println(game.gameLaunchArguments)
        command.addAll(game.gameLaunchArguments.split(" "))
    }
    println("XXXXX:$command")
    val processBuilder = ProcessBuilder(command)
    processBuilder.directory(game.gameLaunchStartDir.toFile())
    processBuilder.inheritIO()
    processBuilder.start()
//    println("Executable stared.")
//    waitForProcess(game.gameExecutable)
//    println("Executable finished.")
}

//private fun waitForProcess(processName: String, retry: Int = 10): Boolean {
//    var retryCounter = 0
//    while (true) {
//        if (findProcess(processName)) {
//            println("Process $processName started.")
//            break
//        }
//        Thread.sleep(1000)
//        retryCounter++
//        if (retryCounter > retry) {
//            println("Process timeout.")
//            return false
//        }
//        println("Waiting for process to start...")
//    }
//    while (true) {
//        if (!findProcess(processName)) {
//            println("Process finished.")
//            break
//        }
//        println("Waiting for process $processName to finish...")
//        Thread.sleep(1000)
//    }
//    return true
//}

//private fun findProcess(processName: String) = ProcessHandle
//    .allProcesses()
//    .map { it.info().command() }
//    .peek { println(it) }
//    .anyMatch { it.isPresent && it.get().contains(processName) }


class LaunchGameTask(private val scene: Scene, private val game: Game) : Task<Any>() {
    override fun call(): Any {
        launch(game)
        return Any()
    }

    override fun failed() {
        super.failed()
        ExceptionDialog().showAndWait(scene.window as Stage, "Unable to start game.", exception)
        Platform.runLater {
            scene.root.isDisable = false
        }
    }

    override fun succeeded() {
        Platform.runLater {
            scene.root.isDisable = false
        }
    }
}
