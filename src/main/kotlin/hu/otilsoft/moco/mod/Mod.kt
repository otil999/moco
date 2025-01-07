package hu.otilsoft.moco.mod

import hu.otilsoft.moco.AbstractJsonSettings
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
    var name: String,
    var version: String = "1.0",
    private var pack: Path = Path.of(""),
    private var contentRoot: Path = Path.of("")
) : AbstractJsonSettings(game.mocoGameModsDir().resolve("$name.json").toFile()) {
    private val gameTargetPath = game.gameModDirProperty.value
    private val archives = mutableListOf<Path>()
    private var content: MutableList<Path> = mutableListOf()

    val conflicts = mutableMapOf<Path, Pair<Mod, Boolean>>()
    val mocoModDestinationPath: Path = game.mocoGameModsDir().resolve(name)
    val masters = mutableListOf<Path>()

    var registrationTime: LocalDateTime = LocalDateTime.MIN
    var deployTime: LocalDateTime = LocalDateTime.MIN

    override fun save() {
        saveSettings(JSONObject()
            .put("name", name)
            .put("origin", pack)
            .put("version", version)
            .put("root", contentRoot.toString())
            .put("files", JSONArray().putAll(content))
            .put("masters", JSONArray().putAll(masters))
            .put("archives", JSONArray().putAll(archives))
            .put("registrationTime", registrationTime.toString())
            .put("deployTime", if (deployTime == LocalDateTime.MIN) "" else deployTime.toString())
        )
    }

    override fun load() {
        val modJson = loadSettings()
        pack = Path.of(modJson.getString("origin"))
        name = modJson.getString("name")
        version = modJson.getString("version")
        content = modJson.getJSONArray("files").toList().map { item -> Path.of(item as String) }.toMutableList()
        contentRoot = Path.of(modJson.getString("root"))
        registrationTime = LocalDateTime.parse(modJson.getString("registrationTime"))
        val rawDeployTime = modJson.getString("deployTime")
        deployTime = if (rawDeployTime.isEmpty()) LocalDateTime.MIN else LocalDateTime.parse(rawDeployTime)
    }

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
        settingsFile.delete()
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
        save()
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
        save()
    }

    fun checkConflicts(mods: List<Mod>) {
        val myIndex = mods.indexOf(this)
        println("CHECKING MOD($myIndex):${this.name}")
        conflicts.clear()
        for (index in mods.indices) {
            if (mods[index] != this) {
                println("WITH($index) ${mods[index].name}")
                mods[index].content
                    .filter { file -> content.contains(file) }
                    .forEach { conflicts[it] = mods[index] to (myIndex > index) }
            }
        }
        conflicts.forEach { println("${it.key}:${it.value.first.name} => ${it.value.second}") }
    }
}
