package hu.otilsoft.moco

import hu.otilsoft.moco.model.*
import hu.otilsoft.moco.SerDeser.Companion.serDeser
import hu.otilsoft.moco.view.UpdateGameContentController.Action
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.deleteIfExists
import kotlin.io.path.isRegularFile


class ContentManager(val game: Game) {
    fun modLocation(mod: Mod): Path = game.mocoModsDir().resolve(mod.name)

    fun relocateModContent(oldName: String, newName: String) =
        game.mocoModsDir().resolve(oldName).toFile().renameTo(game.mocoModsDir().resolve(newName).toFile())

    fun deployMod(mod: Mod, listener: (Action, String) -> Unit) {
        val modSourcePath = game.mocoModsDir().resolve(mod.name)
        mod.files.forEach {
            listener(Action.DEPLOY, it.toString())
            try {
                val contentFile = game.gameModDir.resolve(it)
                contentFile.parent?.let { Files.createDirectories(contentFile.parent) }

                if (game.useHardLinks) {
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

    fun undeployMod(mod: Mod, listener: (Action, String) -> Unit) {
        val subDirsToDelete = mutableSetOf<Path>()
        mod.files.forEach { path ->
            println(path)
            val sourcePath = game.gameModDir.resolve(path)
            listener(Action.UNDEPLOY, path.toString())
            if (sourcePath.isRegularFile()) {
                try {
                    sourcePath.deleteIfExists()
                    var parent = sourcePath.parent
                    while (parent != game.gameModDir) {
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
                it.deleteIfExists()
            } catch (ex: IOException) {
                ex.printStackTrace()
            }
        }
    }

    fun deleteMod(mod: Mod, listener: (Action, String) -> Unit) {
        undeployMod(mod, listener)
        game.mocoModsDir().resolve(mod.name).recursiveDelete(listener)
    }

    fun buildModContent(mod: Mod) {
        val location = modLocation(mod)
        mod.files.clear()
        mod.files.addAll(location
            .toFile()
            .walk()
            .filter { it.isFile }
            .map { location.relativize(it.toPath()) }
            .toList()
        )
        serDeser.save(game.modSettingsFile(mod.name), mod)
    }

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
}
