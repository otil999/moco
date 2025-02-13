package hu.otilsoft.moco

import java.io.*
import java.nio.file.CopyOption
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import javax.print.attribute.standard.Destination
import kotlin.io.path.*


interface PackageExtractor {
    val pack: Path

    fun extract(destDir: Path, excludes: Set<Path>, packageRoot: Path, printStream: PrintStream = System.out)
    fun getContent(): List<Path>
}


abstract class AbstractPackageExtractor : PackageExtractor {
    abstract var listCliCommand: Array<String>
    protected var tempFile: File? = null

    override fun getContent(): List<Path> {
        val process = Runtime.getRuntime().exec(listCliCommand)
        process.waitFor()
        return parseContentOutput(process.inputStream.bufferedReader().readLines())
    }

    protected abstract fun parseContentOutput(lines: List<String>): List<Path>

    protected fun createTempExcludeFile(excludes: Set<Path>) {
        val tempFile = Files.createTempFile("moco", "excludes").absolute().toFile()
        val fw = BufferedWriter(FileWriter(tempFile))
        AutoCloseable { fw.close() }.use { excludes.forEach { fw.appendLine(it.toString()) } }
        this.tempFile = tempFile
    }

    @OptIn(ExperimentalPathApi::class)
    override fun extract(destDir: Path, excludes: Set<Path>, packageRoot: Path, printStream: PrintStream) {
        val process = Runtime.getRuntime().exec(getExtractCliCommand(destDir, excludes))
        while (process.isAlive) {
            while (true) {
                val line = process.inputReader().readLine() ?: break
                printStream.println(line)
            }
        }
        tempFile?.delete()

        if (packageRoot != Path.of("")) {
            val subdirInExtracted = destDir.resolve(packageRoot)
            move(packageRoot, subdirInExtracted, destDir)
            subdirInExtracted.deleteRecursively()
        }
    }

    private fun move(packageRoot: Path, source: Path, destination: Path) {
        if (source.isDirectory()) {
            source.toFile().listFiles()?.forEach {
                val relativeToPackageRoot = packageRoot.relativize(destination.relativize(it.toPath()))
                val relativeToDestination = destination.resolve(relativeToPackageRoot)
                move(packageRoot, it.toPath(), relativeToDestination)
            }
        } else {
            println("$source => $destination")
            Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    protected abstract fun getExtractCliCommand(destDir: Path, excludes: Set<Path>): Array<String>
}


class UnRar(override val pack: Path) : AbstractPackageExtractor() {
    private val fileRegexp = Regex("^\\s*(.{7})\\s*(\\d*)\\s*(\\d{4}-\\d{2}-\\d{2}\\s\\d{2}:\\d{2})\\s*(.*)$")
    private val archiver = "e:\\Applications\\UnRAR.exe"
    override var listCliCommand = arrayOf(archiver, "l", pack.toString())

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

    override fun getExtractCliCommand(destDir: Path, excludes: Set<Path>): Array<String> {
        createTempExcludeFile(excludes)
        return arrayOf(archiver, "x", "-r", "-y", "-op${destDir}", "-x@${tempFile}", pack.toString())
    }
}


class SevenZip(override val pack: Path) : AbstractPackageExtractor() {
//    private val archiver = Path.of(System.getenv("USERPROFILE")).resolve("7za.exe").toString()
//    private val archiver = Path.of("d:\\7za.exe").toString()
    private val archiver = "e:\\Applications\\7za.exe"
    private val packageFileRegexp = Regex("^(\\d{4}-\\d{2}-\\d{2}\\s\\d{2}:\\d{2}:\\d{2})\\s(.{5})\\s*(\\d*)\\s*(\\d*)\\s*(.*)$")
    override var listCliCommand = arrayOf(archiver, "l", pack.toString())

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
            .filter { packageFileRegexp.matches(it) }
            .mapNotNull { packageFileRegexp.matchEntire(it) }
            .map { Path.of(it.groups[5]?.value ?: "") }
    }

    override fun getExtractCliCommand(destDir: Path, excludes: Set<Path>): Array<String> {
        createTempExcludeFile(excludes)
        return arrayOf(archiver, "x", "-y", "-mmt1", "-bb3", "-bse1", "-bso1", "-bsp0", "-o${destDir}", "-x@${tempFile}", pack.toString())
    }
}

fun createPackageExtractor(pack: Path): PackageExtractor =
    when (pack.extension) {
        "rar" -> UnRar(pack)
        "zip" -> SevenZip(pack)
        "7z" -> SevenZip(pack)
        else -> throw IllegalStateException("Unsupported file format.")
    }
