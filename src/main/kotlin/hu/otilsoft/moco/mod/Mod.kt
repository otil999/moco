package hu.otilsoft.moco.mod

import hu.otilsoft.moco.Game
import org.json.JSONArray
import org.json.JSONObject
import java.io.FileWriter
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.deleteRecursively

class Mod(
    game: Game,
    private val pack: Path,
    var name: String,
    var version: String,
    private val content: MutableList<Path> = mutableListOf(),
    private val contentRoot: Path,
    var registrationTime: LocalDateTime = LocalDateTime.MIN,
    var deployTime: LocalDateTime = LocalDateTime.MIN
) {
    private val metadataFile = game.settings.mocoGameModsDir().resolve("$name.json")
    private val gameTargetPath = game.settings.gameModDirProperty.value
    private val archives = mutableListOf<Path>()

    val mocoModDestinationPath: Path = game.settings.mocoGameModsDir().resolve(name)
    val masters = mutableListOf<Path>()

    private fun findMasters() {
        masters.addAll(content.filter { it.toString().endsWith("esm") })
    }

    private fun findArchives() {
        archives.addAll(content.filter { it.toString().endsWith("ba2") })
    }

    init {
        findMasters()
        findArchives()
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
        registrationTime = LocalDateTime.now()
        Thread.sleep(2500)
    }

//    fun copy(printStream: PrintStream = System.out) {
//        Files.walk(pack).forEach { source -> run {
//            printStream.print(source)
//            Files.copy(source, mocoModDestinationPath.resolve(source.relativeTo(pack)))
//            printStream.println("...done")
//        } }
//    }

    @OptIn(ExperimentalPathApi::class)
    fun delete() {
        undeploy()
        metadataFile.deleteIfExists()
        mocoModDestinationPath.deleteRecursively()
    }

    fun buildContent() {
        mocoModDestinationPath.toFile().walk().filter { f -> f.isFile }.forEach { f ->
            val modFile = mocoModDestinationPath.relativize(f.toPath())
            content.add(modFile)
        }
        findMasters()
        findArchives()
    }

    fun createMetaData() {
        val metaJson = JSONObject()
            .put("name", name)
            .put("origin", pack)
            .put("version", version)
            .put("root", contentRoot.toString())
            .put("files", JSONArray().putAll(content))
            .put("masters", JSONArray().putAll(masters))
            .put("archives", JSONArray().putAll(archives))
            .put("registrationTime", registrationTime.toString())
            .put("deployTime", if (deployTime == LocalDateTime.MIN) "" else deployTime.toString())
        val w = FileWriter(metadataFile.toFile())
        AutoCloseable { w.close() }.use { metaJson.write(w, 2, 0) }
    }

    fun deploy() {
        content.forEach {
            var target = gameTargetPath
            if (contentRoot.toString().isNotEmpty()) {
                target = target.resolve(it.relativize(contentRoot))
            }
            try {
                Files.createLink(target.resolve(it), mocoModDestinationPath.resolve(it))
            } catch (_: FileAlreadyExistsException) {
                println("Link already exists: $it.")
            }
        }
        deployTime = LocalDateTime.now()
        createMetaData()
    }

    fun undeploy() {
        content.forEach {
            var target = gameTargetPath
            if (contentRoot.toString().isNotEmpty()) {
                target = target.resolve(it.relativize(contentRoot))
            }
            gameTargetPath.resolve(target.resolve(it)).deleteIfExists()
        }
        deployTime = LocalDateTime.MIN
        createMetaData()
    }

    fun checkConflicts(mods: List<Mod>) : Map<Path, Mod> {
        val conflictingMods = mutableMapOf<Path, Mod>()
        for (mod in mods) {
            if (mod != this) {
                mod.content
                    .filter { file -> content.contains(file) }
                    .forEach { conflictingMods[it] = mod }
            }
        }
        return conflictingMods
    }
}
