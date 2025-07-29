package hu.otilsoft.moco

import hu.otilsoft.moco.SerDeser.Companion.serDeser
import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Mod
import hu.otilsoft.moco.view.OperationTask
import javafx.application.Platform
import java.io.File
import java.nio.file.Path


fun loadAllGameMods(game: Game): List<Mod> =
    game.modNames.map { serDeser.load<Mod>(game.mocoModsDir().resolve("$it.moco").toFile()) }

fun buildModContent(game: Game, mod: Mod) {
    val location = game.mocoModsDir().resolve(mod.name)
    mod.files.clear()
    mod.files.addAll(location
        .toFile()
        .walk()
        .filter { it.isFile }
        .map { location.relativize(it.toPath()) }
        .toList()
    )
    saveModSettings(game, mod)
}

fun getModLocation(game: Game, mod: Mod): Path = game.mocoModsDir().resolve(mod.name)

fun getModSettingsFile(game: Game, mod: Mod): File = game.mocoModsDir().resolve("${mod.name}.moco").toFile()

fun relocateModContent(game: Game, oldName: String, newName: String) {
    if (newName != oldName) {
        val gameMocoModsDir = game.mocoModsDir()
        gameMocoModsDir.resolve(oldName).toFile().renameTo(gameMocoModsDir.resolve(newName).toFile())
    }
}

fun deleteModSettings(game: Game, mod: Mod) {
    getModSettingsFile(game, mod).delete()
}

fun saveModSettings(game: Game, mod: Mod) {
    serDeser.save(getModSettingsFile(game, mod), mod)
}

fun externalLink(game: Game, mod: Mod) =
    if (Mod.ExternalSource.NEXUS.name == mod.externalSource)
        "https://www.nexusmods.com/${game.name}/mods/${mod.externalId}"
    else
        ""

fun findModByPluginName(pluginName: String, mods: List<Mod>): Mod? = mods.findLast { it.listPluginNames().contains(pluginName) }


abstract class AbstractModTask : OperationTask<Any>() {
    var counter = 0

    override fun failed() {
        this.exception.printStackTrace()
    }

    override fun succeeded() {
        Platform.runLater {
            progressBar.progress = 1.0
            stage.close()
        }
    }
}


class DeployModTask(private val game: Game, private val mod: Mod) : AbstractModTask() {
    override fun call(): Any {
        game.deployMod(mod) { file -> Platform.runLater {
            labelOperation.text = "${resources.getString("LABEL.OPERATION")}: ${mod.name}"
            labelTask.text = "${resources.getString("LABEL.TASK")}: $file"
            progressBar.progress = counter++.toDouble() / mod.files.size
        } }
        return Any()
    }
}

class UndeployModTask(private val game: Game, private val mod: Mod) : AbstractModTask() {
    override fun call(): Any {
        game.undeployMod(mod) { file -> Platform.runLater {
            labelOperation.text = "${resources.getString("LABEL.OPERATION")}: ${mod.name}"
            labelTask.text = "${resources.getString("LABEL.TASK")}: $file"
            progressBar.progress = counter++.toDouble() / mod.files.size
        } }
        return Any()
    }
}

class UninstallModTask(private val game: Game, private val mod: Mod) : AbstractModTask() {
    override fun call(): Any {
        game.deleteMod(mod) { file -> Platform.runLater {
            labelOperation.text = "${resources.getString("LABEL.OPERATION")}: ${mod.name}"
            labelTask.text = "${resources.getString("LABEL.TASK")}: $file"
            progressBar.progress = counter++.toDouble() / mod.files.size
        } }
        return Any()
    }
}

class DeployConflictResolverTask(private val game: Game, private val files: Map<Path, Mod>): AbstractModTask() {
    override fun call(): Any {
        files
            .forEach { (file, mod) ->
                game.deployModFiles(mod, listOf(file)) { deployFile ->
                    Platform.runLater {
                        labelOperation.text = "${resources.getString("LABEL.OPERATION")}: ${mod.name}"
                        labelTask.text = "${resources.getString("LABEL.TASK")}: $deployFile"
                        progressBar.progress = 1.0
                    }
                }
            }
        return Any()
    }
}
