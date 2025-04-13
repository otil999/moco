package hu.otilsoft.moco

import hu.otilsoft.moco.model.Game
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


data class Plugin(val name: String, var enabled: Boolean = false, var managed: Boolean = true)


interface PluginManager {
    fun write(plugins: List<Plugin>, invalidateArchives: Boolean = false)
    fun read(): List<Plugin>
    fun defaults(): List<Plugin>

    val pluginsFile: Path

    fun backup() {
        if (pluginsFile.exists()) {
            Files.copy(
                pluginsFile,
                pluginsFile.parent.resolve("${pluginsFile.nameWithoutExtension}-MocoBackup.${pluginsFile.extension}"),
                StandardCopyOption.REPLACE_EXISTING
            )
        }
    }

    fun updateLastModifiedAttribute(file: Path, index: Int, firstPluginDate: LocalDateTime) {
        val fileDate = firstPluginDate.plusDays(index.toLong()).toInstant(ZoneOffset.UTC)
        file.setLastModifiedTime(FileTime.from(fileDate))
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


class MorrowindPluginsManager(gameDir: Path, private val gameModDir: Path) : PluginManager {
    override val pluginsFile: Path = gameDir.resolve("Morrowind.ini")
    private val tempPluginsFile: Path = pluginsFile.parent.resolve("MorrowindTemp.ini")
    private val firstPluginDate = LocalDateTime.of(2002, 5, 1, 0, 0, 0)

    override fun defaults() = read()

    override fun read(): List<Plugin> {
        val plugins = mutableListOf<Plugin>()
        val pluginsFileReader = FileReader(pluginsFile.toString())
        AutoCloseable {
            pluginsFileReader.close()
        }.use {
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
                    plugins.add(Plugin(pluginName, enabled = true, managed = false))
                }
            }
        }

        val pluginNames = plugins.map { it.name }
        Files
            .walk(gameModDir, 1)
            .filter { it.extension.uppercase() in setOf("ESM", "ESP") && !pluginNames.contains(it.name) }
            .forEach { plugins += Plugin(it.name, enabled = false, managed = false) }
        return plugins
    }

    override fun write(plugins: List<Plugin>, invalidateArchives: Boolean) {
        backup()

        val pluginsFileReader = FileReader(pluginsFile.toString())
        val pluginsFileWriter = FileWriter(tempPluginsFile.toString())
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
                        plugins
                            .filter { it.enabled }
                            .forEachIndexed { index, plugin -> run {
                                pluginsFileWriter.appendLine("GameFile$index=${plugin.name}")
                                updateLastModifiedAttribute(gameModDir.resolve(plugin.name), index, firstPluginDate)
                            } }
                        written = true
                    }
                } else {
                    pluginsFileWriter.appendLine(line)
                }
            }
        }
        pluginsFile.deleteIfExists()
        tempPluginsFile.toFile().renameTo(pluginsFile.toFile())
    }
}


open class OblivionPluginManager(private val gameModDir: Path) : PluginManager {
    private val firstPluginDate = LocalDateTime.of(2006, 3, 24, 0, 0, 0)
    private val bsaFilesToBackDate = listOf(
        "Oblivion - Meshes.bsa",
        "Oblivion - Misc.bsa",
        "Oblivion - Textures - Compressed.bsa",
        "Oblivion - Sounds.bsa",
        "Oblivion - Voices1.bsa",
        "Oblivion - Voices2.bsa",
        "DLCBattlehornCastle.bsa",
        "DLCFrostcrag.bsa",
        "DLCHorseArmor.bsa",
        "DLCOrrery.bsa",
        "DLCThievesDen.bsa",
        "DLCVileLair.bsa",
        "Knights.bsa",
        "DLCShiveringIsles - Faces.bsa",
        "DLCShiveringIsles - Meshes.bsa",
        "DLCShiveringIsles - Sounds.bsa",
        "DLCShiveringIsles - Textures.bsa"
    )

    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Oblivion", "Plugins.txt")

    override fun defaults() = read()

