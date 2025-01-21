package hu.otilsoft.moco

import java.nio.file.Path
import kotlin.io.path.extension

interface PackageExtractor {
    val pack: Path
    val excludes: Set<Path>

    fun getCommandOfList(): Array<String>
    fun getCommandOfExtract(destDir: Path): Array<String>
    fun getFilesByOutputOfListCommand(lines: List<String>): List<Path>
}

class EmptyArchive(override val pack: Path = Path.of(""), override val excludes: Set<Path> = emptySet()): Archive {
    override fun getCommandOfList() = arrayOf<String>()
    override fun getCommandOfExtract(destDir: Path) = arrayOf<String>()
    override fun getFilesByOutputOfListCommand(lines: List<String>) = emptyList<Path>()
}

class Rar(override val pack: Path, override val excludes: Set<Path>): Archive {
    private val archiver = "e:\\Applications\\UnRAR.exe"
    private val fileRegexp = Regex("^\\s*(.{7})\\s*(\\d*)\\s*(\\d{4}-\\d{2}-\\d{2}\\s\\d{2}:\\d{2})\\s*(.*)$")

    override fun getCommandOfList(): Array<String> = arrayOf(archiver, "l", pack.toString())

    override fun getCommandOfExtract(destDir: Path) = arrayOf(archiver, "x", "-r", "-y", "-op${destDir}", pack.toString())

    override fun getFilesByOutputOfListCommand(lines: List<String>): List<Path> {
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
}

class SevenZip(override val pack: Path, override val excludes: Set<Path>): Archive {
//    private val archiver = "e:\\Applications\\7za.exe"
//    private val archiver = Path.of(System.getenv("USERPROFILE")).resolve("7za.exe").toString()
    private val archiver = Path.of("d:\\7za.exe").toString()
    private val packageFileRegexp = Regex("^(\\d{4}-\\d{2}-\\d{2}\\s\\d{2}:\\d{2}:\\d{2})\\s(.{5})\\s*(\\d*)\\s*(\\d*)\\s*(.*)$")

    override fun getCommandOfList() = arrayOf(archiver, "l", pack.toString())

    override fun getFilesByOutputOfListCommand(lines: List<String>): List<Path> {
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

    override fun getCommandOfExtract(destDir: Path) =
        if (excludes.isEmpty())
            arrayOf(archiver, "x", "-y", "-mmt1", "-bb3", "-bse1", "-bso1", "-bsp0", "-o${destDir}", pack.toString())
        else
            arrayOf(archiver, "x", "-y", "-mmt1", "-bb3", "-bse1", "-bso1", "-bsp0", "-o${destDir}", "-x@excludes", pack.toString())
}

fun createArchive(pack: Path, excludes: Set<Path>): Archive =
    when (pack.extension) {
        "rar" -> Rar(pack, excludes)
        "zip" -> SevenZip(pack, excludes)
        "7z" -> SevenZip(pack, excludes)
        else -> EmptyArchive(pack)
    }
