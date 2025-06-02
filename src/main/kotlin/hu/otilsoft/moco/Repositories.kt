package hu.otilsoft.moco

import hu.otilsoft.moco.SerDeser.Companion.serDeser
import hu.otilsoft.moco.model.Mod
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile


class ModsRepository(mocoModsDir: Path) {
    var availableMods: MutableSet<Mod> = mutableSetOf()

    init {
        val loadedMods = Files
            .walk(mocoModsDir, 1)
            .filter { it.isRegularFile() && it.extension == "moco" }
            .map { serDeser.load<Mod>(it.toFile()) }
            .toList()
        availableMods.addAll(loadedMods)
    }

    fun getModByName(name: String): Mod = availableMods.first { it.name == name }
}
