package hu.otilsoft.hu.otilsoft.moco

import java.nio.file.Path
import kotlin.io.path.createDirectories

interface Game {
    val name: String
    val gameRoot: Path
    val gameModSubDir: String
    val mocoDataDir: Path
    val mocoGameDataDir: Path
}


abstract class CommonGame(
    final override val name: String,
    override val gameRoot: Path,
    override val gameModSubDir: String,
    final override val mocoDataDir: Path
) : Game {
    final override val mocoGameDataDir get() = mocoDataDir.resolve(name)

    init {
        mocoGameDataDir.createDirectories()
    }
}
