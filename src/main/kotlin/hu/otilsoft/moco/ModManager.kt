package hu.otilsoft.moco

import hu.otilsoft.moco.SerDeser.Companion.serDeser
import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Mod
import java.io.File
import java.nio.file.Path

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
    val gameMocoModsDir = game.mocoModsDir()
    gameMocoModsDir.resolve(oldName).toFile().renameTo(gameMocoModsDir.resolve(newName).toFile())
}

fun deleteModSettings(game: Game, mod: Mod) {
    getModSettingsFile(game, mod).delete()
}

fun saveModSettings(game: Game, mod: Mod) {
    serDeser.save(getModSettingsFile(game, mod), mod)
}
