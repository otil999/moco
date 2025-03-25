package hu.otilsoft.moco

import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Profile
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.setAttribute


class SaveGameManager(game: Game, private val profile: Profile) {
    private val backupDir = "MocoSavesBackup"
    private val gameSavesDir = game.savesDir
    private val mocoSavesDir = game.mocoSavesDir()

    private fun backupVanillaSaves() {
        val backupSavesDir = gameSavesDir.parent.resolve(backupDir)
        gameSavesDir.toFile().renameTo(backupSavesDir.toFile())
    }

    private fun restoreVanillaSaves() {
        val backupSavesDir = gameSavesDir.parent.resolve(backupDir)
        gameSavesDir.setAttribute("dos:readonly", false)
        gameSavesDir.recursiveDelete { _, _ -> }
        backupSavesDir.toFile().renameTo(gameSavesDir.toFile())
    }

    fun installSaves() {
        if (profile.useProfileSaves) {
            backupVanillaSaves()

            gameSavesDir.createDirectories()
            val mocoProfileSavesDir = mocoSavesDir.resolve(profile.name)
            mocoProfileSavesDir.toFile().listFiles()?.forEach {
                println("$it => ${gameSavesDir.resolve(it.name)}")
                Files.copy(it.toPath(), gameSavesDir.resolve(it.name))
            }
        }
    }

    fun backupSaves() {
        if (profile.useProfileSaves) {
            val mocoProfileSavesDir = mocoSavesDir.resolve(profile.name)
            mocoProfileSavesDir.createDirectories()
            gameSavesDir.toFile().listFiles()?.forEach {
                println("$it => ${mocoProfileSavesDir.resolve(it.name)}")
                Files.copy(it.toPath(), mocoProfileSavesDir.resolve(it.name), StandardCopyOption.REPLACE_EXISTING)
            }

            restoreVanillaSaves()
        }
    }
}
