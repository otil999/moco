package hu.otilsoft.moco

import hu.otilsoft.moco.model.Game
import hu.otilsoft.moco.model.Mod
import hu.otilsoft.moco.model.Plugin
import java.io.FileNotFoundException
import java.io.FileReader
import java.io.FileWriter
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.io.path.*


interface PluginManager {
    val game: Game
    val pluginsFile: Path
    val pluginExtensions: Set<String>

    fun write(plugins: List<Plugin>)
    fun read(mods: List<Mod>): List<Plugin>

    fun readPluginsFromGameDataDir(mods: List<Mod>): List<Plugin> =
        try {
            Files
                .walk(game.gameModDir, 1)
                .filter { isFilePlugin(it) }
                .map { Plugin(it.name, false, findModByPluginName(it.name, mods)) }
                .toList()
        } catch (_: IOException) {
            emptyList()
        }

    fun getPluginByName(plugins: List<Plugin>, name: String) = plugins.firstOrNull { it.name == name }
    fun findModByPluginName(pluginName: String, mods: List<Mod>): Mod? = mods.findLast { it.listPluginNames().contains(pluginName) }
    fun getPluginNames(plugins: List<Plugin>) = plugins.map { it.name }
    private fun isFilePlugin(file: Path) = file.extension.uppercase() in pluginExtensions
}


open class MorrowindPluginsManager(override val game: Game) : PluginManager {
    override val pluginExtensions = setOf("ESM", "ESP")
    override val pluginsFile: Path = game.gameDir.resolve("Morrowind.ini")
    private val tempPluginsFile: Path = game.gameDir.resolve("MorrowindTemp.ini")
    private val firstPluginDate = LocalDateTime.of(2002, 5, 1, 0, 0, 0)

    fun updateLastModifiedAttribute(file: Path, index: Int, firstPluginDate: LocalDateTime) {
        val fileDate = firstPluginDate.plusDays(index.toLong()).toInstant(ZoneOffset.UTC)
        file.setLastModifiedTime(FileTime.from(fileDate))
    }

    override fun read(mods: List<Mod>): List<Plugin> {
        val plugins = readPluginsFromGameDataDir(mods).toMutableList()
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
                    getPluginByName(plugins, pluginName)?.apply {
                        enabled = true
                        mod = findModByPluginName(pluginName, mods)
                    }
                }
            }
        }
        return plugins
    }

    override fun write(plugins: List<Plugin>) {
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
                                updateLastModifiedAttribute(game.gameModDir.resolve(plugin.name), index, firstPluginDate)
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


open class OblivionPluginManager(game: Game) : MorrowindPluginsManager(game) {
    private val firstPluginDate = LocalDateTime.of(2006, 3, 24, 0, 0, 0)
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Oblivion", "Plugins.txt")

    fun readPluginsTxt(): List<String> =
        try {
            val pluginsFileReader = FileReader(pluginsFile.toString())
            AutoCloseable {
                pluginsFileReader.close()
            }.use {
                pluginsFileReader.readLines().filter { !it.startsWith("#") }.toList()
            }
        } catch (_: FileNotFoundException) {
            emptyList()
        }

    override fun read(mods: List<Mod>): List<Plugin> {
        val plugins = readPluginsTxt().map { Plugin(it, true, findModByPluginName(it, mods)) }.toMutableList()
        val pluginNames = getPluginNames(plugins)
        plugins.addAll(readPluginsFromGameDataDir(mods).filter { !pluginNames.contains(it.name) })
        return plugins
    }

    override fun write(plugins: List<Plugin>) {
        val pluginsFileWriter = FileWriter(pluginsFile.toString())
        AutoCloseable {
            pluginsFileWriter.close()
        }.use {
            plugins
                .filter { it.enabled }
                .forEachIndexed { index, plugin -> run {
                    pluginsFileWriter.appendLine(plugin.name)
                    updateLastModifiedAttribute(game.gameModDir.resolve(plugin.name), index, firstPluginDate)
                } }
        }
    }
}


class Fallout3PluginManager(game: Game) : OblivionPluginManager(game) {
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Fallout3", "Plugins.txt")
    private val firstPluginDate = LocalDateTime.of(2008, 10, 28, 0, 0, 0)
    private val dlcListFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Fallout3", "DLCList.txt")

    override fun write(plugins: List<Plugin>) {
        val pluginsFileWriter = FileWriter(pluginsFile.toString())
        AutoCloseable {
            pluginsFileWriter.close()
        }.use {
            plugins
                .filter { it.enabled }
                .forEachIndexed { index, plugin -> run {
                    pluginsFileWriter.appendLine(plugin.name)
                    updateLastModifiedAttribute(game.gameModDir.resolve(plugin.name), index, firstPluginDate)
                } }
        }

        val dlcFileWriter = FileWriter(dlcListFile.toString())
        AutoCloseable {
            dlcFileWriter.close()
        }.use {
            plugins
                .filter { it.enabled }
                .forEach { dlcFileWriter.appendLine(it.name) }
        }
    }
}


class FalloutNewVegasPluginManager(game: Game) : OblivionPluginManager(game) {
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "FalloutNV", "Plugins.txt")
}


