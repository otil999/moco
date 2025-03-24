package hu.otilsoft.moco

import java.io.File
import java.nio.file.Path
import kotlin.io.path.name


fun launch(launchCommand: List<String>, startDir: File, launcherExecutable: Path, gameExecutable: Path) {
    val processBuilder = ProcessBuilder(launchCommand)
    processBuilder.directory(startDir)
    processBuilder.start()
    if (launcherExecutable != defaultPath) {
        if (waitForProcess(launcherExecutable.name, 10)) {
            println("Launcher stared.")
            waitForProcess(gameExecutable.name)
            println("Launcher finished.")
        }
    } else {
        println("Executable stared.")
        waitForProcess(gameExecutable.name)
        println("Executable finished.")
    }
}

private fun waitForProcess(processName: String, retry: Int = 3): Boolean {
    var retryCounter = 0
    while (true) {
        if (findProcess(processName)) {
            println("Process started.")
            break
        }
        Thread.sleep(1000)
        retryCounter++
        if (retryCounter > retry) {
            println("Process timeout.")
            return false
        }
        println("Waiting for process to start...")
    }
    while (true) {
        if (!findProcess(processName)) {
            println("Process finished.")
            break
        }
        Thread.sleep(1000)
    }
    return true
}

private fun findProcess(processName: String) = ProcessHandle
    .allProcesses()
    .map { it.info().command() }
    .anyMatch { it.isPresent && it.get().contains(processName) }
