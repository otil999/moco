package hu.otilsoft.moco

import hu.otilsoft.moco.model.FXMod
import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Mod
import hu.otilsoft.moco.model.Profile
import hu.otilsoft.moco.view.UpdateGameContentController
import hu.otilsoft.moco.view.UpdateGameContentController.Action
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.io.path.deleteIfExists
import kotlin.io.path.isRegularFile

class GameContentManager(private val game: Game) {
    fun deployMod(fxMod: FXMod, profile: Profile, listener: (Action, String) -> Unit) {
        deployModContent(fxMod, listener)
        fxMod.deployTimeProperty.value = LocalDateTime.now()
        profile.save()
    }

    private fun deployModContent(fxMod: FXMod, listener: (Action, String) -> Unit) {
        val mod = fxMod.mod
        val modSourcePath = game.mocoModsDir().resolve(mod.name)
        mod.files.forEach {
            listener(Action.DEPLOY, it.toString())
            try {
                val contentFile = game.settings.gameModDir.resolve(it)
                contentFile.parent?.let { Files.createDirectories(contentFile.parent) }

                if (game.settings.useHardLinks) {
                    Files.deleteIfExists(contentFile)
                    Files.createLink(contentFile, modSourcePath.resolve(it))
                } else {
                    Files.copy(modSourcePath.resolve(it), contentFile)
                }
            } catch (ex: IOException) {
                println("Link already exists: $it.")
            }
        }
    }

    fun undeployMod(fxMod: FXMod, profile: Profile, listener: (Action, String) -> Unit) {
        val subDirsToDelete = mutableSetOf<Path>()
        fxMod.mod.files.forEach { path ->
            val sourcePath = game.settings.gameModDir.resolve(path)
            listener(Action.UNDEPLOY, path.toString())
            if (path.isRegularFile()) {
                try {
                    path.deleteIfExists()
                    var parent = path.parent
                    while (parent != game.settings.gameModDir) {
                        subDirsToDelete.add(parent)
                        parent = parent.parent
                    }
                } catch (ex: IOException) {
                    ex.printStackTrace()
                }
            }
        }
        subDirsToDelete.sortedDescending().forEach {
            try {
                println(it)
                it.deleteIfExists()
            } catch (ex: IOException) {
                ex.printStackTrace()
            }
        }

        fxMod.deployTimeProperty.value = LocalDateTime.MIN
        profile.setModDeployTime(fxMod.mod, LocalDateTime.MIN)
        profile.save()
    }

    fun deleteMod(game: Game, profile: Profile, mod: Mod, listener: (UpdateGameContentController.Action, String) -> Unit) {
        profile.removeModPlugins(mod)
        profile.writePlugins()
        profile.reorderMods(profile.listModsInProfile())
        profile.save()
        game.mocoModsDir().resolve(mod.name).recursiveDelete(listener)
        modSettingsFile(game, mod.name + ".json").delete()
    }

    fun modLocation(game: Game, mod: Mod) = game.mocoModsDir().resolve(mod.name)

    // TODO: Copy mod content from a folder
//    fun copy(printStream: PrintStream = System.out) {
//        Files.walk(pack).forEach { source ->
//            run {
//                printStream.print(source)
//                Files.copy(source, mocoModDestinationPath.resolve(source.relativeTo(pack)))
//                printStream.println("...done")
//            }
//        }
//    }

    fun modSettingsFile(game: Game, modSettingsFile: String) = game.mocoModsDir().resolve(modSettingsFile).toFile()

    fun delete(game: Game, mod: Mod) {
        modSettingsFile(game, mod.name).delete()
    }
}
