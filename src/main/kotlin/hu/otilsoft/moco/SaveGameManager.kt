package hu.otilsoft.moco

import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Profile
import hu.otilsoft.moco.view.ExceptionDialog
import javafx.scene.control.Alert
import java.nio.file.CopyOption
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.setAttribute
import java.time.LocalDateTime
import java.time.ZoneOffset.UTC

class SaveGameManager(game: Game) {
    private val backupDir = "MocoSavesBackup"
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
        mocoSavesDir.toFile().listFiles()?.forEach {
            println("$it => ${gameSavesDir.resolve(it.name)}")
            Files.copy(it.toPath(), gameSavesDir.resolve(it.name), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun takeProfileSaves() {
        mocoSavesDir.createDirectories()
        gameSavesDir.toFile().listFiles()?.forEach {
            println("$it => ${mocoSavesDir.resolve(it.name)}")
            Files.copy(it.toPath(), mocoSavesDir.resolve(it.name), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun listCurrentSaves(): List<Pair<LocalDateTime, String>> = saveGameEntries(gameSavesDir)

    private fun saveGameEntries(dir: Path) = dir.toFile().listFiles()
        ?.filter { it.isFile }
        ?.map { LocalDateTime.ofEpochSecond(it.lastModified() / 1000, 0, UTC) to it.name }
        ?: emptyList()

    fun listBackupSaves(): List<Pair<LocalDateTime, String>> = saveGameEntries(mocoSavesDir)
    fun listVanillaBackupSaves(): List<Pair<LocalDateTime, String>> = saveGameEntries(gameSavesDir.parent.resolve(backupDir))
}
