package hu.otilsoft.moco

import hu.otilsoft.moco.model.Game
import java.io.FileNotFoundException
import java.io.FileReader
import java.io.FileWriter
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories

data class Plugin(val name: String, var enabled: Boolean = false)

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
