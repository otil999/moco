package hu.otilsoft.moco

import hu.otilsoft.moco.model.Game
import kotlinx.serialization.Serializable
import java.io.FileNotFoundException
import java.io.FileReader
import java.io.FileWriter
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.FileTime
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.io.path.*


@Serializable
data class Plugin(val name: String, var enabled: Boolean = false, var managed: Boolean = true)


interface PluginManager {
    fun backup()
    fun write(plugins: List<Plugin>)
    fun read(): List<Plugin>
    fun defaults(): List<Plugin>
}


abstract class AbstractPluginManager : PluginManager {
    protected abstract val pluginsFile: Path

    override fun backup() {
        Files.copy(
            pluginsFile,
            pluginsFile.parent.resolve("${pluginsFile.nameWithoutExtension}-MocoBackup.${pluginsFile.extension}"),
            StandardCopyOption.REPLACE_EXISTING
        )
    }
}


class LoadOrderManager(game: Game, pluginFile: String = "Plugins.txt") {
    private val loadOrderFileComments = """
        # This file is used by Starfield to keep track of your downloaded content.
        # Please do not modify this file.
    """.trimIndent()
    private val pluginsDir = Path.of(System.getenv("LOCALAPPDATA"), game.name)
    private val pluginsFile = pluginsDir.resolve(pluginFile)

    fun backupPluginsFile() {
        Files.copy(pluginsFile, pluginsDir.resolve("Plugins-${System.currentTimeMillis()}.txt"))
    }

    fun writePluginsFile(plugins: List<Plugin>) {
        pluginsFile.parent.createDirectories()
        val pluginsFileWriter = FileWriter(pluginsFile.toString())
        AutoCloseable {
            pluginsFileWriter.close()
        }.use {
            pluginsFileWriter.appendLine(loadOrderFileComments)
            plugins.forEach { plugin -> pluginsFileWriter.appendLine(pluginString(plugin.name, plugin.enabled)) }
        }
    }

    private fun readPluginsFile(): List<String> {
        return try {
            val pluginsFileReader = FileReader(pluginsFile.toString())
            AutoCloseable {
                pluginsFileReader.close()
            }.use {
                pluginsFileReader.readLines()
            }
        } catch (ex: FileNotFoundException) {
            emptyList()
        }
    }

    private fun pluginString(plugin: String, enable: Boolean = true) = if (enable) "*$plugin" else plugin

    fun readPlugins() = readPluginsFile()
        .filter { line -> !line.startsWith("#") }
        .map { line -> Plugin(line.replace("*", ""), line.startsWith('*')) }
        .toMutableList()
}

class MorrowindPluginsManager(gameDir: Path, private val gameModDir: Path) : AbstractPluginManager() {
    override val pluginsFile: Path = gameDir.resolve("Morrowind.ini")
    private val unmanagedPluginNames = listOf("Morrowind.esm", "Tribunal.esm", "Bloodmoon.esm", "XE Sky Variations.esp")

    override fun defaults() = unmanagedPluginNames.map { Plugin(it, enabled = true, managed = false) }

    override fun read(): List<Plugin> {
        val pluginsFileReader = FileReader(pluginsFile.toString())
        AutoCloseable {
            pluginsFileReader.close()
        }.use {
            val plugins = mutableListOf<Plugin>()
            var inBlock = false
            for (line in pluginsFileReader.readLines()) {
                if (line == "[Game Files]") {
                    inBlock = true
                    continue
                }
                if (inBlock) {
                    if (line.startsWith("[")) {
                        inBlock = false
                        continue
                    }
                    val pluginName = line.split("=")[1]
                    plugins.add(Plugin(pluginName, true, !unmanagedPluginNames.contains(pluginName)))
                }
            }
            return plugins
        }
    }

    override fun write(plugins: List<Plugin>) {
        backup()
        val pluginsFileReader = FileReader(pluginsFile.toString())
        val pluginsFileWriter = FileWriter(pluginsFile.parent.resolve("MorrowindCucc.ini").toString())
        AutoCloseable {
            pluginsFileWriter.close()
            pluginsFileReader.close()
        }.use {
            var inBlock = false
            var written = false
            for (line in pluginsFileReader.readLines()) {
                if (line == "[Game Files]") {
                    inBlock = true
                    pluginsFileWriter.appendLine(line)
                    continue
                }
                if (inBlock) {
                    if (line.startsWith("[")) {
                        pluginsFileWriter.appendLine(line)
                        inBlock = false
                        continue
                    }
                    if (!written) {
//                        unmanagedPlugins.forEachIndexed { index, plugin -> pluginsFileWriter.appendLine("GameFile${index}=${plugin.name}") }
//                        val startIndex = unmanagedPlugins.size
                        val startIndex = 0
                        plugins
                            .filter { it.enabled }
                            .forEachIndexed { index, plugin -> pluginsFileWriter.appendLine("GameFile${startIndex + index}=${plugin.name}") }
                        written = true
                    }
                } else {
                    pluginsFileWriter.appendLine(line)
                }
            }
        }
        pluginsFile.parent.resolve("Morrowind.ini").deleteIfExists()
        pluginsFile.parent.resolve("MorrowindCucc.ini").toFile().renameTo(pluginsFile.parent.resolve("Morrowind.ini").toFile())

        val firstPluginDate = LocalDateTime.of(2002, 5, 1, 0, 0, 0)
        plugins
            .filter { it.enabled }
            .forEachIndexed { index, plugin -> updatePluginLastModified(index, plugin, firstPluginDate) }
    }

