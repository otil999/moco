package hu.otilsoft.moco

import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Profile
import hu.otilsoft.moco.view.ExceptionDialog
import javafx.scene.control.Alert
import java.nio.file.CopyOption
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.setAttribute


class SaveGameManager(game: Game) {
    private val backupDir = "MocoSavesBackup"
    private val subDir = "Default"
    private val gameSavesDir = game.savesDir
    private val mocoSavesDir = game.mocoSavesDir()

    fun backupVanillaSaves() {
        val backupSavesDir = gameSavesDir.parent.resolve(backupDir)
        gameSavesDir.toFile().renameTo(backupSavesDir.toFile())
    }

    fun restoreVanillaSaves() {
        val backupSavesDir = gameSavesDir.parent.resolve(backupDir)
        gameSavesDir.setAttribute("dos:readonly", false)
        gameSavesDir.recursiveDelete { _, _ -> }
        backupSavesDir.toFile().renameTo(gameSavesDir.toFile())
    }

    fun deployProfileSaves() {
        gameSavesDir.createDirectories()
        val mocoProfileSavesDir = mocoSavesDir.resolve(subDir)
        mocoProfileSavesDir.toFile().listFiles()?.forEach {
            println("$it => ${gameSavesDir.resolve(it.name)}")
            Files.copy(it.toPath(), gameSavesDir.resolve(it.name), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun takeProfileSaves() {
        val mocoProfileSavesDir = mocoSavesDir.resolve(subDir)
        mocoProfileSavesDir.createDirectories()
        gameSavesDir.toFile().listFiles()?.forEach {
            println("$it => ${mocoProfileSavesDir.resolve(it.name)}")
            Files.copy(it.toPath(), mocoProfileSavesDir.resolve(it.name), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
