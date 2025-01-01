package hu.otilsoft.moco.mod

import hu.otilsoft.moco.game.Game
import org.json.JSONArray
import org.json.JSONObject
import java.io.FileWriter
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.deleteRecursively

class Mod(
    private val game: Game,
    private val pack: Path,
    var name: String,
    var version: String,
    private val content: MutableList<Path> = mutableListOf(),
    private val contentRoot: Path
) {
    private val metadataFile = game.mocoGameModsDir.resolve("$name.json")
    private val gameTargetPath = game.gameRoot.resolve(game.gameModSubDir)
    val mocoModDestinationPath = game.mocoGameModsDir.resolve(name)
    val archives = mutableListOf<Path>()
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
                println("KUTYA=" + line)
                printStream.println(line)
            }
        }
        Thread.sleep(5000)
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
        val w = FileWriter(metadataFile.toFile())
        AutoCloseable { w.close() }.use { w.append(metaJson.toString(2)) }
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
    }

    fun undeploy() {
        content.forEach {
            var target = gameTargetPath
            if (contentRoot.toString().isNotEmpty()) {
                target = target.resolve(it.relativize(contentRoot))
            }
            gameTargetPath.resolve(target.resolve(it)).deleteIfExists()
        }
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
//    fun checkConflicts(profileMods: List<ProfileMod>): Map<Path, ProfileMod> {
//        val conflictingProfileMods = mutableMapOf<Path, ProfileMod>()
//        val conflictingMods = mod.checkConflicts(profileMods.map { it.mod })
//        conflictingMods.forEach { (path, mod) -> conflictingProfileMods[path] = findProfileModForMod(profileMods, mod) }
//        return conflictingProfileMods
//    }
}

//fun loadMods(game: Game): List<Mod> {
//    val mods = mutableListOf<Mod>()
//
//    Files.walkFileTree(game.mocoGameModsDir, object : SimpleFileVisitor<Path>() {
//        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
//            mods.add(createModByMetaData(game, file))
//            return FileVisitResult.CONTINUE
//        }
//
//        override fun preVisitDirectory(dir: Path?, attrs: BasicFileAttributes?): FileVisitResult {
//            return if (dir == game.mocoGameModsDir) FileVisitResult.CONTINUE else FileVisitResult.SKIP_SUBTREE
//        }
//    })
//
//    return mods
//}

fun loadMod(game: Game, file: Path): Mod {
    val metadata = JSONObject(Files.readString(file))
    return Mod(
        game,
        Path.of(metadata.getString("origin")),
        metadata.getString("name"),
        metadata.getString("version"),
        metadata.getJSONArray("files").toList().map { item -> Path.of(item as String) }.toMutableList(),
        Path.of(metadata.getString("root"))
    )
}

//private fun findProfileModForMod(profileMods: List<ProfileMod>, mod: Mod) = profileMods.first { it.modName == mod.name }