    private fun updatePluginLastModified(index: Int, plugin: Plugin, firstPluginDate: LocalDateTime) {
        val fileDate = firstPluginDate.plusDays(index.toLong()).toInstant(ZoneOffset.UTC)
        val pluginFile = gameModDir.resolve(plugin.name)
        pluginFile.setLastModifiedTime(FileTime.from(fileDate))
    }
}


open class OblivionPluginManager(private val gameModDir: Path) : AbstractPluginManager() {
    protected open val pluginsFileHeader = """
        # This file is used to tell Oblivion which data files to load.
        # Use the "data files" option in the Oblivion launcher to choose which files
        # you want.  Please do not modify this file.
    """.trimIndent()
    private val firstPluginDate = LocalDateTime.of(2006, 3, 24, 0, 0, 0)

    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Oblivion", "Plugins.txt")

    protected open val unmanagedPluginNames = listOf(
        "Oblivion.esm",
        "DLCHorseArmor.esp",
        "DLCMehrunesRazor.esp",
        "Knights.esp",
        "DLCShiveringIsles.esp",
        "DLCVileLair.esp",
        "DLCFrostcrag.esp",
        "DLCBattlehornCastle.esp",
        "DLCSpellTomes.esp",
        "DLCThievesDen.esp",
        "DLCOrrery.esp"
    )

    override fun defaults() = unmanagedPluginNames.map { Plugin(it, enabled = true, managed = false) }

    override fun read(): List<Plugin> {
        val pluginsFileReader = FileReader(pluginsFile.toString())
        AutoCloseable {
            pluginsFileReader.close()
        }.use {
            val plugins = mutableListOf<Plugin>()
            for (line in pluginsFileReader.readLines()) {
                if (line.startsWith("#") || line.isEmpty()) {
                    continue
                }
                plugins.add(Plugin(line, true, !unmanagedPluginNames.contains(line)))
            }
            return plugins
        }
    }

    override fun write(plugins: List<Plugin>) {
        backup()
        val pluginsFileWriter = FileWriter(pluginsFile.toString())
        AutoCloseable {
            pluginsFileWriter.close()
        }.use {
            pluginsFileHeader.lines().forEach { pluginsFileWriter.appendLine(it) }
            plugins
                .filter { it.enabled }
                .forEach { pluginsFileWriter.appendLine(it.name) }
            plugins
                .filter { it.enabled }
                .forEachIndexed { index, plugin -> updatePluginLastModified(index, plugin) }
        }
    }

    private fun updatePluginLastModified(index: Int, plugin: Plugin) {
        val fileDate = firstPluginDate.plusDays(index.toLong()).toInstant(ZoneOffset.UTC)
        val pluginFile = gameModDir.resolve(plugin.name)
        pluginFile.setLastModifiedTime(FileTime.from(fileDate))
    }
}


class Fallout3PluginManager(gameModDir: Path) : OblivionPluginManager(gameModDir) {
    override val pluginsFileHeader = """
        # This file is used by Fallout 3 to keep track of your downloaded content.
        # Please do not modify this file.
    """.trimIndent()

    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Fallout3", "Plugins.txt")

    override val unmanagedPluginNames = listOf("Fallout3.esm", "Anchorage.esm", "ThePitt.esm", "BrokenSteel.esm", "PointLookout.esm", "Zeta.esm")
}


class FalloutNewVegasPluginManager(gameModDir: Path) : OblivionPluginManager(gameModDir) {
    override val pluginsFileHeader = """
        # This file is used by Fallout New Vegas to keep track of your downloaded content.
        # Please do not modify this file.
    """.trimIndent()

    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "FalloutNV", "Plugins.txt")

    override val unmanagedPluginNames = listOf("FalloutNV.esm", "CaravanPack.esm", "ClassicPack.esm", "FalloutNV_lang.esp", "DeadMoney.esm", "GunRunnersArsenal.esm", "HonestHearts.esm", "LonesomeRoad.esm", "MercenaryPack.esm", "OldWorldBlues.esm", "TribalPack.esm")

    override fun defaults() = unmanagedPluginNames.map { Plugin(it, enabled = true, managed = false) }
}


class Fallout4PluginManager(gameModDir: Path) : OblivionPluginManager(gameModDir) {
    override val pluginsFileHeader = """
        # This file is used by Fallout4 to keep track of your downloaded content.
        # Please do not modify this file.
    """.trimIndent()

    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Fallout4", "UserDownloadedContent.txt")

    override val unmanagedPluginNames = listOf("Fallout4.esm", "DLCRobot.esm", "DLCworkshop01.esm", "DLCCoast.esm", "DLCworkshop02.esm", "DLCworkshop03.esm", "DLCNukaWorld.esm", "DLCUltraHighResolution.esm")

    override fun defaults() = unmanagedPluginNames.map { Plugin(it, enabled = true, managed = false) }

    override fun read(): List<Plugin> {
        val pluginsFileReader = FileReader(pluginsFile.toString())
        AutoCloseable {
            pluginsFileReader.close()
        }.use {
            val plugins = mutableListOf<Plugin>()
            for (line in pluginsFileReader.readLines()) {
                if (line.startsWith("#") || line.isEmpty()) {
                    continue
                }
                plugins.add(Plugin(line.replace("*", ""), line.startsWith("*"), false))
            }
            return plugins
        }
    }

    override fun write(plugins: List<Plugin>) {
        backup()
        val pluginsFileWriter = FileWriter(pluginsFile.toString())
        AutoCloseable {
            pluginsFileWriter.close()
        }.use {
            pluginsFileHeader.lines().forEach { pluginsFileWriter.appendLine(it) }
            plugins
                .filter { it.enabled }
                .forEach { pluginsFileWriter.appendLine(it.name) }
            plugins
                .filter { it.enabled }
        }
    }
}
