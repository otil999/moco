package hu.otilsoft.moco.mod

import hu.otilsoft.moco.AbstractJsonSettings
import hu.otilsoft.moco.Game
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleObjectProperty
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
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
    var contentRoot: Path = Path.of("")
) : AbstractJsonSettings(game.mocoGameModsDir().resolve("$name.json").toFile()) {
    private val gameTargetPath = game.gameModDirProperty.value
    private val archives = mutableListOf<Path>()

    var content: MutableList<Path> = mutableListOf()
    val winningConflicts = mutableMapOf<Path, MutableSet<Mod>>()
    val losingConflicts = mutableMapOf<Path, MutableSet<Mod>>()
    val noConflicts = mutableSetOf<Path>()
    val mocoModDestinationPath: Path = game.mocoGameModsDir().resolve(name)
    val masters = mutableListOf<Path>()
    var deployTime = LocalDateTime.MIN
    var registrationTime: LocalDateTime = LocalDateTime.MIN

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

        findMasters()
        findArchives()
    }

    private fun findMasters() {
        masters.addAll(content.filter { it.toString().endsWith("esm") })
    }

    private fun findArchives() {
        archives.addAll(content.filter { it.toString().endsWith("ba2") })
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
            try {
                Files.createLink(
                    gameTargetPath.resolve(contentRoot.relativize(it)),
                    mocoModDestinationPath.resolve(it)
                )
            } catch (ex: IOException) {
                println("Link already exists: $it.")
            }
        }
        save()
    }

    fun undeploy() {
        content.forEach {
            gameTargetPath
                .resolve(contentRoot.relativize(it))
                .deleteIfExists()
        }
        save()
    }

    fun checkConflicts(mods: List<Mod>) {
        val myIndex = mods.indexOf(this)
        noConflicts.clear()
        winningConflicts.clear()
        losingConflicts.clear()
        for (index in mods.indices) {
            if (mods[index] != this) {
                val mod = mods[index]
                for (file in mod.content) {
                    if (content.contains(file)) {
                        if (myIndex > index) {
                            if (winningConflicts[file] == null) {
                                winningConflicts[file] = mutableSetOf()
                            }
                            winningConflicts[file]!!.add(mod)
                        } else {
                            if (losingConflicts[file] == null) {
                                losingConflicts[file] = mutableSetOf()
                            }
                            losingConflicts[file]!!.add(mod)
                        }
                    } else {
                        noConflicts.add(file)
                    }
                }
            }
        }
    }
}


class FXMod(val mod: Mod) {
    val deployedProperty = SimpleBooleanProperty(false)
    val deployTimeProperty = SimpleObjectProperty(LocalDateTime.MIN).apply { addListener { obs, old, new -> deployedProperty.value = new != LocalDateTime.MIN; mod.deployTime = new } }

    fun deploy() {
        deployTimeProperty.value = LocalDateTime.now()
        mod.deploy()
    }

    fun undeploy() {
        deployTimeProperty.value = LocalDateTime.MIN
    }
}
