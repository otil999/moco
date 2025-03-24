package hu.otilsoft.moco

import hu.otilsoft.moco.model.Game
import java.io.BufferedWriter
import java.io.FileWriter
import kotlin.io.path.extension
import kotlin.io.path.walk

class ArchiveInvalidator(private val game: Game) {
    fun invalidateArchives() {
        val invalidationFile = game.gameDir.resolve("ArchiveInvalidation.txt")
        val startDir = game.gameModDir.resolve("textures")
        val bw = BufferedWriter(FileWriter(invalidationFile.toFile()))
        AutoCloseable {
            bw.close()
        }.use {
            startDir
                .walk()
                .filter { it.extension == "dds" }
                .map { startDir.parent.relativize(it).toString().replace("\\", "/").lowercase() }
                .forEach { bw.append("$it\r\n") }
        }
    }
}
