package hu.otilsoft.moco

import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Profile
import hu.otilsoft.moco.view.ExceptionDialog
import javafx.scene.control.Alert
import java.nio.file.CopyOption
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.LocalDateTime
import java.time.ZoneOffset.UTC
import kotlin.io.path.*

class SaveGameManager(game: Game) {
    private val backupDir = "MocoSavesBackup"
    private val gameSavesDir = game.savesDir
    private val mocoSavesDir = game.mocoSavesDir()

    init {
        if (availableProfiles().isEmpty()) {
            createProfile("default")
        }
    }

    fun availableProfiles() = mocoSavesDir.toFile().listFiles()?.filter { it.isDirectory }?.map { it.name } ?: mutableListOf()

    fun deployProfileSaves(profile: String) {
        gameSavesDir.createDirectories()
        mocoSavesDir.resolve(profile).toFile().listFiles()?.forEach {
            println("$it => $gameSavesDir")
            Files.copy(it.toPath(), gameSavesDir.resolve(it.name), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun takeProfileSaves(profile: String) {
        mocoSavesDir.resolve(profile).createDirectories()
        gameSavesDir.toFile().listFiles()?.forEach {
            println("$it => ${mocoSavesDir.resolve(it.name)}")
            Files.copy(it.toPath(), mocoSavesDir.resolve(profile).resolve(it.name), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun listCurrentSaves(): List<Pair<LocalDateTime, String>> = saveGameEntries(gameSavesDir)
    fun listProfileSaves(profile: String): List<Pair<LocalDateTime, String>> = saveGameEntries(mocoSavesDir.resolve(profile))

    private fun saveGameEntries(dir: Path) = dir.toFile().listFiles()
        ?.filter { it.isFile }
        ?.map { LocalDateTime.ofEpochSecond(it.lastModified() / 1000, 0, UTC) to it.name }
        ?: emptyList()

    fun deleteProfileSave(profile: String, file: String) {
        mocoSavesDir.resolve(profile).resolve(file).deleteIfExists()
    }

    fun deleteCurrentSave(file: String) {
        gameSavesDir.resolve(file).deleteIfExists()
    }

    fun createProfile(profile: String) {
        val profileDir = mocoSavesDir.resolve(profile)
        if (profileDir.notExists()) {
            profileDir.createDirectories()
        }
    }

    @OptIn(ExperimentalPathApi::class)
    fun deleteProfile(profile: String) {
        val profileDir = mocoSavesDir.resolve(profile)
        if (profileDir.exists()) {
            profileDir.deleteRecursively()
        }
    }

    fun renameProfile(oldProfile: String, newProfile: String) {
        val oldProfileDir = mocoSavesDir.resolve(oldProfile)
        val newProfileDir = mocoSavesDir.resolve(newProfile)
        oldProfileDir.toFile().renameTo(newProfileDir.toFile())
    }
}
