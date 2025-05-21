package hu.otilsoft.moco

import java.io.FileReader
import java.io.FileWriter
import java.nio.file.Files
import java.nio.file.Path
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
}


abstract class TESPluginManager : PluginManager {
    fun updateLastModifiedAttribute(file: Path, index: Int, firstPluginDate: LocalDateTime) {
        val fileDate = firstPluginDate.plusDays(index.toLong()).toInstant(ZoneOffset.UTC)
        file.setLastModifiedTime(FileTime.from(fileDate))
    }

    override fun defaults() = read()

    fun pluginNames(plugins: List<Plugin>) = plugins.map { it.name }
    fun isFilePlugin(file: Path) = file.extension.uppercase() in setOf("ESM", "ESP")
}


abstract class TES4PluginsManager(private val gameModDir: Path) : TESPluginManager() {
    fun readPluginsFromGameDataDir() = gameModDir
            .walk()
            .filter { isFilePlugin(it) }
            .map { Plugin(it.name, enabled = true, managed = false) }
            .toList()

    fun readPluginsTxt(): List<String> {
        val pluginsFileReader = FileReader(pluginsFile.toString())
        AutoCloseable {
            pluginsFileReader.close()
        }.use {
            return pluginsFileReader.readLines().filter { !it.startsWith("#") }.toList()
        }
    }
}


class MorrowindPluginsManager(gameDir: Path, private val gameModDir: Path) : TESPluginManager() {
    override val pluginsFile: Path = gameDir.resolve("Morrowind.ini")
    private val tempPluginsFile: Path = pluginsFile.parent.resolve("MorrowindTemp.ini")
    private val firstPluginDate = LocalDateTime.of(2002, 5, 1, 0, 0, 0)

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

        Files
            .walk(gameModDir, 1)
            .filter { isFilePlugin(it) && !pluginNames(plugins).contains(it.name) }
            .forEach { plugins += Plugin(it.name, enabled = false, managed = false) }
        return plugins
    }

    override fun write(plugins: List<Plugin>, invalidateArchives: Boolean) {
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


open class OblivionPluginManager(private val gameModDir: Path) : TESPluginManager() {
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

    override fun read(): List<Plugin> {
        val plugins = mutableListOf<Plugin>()
        val pluginsFileReader = FileReader(pluginsFile.toString())
        AutoCloseable {
            pluginsFileReader.close()
        }.use {
            plugins.addAll(pluginsFileReader
                .readLines()
                .filter { !it.startsWith("#") }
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


class Fallout3PluginManager(val gameModDir: Path) : OblivionPluginManager(gameModDir) {
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Fallout3", "Plugins.txt")
    private val firstPluginDate = LocalDateTime.of(2008, 10, 28, 0, 0, 0)
    private val dlcListFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Fallout3", "DLCList.txt")

    override fun write(plugins: List<Plugin>, invalidateArchives: Boolean) {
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


class FalloutNewVegasPluginManager(gameModDir: Path) : OblivionPluginManager(gameModDir) {
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "FalloutNV", "Plugins.txt")
}


class SkyrimPluginManager(private val gameModDir: Path): PluginManager {
    private val base = Path.of(System.getenv("LOCALAPPDATA"), "Skyrim Special Edition")
    private val loadOrderFile: Path = base.resolve("loadorder.txt")
    override val pluginsFile: Path = base.resolve("Plugins.txt")

    override fun defaults() = read()

    override fun read() = mergeLoadOrder(readPlugins())

    private fun readPlugins(): List<Plugin> {
        val plugins = mutableListOf<Plugin>()
        gameModDir
            .walk()
            .filter { it.extension in setOf("esm", "esp", "esl") }
            .forEach { plugins += Plugin(it.name, enabled = true, managed = false) }
        if (pluginsFile.exists()) {
            val pluginNames = plugins.map { it.name }
            val pluginsFileReader = FileReader(pluginsFile.toString())
            AutoCloseable {
                pluginsFileReader.close()
            }.use {
                pluginsFileReader
                    .readLines()
                    .filter { !it.startsWith("#") && pluginNames.contains(it) }
                    .forEach { line -> plugins.first { line == it.name }.apply { enabled = (line[0] == '*') } }
            }
        }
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

    override fun write(plugins: List<Plugin>, invalidateArchives: Boolean) {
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


open class Fallout4PluginManager(private val gameModDir: Path) : PluginManager {
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Fallout4", "Plugins.txt")

    override fun defaults() = read()

    override fun read(): List<Plugin> {
        val plugins = mutableListOf<Plugin>()
        if (pluginsFile.exists()) {
            val pluginsFileReader = FileReader(pluginsFile.toString())
            AutoCloseable {
                pluginsFileReader.close()
            }.use {
                pluginsFileReader
                    .readLines()
                    .filter { !it.startsWith("#") } }
                    .forEach { plugins.add(Plugin(it.replace("*", ""), enabled = it[0] == '*', managed = false)) }
        }

        val pluginNames = plugins.map { it.name }
        gameModDir
            .walk()
            .filter { it.extension in setOf("esm", "esp", "esl") && !pluginNames.contains(it.name) }
            .forEach { plugins += Plugin(it.name, enabled = true, managed = false) }
        return plugins
    }

    override fun write(plugins: List<Plugin>, invalidateArchives: Boolean) {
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


class StarfieldPluginManager(gameModDir: Path): TES4PluginsManager(gameModDir) {
    override val pluginsFile: Path = Path.of(System.getenv("LOCALAPPDATA"), "Starfield", "Plugins.txt")

    override fun read(): List<Plugin> {
        val plugins = readPluginsFromGameDataDir().toMutableList()
        if (pluginsFile.exists()) {
            readPluginsTxt()
                .filter { pluginNames(plugins).contains(it.replace("*", "")) }
                .forEach { line -> run {
                    val matchingPlugin = plugins.first { line.contains(it.name) }
                    plugins.remove(matchingPlugin)
                    matchingPlugin.enabled = line[0] == '*'
                    plugins.add(matchingPlugin)
                } }
        }
        return plugins
    }

    override fun write(plugins: List<Plugin>, invalidateArchives: Boolean) {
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


class StalkerClearSkyPluginManager : PluginManager {
    override val pluginsFile: Path = defaultPath
    override fun write(plugins: List<Plugin>, invalidateArchives: Boolean) {}
    override fun read(): List<Plugin> = emptyList()
    override fun defaults(): List<Plugin> = read()
}
