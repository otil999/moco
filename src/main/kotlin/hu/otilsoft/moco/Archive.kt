package hu.otilsoft.moco

import java.nio.file.Path
import kotlin.io.path.extension

interface Archive {
    val pack: Path

    fun list(): Array<String>
    fun extract(destDir: Path, packageRoot: Path): Array<String>
}

class EmptyArchive(override val pack: Path = Path.of("")): Archive {
    override fun list() = arrayOf<String>()
    override fun extract(destDir: Path, packageRoot: Path) = arrayOf<String>()
}

class Rar(override val pack: Path): Archive {
    override fun list(): Array<String> =
        arrayOf()

    override fun extract(destDir: Path, packageRoot: Path) =
        arrayOf("e:\\Applications\\UnRar.exe", "x", "-r", "-y", "-ep4Data", pack.toString(), destDir.toString())
}

class SevenZip(override val pack: Path): Archive {
    private val archiver = "e:\\Applications\\7za.exe"

    override fun list() = arrayOf(archiver, "l", pack.toString())

    override fun extract(destDir: Path, packageRoot: Path): Array<String> {
        val commandLine =
            mutableListOf(archiver, "x", "-y", "-mmt1", "-bb3", "-bse1", "-bso1", "-bsp0", "-o${destDir}", pack.toString())
        val packageRootStr = packageRoot.toString()
        if (packageRootStr.isNotEmpty()) {
            commandLine.add(packageRootStr)
        }
        return commandLine.toTypedArray()
    }
}

fun createArchive(pack: Path): Archive =
    when (pack.extension) {
        "rar" -> Rar(pack)
        "zip" -> SevenZip(pack)
        "7z" -> SevenZip(pack)
        else -> EmptyArchive(pack)
    }
