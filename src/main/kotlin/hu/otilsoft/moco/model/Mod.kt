package hu.otilsoft.moco.model

import hu.otilsoft.moco.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import org.json.JSONArray
import org.json.JSONObject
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
    name: String,
    version: String = "1.0",
    private var pack: Path = Path.of(""),
    var contentRoot: Path = Path.of("")
) : AbstractJsonSettings(game.mocoGameModsDir().resolve("$name.json").toFile()) {
    private val gameTargetPath = Path.of(game.settings.gameModDir)
    val mocoModDestinationPath: Path = game.mocoGameModsDir().resolve(name)
//    private val archives = mutableListOf<Path>()

    var settings = ModSettings(name = name, version = version)

//    var content: MutableList<Path> = mutableListOf()
//    val masters = mutableListOf<Path>()
//    var deployTime: LocalDateTime = LocalDateTime.MIN
//    var registrationTime: LocalDateTime = LocalDateTime.MIN

    @OptIn(ExperimentalSerializationApi::class)
    override fun save() {
        json.encodeToStream(settings, FileOutputStream(settingsFile))
//        saveSettings(JSONObject()
//            .put("name", name)
//            .put("origin", pack)
//            .put("version", version)
//            .put("root", contentRoot.toString())
//            .put("files", JSONArray().putAll(content))
//            .put("masters", JSONArray().putAll(masters))
//            .put("archives", JSONArray().putAll(archives))
//            .put("registrationTime", registrationTime.toString())
//            .put("deployTime", if (deployTime == LocalDateTime.MIN) "" else deployTime.toString())
//        )
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun load() {
        settings = json.decodeFromStream(FileInputStream(settingsFile))
//        val modJson = loadSettings()
//        pack = Path.of(modJson.getString("origin"))
//        name = modJson.getString("name")
//        version = modJson.getString("version")
//        content = modJson.getJSONArray("files").toList().map { item -> Path.of(item as String) }.toMutableList()
//        contentRoot = Path.of(modJson.getString("root"))
//        registrationTime = LocalDateTime.parse(modJson.getString("registrationTime"))
//        val rawDeployTime = modJson.getString("deployTime")
//        deployTime = if (rawDeployTime.isEmpty()) LocalDateTime.MIN else LocalDateTime.parse(rawDeployTime)
    }

    private fun findMasters() {
        settings.masters.addAll(settings.files.filter { it.endsWith("esm") })
    }

    private fun findArchives() {
        settings.archives.addAll(settings.files.filter { it.endsWith("ba2") })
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
        Files.walk(pack).forEach { source -> run {
            printStream.print(source)
            Files.copy(source, mocoModDestinationPath.resolve(source.relativeTo(pack)))
            printStream.println("...done")
        } }
    }

    @OptIn(ExperimentalPathApi::class)
    fun delete() {
        undeploy()
        settingsFile.delete()
        mocoModDestinationPath.deleteRecursively()
    }

    fun buildContent() {
        mocoModDestinationPath.toFile().walk().filter { f -> f.isFile }.forEach { f ->
            val modFile = mocoModDestinationPath.relativize(f.toPath())
            settings.files.add(modFile.toString())
        }
        findMasters()
        findArchives()
    }

    open fun deploy() {
        settings.files
            .map { Path.of(it) }
            .forEach {
            try {
                val contentFile = gameTargetPath.resolve(contentRoot.relativize(it))
                contentFile.parent?.let { Files.createDirectories(contentFile.parent) }

                if (game.settings.useHardLinks) {
                    Files.createLink(
                        gameTargetPath.resolve(contentRoot.relativize(it)),
                        mocoModDestinationPath.resolve(it)
                    )
                } else {
                    Files.copy(mocoModDestinationPath.resolve(it), gameTargetPath.resolve(contentRoot.relativize(it)))
                }
            } catch (ex: IOException) {
                println("Link already exists: $it.")
            }
        }
        save()
    }

    open fun undeploy() {
        settings.files.forEach {
            val path = gameTargetPath.resolve(contentRoot.relativize(Path.of(it)))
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
