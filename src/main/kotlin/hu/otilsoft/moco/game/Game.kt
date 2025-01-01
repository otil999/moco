package hu.otilsoft.moco.game

import java.nio.file.Path
import kotlin.io.path.createDirectories

interface Game {
    val name: String
    val gameRoot: Path
    val gameModSubDir: String
    val mocoDataDir: Path
    val mocoGameModsDir: Path
    val mocoGameProfilesDir: Path
}


abstract class CommonGame(
    final override val name: String,
    override val gameRoot: Path,
    override val gameModSubDir: String,
    final override val mocoDataDir: Path
) : Game {
    final override val mocoGameModsDir get() = mocoDataDir.resolve(name).resolve("mods")
    final override val mocoGameProfilesDir get() = mocoDataDir.resolve(name).resolve("profiles")

    init {
        mocoGameModsDir.createDirectories()
        mocoGameProfilesDir.createDirectories()
    }
}
