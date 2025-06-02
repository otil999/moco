package hu.otilsoft.moco

import hu.otilsoft.moco.SerDeser.Companion.serDeser
import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Mod
import java.io.File
import java.nio.file.Path

class ModManager(private val game: Game) {
    fun buildContent(mod: Mod) {
        val location = location(mod)
        mod.files.clear()
        mod.files.addAll(location
            .toFile()
            .walk()
            .filter { it.isFile }
            .map { location.relativize(it.toPath()) }
            .toList()
        )
        serDeser.save(settingsFile(mod.name), mod)
    }

    fun location(mod: Mod): Path = game.mocoModsDir().resolve(mod.name)

    fun settingsFile(modName: String): File = game.mocoModsDir().resolve("$modName.moco").toFile()
}
