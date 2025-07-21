package hu.otilsoft.moco

import hu.otilsoft.moco.view.OperationTask
import javafx.application.Platform
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.*


interface PackageExtractor {
    val pack: Path
    val encoding: Charset

    fun extract(destDir: Path, includes: Set<Path>, packageRoot: Path, listener: (String) -> Unit)
    fun getContent(): List<Path>
    fun isExtracted(line: String): Boolean
}


abstract class AbstractPackageExtractor : PackageExtractor {
    abstract var listCliCommand: Array<String>
    protected var tempIncludesFile: File? = null

    override fun getContent(): List<Path> {
        val process = ProcessBuilder(*listCliCommand).start()
        val output = process.inputReader(encoding).readLines()
        process.waitFor()
        return parseContentOutput(output)
    }

    protected abstract fun parseContentOutput(lines: List<String>): List<Path>

    protected fun createTempIncludeFile(includes: Set<Path>) {
        val tempFile = Files.createTempFile("moco", "includes").absolute().toFile()
        val fw = OutputStreamWriter(FileOutputStream(tempFile), encoding)
        AutoCloseable {
            fw.close()
        }.use {
            fw.append()
            includes.forEach { fw.appendLine(it.toString()) }
        }
        this.tempIncludesFile = tempFile
    }

    override fun extract(destDir: Path, includes: Set<Path>, packageRoot: Path, listener: (String) -> Unit) {
        val process = Runtime.getRuntime().exec(getExtractCliCommand(destDir, includes))
        while (process.isAlive) {
            while (true) {
                val line = process.inputReader(encoding).readLine() ?: break
                listener(line)
            }
        }
        process.waitFor()

        tempIncludesFile?.delete()

        val extractedTempDir = destDir.parent.resolve("${destDir.name}.mocotemp")
        val source = if (packageRoot != defaultPath) extractedTempDir.resolve(packageRoot) else extractedTempDir
        move(source, destDir)
        extractedTempDir.recursiveDelete { _ -> ; }
    }

    private fun move(source: Path, destination: Path) {
        if (source.isDirectory()) {
            source.toFile().listFiles()?.forEach {
                move(it.toPath(), destination.resolve(it.name))
            }
        } else {
            destination.parent.createDirectories()
            println("$source => $destination")
            Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    protected abstract fun getExtractCliCommand(destDir: Path, includes: Set<Path>): Array<String>
}


class UnRar(override val pack: Path) : AbstractPackageExtractor() {
    override val encoding = StandardCharsets.UTF_16LE
    private val fileRegexp = Regex("^\\s*(.{7})\\s*(\\d*)\\s*(\\d{4}-\\d{2}-\\d{2}\\s\\d{2}:\\d{2})\\s*(.*)$")
    private val archiver = Path.of(System.getProperty("user.dir"), "UnRAR.exe").toString()
    override var listCliCommand = arrayOf(archiver, "l", "-scu", pack.toString())

    override fun parseContentOutput(lines: List<String>): List<Path> {
        val contentLines = mutableListOf<String>()
        var startBlock = false
        for (line in lines) {
            if (line.startsWith("---")) {
                startBlock = !startBlock
            } else if (startBlock) {
                contentLines.add(line)
            }
        }
        return contentLines
            .filter { fileRegexp.matches(it) }
            .mapNotNull { fileRegexp.matchEntire(it) }
            .filter { it.groups[1]?.value?.indexOf('D') == -1 }
            .map { Path.of(it.groups[4]?.value ?: "") }
    }

    override fun getExtractCliCommand(destDir: Path, includes: Set<Path>): Array<String> {
        createTempIncludeFile(includes)
        return arrayOf(
            archiver,
            "x",
            "-r",
            "-y",
            "-op${destDir}.mocotemp",
            "-scu",
            pack.toString(),
            "@${tempIncludesFile}"
        )
    }

    override fun isExtracted(line: String) =
        if (line.isNotEmpty()) {
            val trimmed = line.trim()
            trimmed.endsWith("OK") && trimmed.startsWith("Extracting")
        } else {
            false
        }
}


class SevenZip(override val pack: Path) : AbstractPackageExtractor() {
    override val encoding = StandardCharsets.UTF_8
    private val archiver = Path.of(System.getProperty("user.dir"), "7za.exe").toString()
    private val pathPrefix = "Path = "
    override var listCliCommand = arrayOf(archiver, "l", "-ba", "-slt", "-sccUTF-8", pack.toString())

    override fun parseContentOutput(lines: List<String>): List<Path> {
        val contentLines = mutableListOf<String>()
        for (line in lines) {
            if (line.startsWith(pathPrefix)) {
                contentLines.add(line.split(pathPrefix)[1])
            }
        }
        return contentLines.map { Path.of(it) }
    }

    override fun getExtractCliCommand(destDir: Path, includes: Set<Path>): Array<String> {
        createTempIncludeFile(includes)
        return arrayOf(archiver, "x", "-y", "-mmt1", "-bb3", "-bse1", "-bso1", "-bsp1", "-scsUTF-8", "-o${destDir}.mocotemp", "-i@${tempIncludesFile}", pack.toString())
    }

    override fun isExtracted(line: String) = true
}

fun createPackageExtractor(pack: Path): PackageExtractor =
    when (pack.extension) {
        "rar" -> UnRar(pack)
        "zip" -> SevenZip(pack)
        "7z" -> SevenZip(pack)
        else -> throw IllegalStateException("Unsupported file format.")
    }


class UnpackTask(
    private val archive: Path,
    private val destDir: Path,
    private val includes: Set<Path>,
    private val packageRoot: Path
) : OperationTask<Any>() {
    override fun call(): Any {
        Platform.runLater { labelOperation.text = "${resources.getString("LABEL.OPERATION")}: ${archive.name}" }

        var cnt = 0.0
        val packageExtractor = createPackageExtractor(archive)
        packageExtractor.extract(destDir, includes, packageRoot) {
            line -> if (packageExtractor.isExtracted(line)) {
                Platform.runLater {
                    labelTask.text = "${resources.getString("LABEL.TASK")}: $line"
                    progressBar.progress = cnt++ / includes.size
                }
            }
        }
        return Any()
    }

    override fun succeeded() {
        Platform.runLater {
            progressBar.progress = 1.0
            stage.close()
        }
    }
}
