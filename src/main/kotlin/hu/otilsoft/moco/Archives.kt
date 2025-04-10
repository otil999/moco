package hu.otilsoft.moco

import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.io.PrintStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.absolute
import kotlin.io.path.createDirectories
import kotlin.io.path.extension
import kotlin.io.path.isDirectory


interface PackageExtractor {
    val pack: Path

    fun extract(destDir: Path, includes: Set<Path>, packageRoot: Path, printStream: PrintStream = System.out)
    fun getContent(): List<Path>
}


abstract class AbstractPackageExtractor : PackageExtractor {
    abstract val encoding: Charset
    abstract var listCliCommand: Array<String>
    protected var tempIncludesFile: File? = null

    override fun getContent(): List<Path> {
        val process = ProcessBuilder(*listCliCommand).start()
        val output = process.inputReader(encoding).readLines()
        output.forEach { println(it) }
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

    override fun extract(destDir: Path, includes: Set<Path>, packageRoot: Path, printStream: PrintStream) {
        val process = Runtime.getRuntime().exec(getExtractCliCommand(destDir, includes))
        while (process.isAlive) {
            while (true) {
                val line = process.inputReader().readLine() ?: break
                printStream.println(line)
            }
        }
        process.waitFor()

        tempIncludesFile?.delete()

        if (packageRoot != defaultPath) {
            val subdirInExtracted = destDir.resolve(packageRoot)
            move(subdirInExtracted, subdirInExtracted, destDir)
            subdirInExtracted.recursiveDelete { _, _ -> ; }
        }
    }

    private fun move(packageRoot: Path, source: Path, destination: Path) {
        if (source.isDirectory()) {
            source.toFile().listFiles()?.forEach {
                move(packageRoot, it.toPath(), destination)
            }
        } else {
            val destFile = destination.resolve(packageRoot.relativize(source))
            destFile.parent.createDirectories()
            Files.move(source, destination.resolve(packageRoot.relativize(source)), StandardCopyOption.REPLACE_EXISTING)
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
        return arrayOf(archiver, "x", "-r", "-y", "-op${destDir}", "-scu", pack.toString(), "@${tempIncludesFile}")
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
        return arrayOf(archiver, "x", "-y", "-mmt1", "-bb3", "-bse1", "-bso1", "-bsp1", "-scsUTF-8", "-o${destDir}", "-i@${tempIncludesFile}", pack.toString())
    }
}

fun createPackageExtractor(pack: Path): PackageExtractor =
    when (pack.extension) {
        "rar" -> UnRar(pack)
        "zip" -> SevenZip(pack)
        "7z" -> SevenZip(pack)
        else -> throw IllegalStateException("Unsupported file format.")
    }