open class SkyrimPluginManager(game: Game): OblivionPluginManager(game) {
    private val base = Path.of(System.getenv("LOCALAPPDATA"), "Skyrim Special Edition")
    private val loadOrderFile: Path = base.resolve("loadorder.txt")
    override val pluginsFile: Path = base.resolve("Plugins.txt")
    override var pluginExtensions = setOf("ESP", "ESM", "ESL")

    fun getPluginName(line: String) = line.replace("*", "")

    override fun read(mods: List<Mod>) = mergeLoadOrder(readPlugins(mods))

    private fun readPlugins(mods: List<Mod>): List<Plugin> {
        val plugins = readPluginsFromGameDataDir(mods).toMutableList()
        readPluginsTxt().forEach { getPluginByName(plugins, getPluginName(it))?.enabled = true }
        return plugins
    }

    private fun mergeLoadOrder(plugins: List<Plugin>): List<Plugin> {
        if (!loadOrderFile.exists()) {
            return plugins
        }

        val orderedPlugins = mutableListOf<Plugin>()
        val loadOrderFileReader = FileReader(loadOrderFile.toString())
        AutoCloseable {
            loadOrderFileReader.close()
        }.use {
            val pluginNames = plugins.map { it.name }
            loadOrderFileReader.readLines().forEach { line ->
                run {
                    if (pluginNames.contains(line)) {
                        val matchingPlugin = plugins.first { plugin -> plugin.name == line }
                        orderedPlugins.add(matchingPlugin)
                    }
                }
            }
        }

        val resultPlugins = mutableListOf<Plugin>()
        resultPlugins.addAll(plugins.filter { !orderedPlugins.contains(it) })
        resultPlugins.addAll(orderedPlugins)
        return resultPlugins
    }

    override fun write(plugins: List<Plugin>) {
        val pluginsFileWriter = FileWriter(pluginsFile.toString())
        val loadOrderFileWriter = FileWriter(loadOrderFile.toString())
        AutoCloseable {
            pluginsFileWriter.close()
            loadOrderFileWriter.close()
        }.use {
            plugins
                .map { if (it.enabled) "*${it.name}" else it.name }
                .forEach { pluginsFileWriter.appendLine(it) }
            plugins
                .filter { it.enabled }
                .forEach { loadOrderFileWriter.appendLine(it.name) }
        }
    }
}


open class Fallout4PluginManager(game: Game) : SkyrimPluginManager(game) {
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Fallout4", "Plugins.txt")
    override var pluginExtensions = setOf("ESP", "ESM", "ESL")

    private fun isPluginEnabled(line: String) = line.startsWith("*")

    override fun read(mods: List<Mod>): List<Plugin> {
        val plugins = readPluginsTxt()
            .map { Plugin(getPluginName(it), isPluginEnabled(it), findModByPluginName(getPluginName(it), mods)) }
            .toMutableList()
        val pluginNames = getPluginNames(plugins)
        plugins.addAll(readPluginsFromGameDataDir(mods).filter { !pluginNames.contains(it.name) })
        return plugins
    }

    override fun write(plugins: List<Plugin>) {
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


class StarfieldPluginManager(game: Game): Fallout4PluginManager(game) {
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Starfield", "Plugins.txt")
}


class StalkerClearSkyPluginManager(override val game: Game) : PluginManager {
    override val pluginExtensions = emptySet<String>()
    override val pluginsFile: Path = defaultPath
    override fun write(plugins: List<Plugin>) {}
    override fun read(mods: List<Mod>): List<Plugin> = emptyList()
}
