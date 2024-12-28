package hu.otilsoft.hu.otilsoft.moco

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.FileWriter
import java.io.OutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.io.PipedReader
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Path
import kotlin.io.path.createDirectories

class Mod(private val game: Game, private val pack: Path, private val name: String, private val version: String) {
    private val mocoModDestinationPath = game.mocoGameDataDir.resolve(name)
    private val gameTargetPath = game.gameRoot.resolve(game.gameModSubDir)
    private val content = mutableListOf<Path>()
    private val archives = mutableListOf<Path>()
    private val masters = mutableListOf<Path>()
    private var index: Int = 0

    fun unpack(printStream: PrintStream = System.out) {
        mocoModDestinationPath.createDirectories()
        val process = Runtime.getRuntime().exec(
            arrayOf("e:\\Applications\\UnRar.exe", "x", "-r", "-y", "-ep4Data", pack.toString(), mocoModDestinationPath.toString())
        )
        while (process.isAlive) {
            printStream.println(process.inputReader().readLine())
        }
    }

    fun buildContent(idx: Int) {
        index = idx
        mocoModDestinationPath.toFile().walk().filter { f -> f.isFile }.forEach { f ->
            val modFile = mocoModDestinationPath.relativize(f.toPath())
            content.add(modFile)
            if (f.extension == "esm") {
                masters.add(modFile)
            } else if (f.extension == "ba2") {
                archives.add(modFile)
            }
        }
    }

    fun createMetaData() {
        val metaJson = JSONObject()
            .put("index", index)
            .put("version", version)
            .put("files", JSONArray().putAll(content))
            .put("masters", JSONArray().putAll(masters))
            .put("archives", JSONArray().putAll(archives))
        val w = FileWriter(game.mocoGameDataDir.resolve("$name.json").toString())
        AutoCloseable { w.close() }.use { w.append(metaJson.toString(2)) }
    }

//    fun deploy() {
//        content.forEach {
//            file -> try {
//                Files.createLink(gameTargetPath.resolve(file), mocoModDestinationPath.resolve(file))
//            } catch (_: FileAlreadyExistsException) {
//                println("Link already exists: $file.")
//            }
//        }
//        masters.forEach { master -> LoadOrderManager.installPlugin(master.toString()) }
//    }
//
//    fun undeploy() {
//        content.forEach { file -> Files.delete(gameTargetPath.resolve(file)) }
//        masters.forEach { master -> LoadOrderManager.removePlugin(master.toString()) }
//    }
//
//    fun enable() {
//        LoadOrderManager.enablePlugin(name)
//    }
//
//    fun disable() {
//        LoadOrderManager.disablePlugin(name)
//    }
}