    override fun read(): List<Plugin> {
        val plugins = mutableListOf<Plugin>()
        val pluginsFileReader = FileReader(pluginsFile.toString())
        AutoCloseable {
            pluginsFileReader.close()
        }.use {
            plugins.addAll(pluginsFileReader
                .readLines()
                .filter { it.isNotEmpty() }
                .map { Plugin(it, enabled = true, managed = false) }
            )
        }

        val pluginNames = plugins.map { it.name }
        Files
            .walk(gameModDir, 1)
            .filter { it.extension.uppercase() in setOf("ESM", "ESP") && !pluginNames.contains(it.name) }
            .forEach { plugins += Plugin(it.name, enabled = false, managed = false) }
        return plugins
    }

    override fun write(plugins: List<Plugin>, invalidateArchives: Boolean) {
        backup()

        val pluginsFileWriter = FileWriter(pluginsFile.toString())
        AutoCloseable {
            pluginsFileWriter.close()
        }.use {
            plugins
                .filter { it.enabled }
                .forEachIndexed { index, plugin -> run {
                    pluginsFileWriter.appendLine(plugin.name)
                    updateLastModifiedAttribute(gameModDir.resolve(plugin.name), index, firstPluginDate)
                } }
        }

        if (invalidateArchives) {
            bsaFilesToBackDate
                .map { gameModDir.resolve(it) }
                .filter { it.exists() }
                .forEach { updateLastModifiedAttribute(it, 0, firstPluginDate) }
        }
    }
}


class Fallout3PluginManager(gameModDir: Path) : OblivionPluginManager(gameModDir) {
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Fallout3", "Plugins.txt")
}


class FalloutNewVegasPluginManager(gameModDir: Path) : OblivionPluginManager(gameModDir) {
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "FalloutNV", "Plugins.txt")
}


class SkyrimPluginManager(private val gameModDir: Path) : PluginManager {
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Skyrim Special Edition", "Plugins.txt")

    override fun defaults() = read()

    override fun read(): List<Plugin> {
        val plugins = mutableListOf<Plugin>()
        gameModDir.walk().filter { it.extension == "esm" }.forEach { plugins.add(Plugin(it.name, enabled = true, managed = false)) }
        gameModDir.walk().filter { it.extension == "esp" }.forEach { plugins.add(Plugin(it.name, enabled = true, managed = false)) }
        gameModDir.walk().filter { it.extension == "esl" }.forEach { plugins.add(Plugin(it.name, enabled = true, managed = false)) }

        val pluginNames = plugins.map { it.name }

        val pluginsFileReader = FileReader(pluginsFile.toString())
        AutoCloseable {
            pluginsFileReader.close()
        }.use {
            for (line in pluginsFileReader.readLines()) {
                if (!(line.startsWith("#") || pluginNames.contains(line))) {
                    plugins.add(Plugin(line, enabled = true, managed = false))
                }
            }
        }
        return plugins
    }

    override fun write(plugins: List<Plugin>, invalidateArchives: Boolean) {
        backup()
        val pluginsFileWriter = FileWriter(pluginsFile.toString())
        AutoCloseable {
            pluginsFileWriter.close()
        }.use {
            plugins
                .filter { it.enabled }
                .forEach { pluginsFileWriter.appendLine(it.name) }
        }
    }
}


class Fallout4PluginManager(private val gameModDir: Path) : PluginManager {
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Fallout4", "Plugins.txt")

    override fun defaults() = read()

    override fun read(): List<Plugin> {
        val plugins = mutableListOf<Plugin>()
        if (pluginsFile.exists()) {
            val pluginsFileReader = FileReader(pluginsFile.toString())
            AutoCloseable {
                pluginsFileReader.close()
            }.use {
                for (line in pluginsFileReader.readLines()) {
                    plugins.add(Plugin(line, enabled = line[0] == '*', managed = false))
                }
            }
        }

        val pluginNames = plugins.map { it.name }
        gameModDir
            .walk()
            .filter { it.extension in setOf("esm", "esp", "esl") && !pluginNames.contains(it.name) }
            .forEach { plugins += Plugin(it.name, enabled = true, managed = false) }
        return plugins
    }

    override fun write(plugins: List<Plugin>, invalidateArchives: Boolean) {
        backup()
        val pluginsFileWriter = FileWriter(pluginsFile.toString())
        AutoCloseable {
            pluginsFileWriter.close()
        }.use {
            plugins
                .map { if (it.enabled) "*${it.name}" else it.name }
                .forEach { pluginsFileWriter.appendLine(it) }
        }
    }
}
