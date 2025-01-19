package hu.otilsoft.moco.model

import hu.otilsoft.moco.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.io.path.*

open class Mod(
    val game: Game,
    val name: String,
    version: String = "1.0",
    pack: Path = Path.of(""),
    contentRoot: Path = Path.of("")
) {
    private val settingsFile = game.mocoGameModsDir().resolve("$name.json").toFile()
    private val gameTargetPath = Path.of(game.settings.gameModDir)
    val mocoModDestinationPath: Path = game.mocoGameModsDir().resolve(name)

    var settings = ModSettings(name = name, version = version, origin = pack.toString(), root = contentRoot.toString())

    @OptIn(ExperimentalSerializationApi::class)
    fun save() {
        val fos = FileOutputStream(settingsFile)
        AutoCloseable { fos.close() }.use { json.encodeToStream(settings, fos) }
    }

    @OptIn(ExperimentalSerializationApi::class)
    fun load() {
        val fis = FileInputStream(settingsFile)
        AutoCloseable { fis.close() }.use { settings = json.decodeFromStream(FileInputStream(settingsFile)) }
    }

    private fun findMasters() {
        settings.masters.addAll(settings.files.filter { it.endsWith("esm") })
    }

    private fun findArchives() {
        settings.archives.addAll(settings.files.filter { it.endsWith("ba2") })
    }

    private fun findPlugins() {
        settings.plugins.addAll(settings.files.filter { it.endsWith("esp") })
    }

    fun unpack(command: Array<String>, printStream: PrintStream = System.out) {
        mocoModDestinationPath.createDirectories()
        val process = Runtime.getRuntime().exec(command)
        while (process.isAlive) {
            while (true) {
                val line = process.inputReader().readLine() ?: break
                printStream.println(line)
            }
        }
        settings.registrationTime = LocalDateTime.now().toString()
    }

    // TODO: Copy mod content from a folder
    fun copy(printStream: PrintStream = System.out) {
//        Files.walk(pack).forEach { source -> run {
//            printStream.print(source)
//            Files.copy(source, mocoModDestinationPath.resolve(source.relativeTo(pack)))
//            printStream.println("...done")
//        } }
    }

    @OptIn(ExperimentalPathApi::class)
    fun delete() {
        undeploy()
        println(settingsFile.delete())
        mocoModDestinationPath.deleteRecursively()
    }

    fun buildContent() {
        mocoModDestinationPath.toFile().walk().filter { f -> f.isFile }.forEach { f ->
            val modFile = mocoModDestinationPath.relativize(f.toPath())
            settings.files.add(modFile.toString())
        }
        findMasters()
        findPlugins()
        findArchives()
    }

    open fun deploy() {
        settings.files
            .map { Path.of(it) }
            .forEach {
            try {
                val root = Path.of(settings.root)
                val contentFile = gameTargetPath.resolve(root.relativize(it))
                contentFile.parent?.let { Files.createDirectories(contentFile.parent) }

                if (game.settings.useHardLinks) {
                    Files.createLink(
                        gameTargetPath.resolve(root.relativize(it)),
                        mocoModDestinationPath.resolve(it)
                    )
                } else {
                    Files.copy(mocoModDestinationPath.resolve(it), gameTargetPath.resolve(root.relativize(it)))
                }
            } catch (ex: IOException) {
                println("Link already exists: $it.")
            }
        }
        save()
    }

    open fun undeploy() {
        settings.files.forEach {
            val path = gameTargetPath.resolve(Path.of(settings.root).relativize(Path.of(it)))
            path.deleteIfExists()
            deleteTargetDirsRecursively(path)
        }
        save()
    }

    private fun deleteTargetDirsRecursively(path: Path) {
        val parent = path.parent
        if (parent != gameTargetPath) {
            try {
                parent.deleteIfExists()
            } catch (_: IOException) {}
            deleteTargetDirsRecursively(parent)
        }
    }
}
