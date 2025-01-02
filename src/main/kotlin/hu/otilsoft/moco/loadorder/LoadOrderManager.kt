package hu.otilsoft.moco.loadorder

import hu.otilsoft.moco.Game
import java.io.FileReader
import java.io.FileWriter
import java.nio.file.Files
import java.nio.file.Path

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

//    fun enablePlugin(plugin: Plugin) {
//        writePluginsFile(readPlugins()
//            .map { plgin -> if (plgin.name == plugin.name) pluginString(line) else line }
//            .toList()
//        )
//    }

    fun writePluginsFile(plugins: List<Plugin>) {
        val pluginsFileWriter = FileWriter(pluginsFile.toString())
        AutoCloseable {
            pluginsFileWriter.close()
        }.use {
            pluginsFileWriter.appendLine(loadOrderFileComments)
            plugins.forEach { plugin -> pluginsFileWriter.appendLine(pluginString(plugin.name, plugin.enabled)) }
        }
    }

    private fun readPluginsFile(): List<String> {
        val pluginsFileReader = FileReader(pluginsFile.toString())
        return AutoCloseable {
            pluginsFileReader.close()
        }.use {
            pluginsFileReader.readLines()
        }
    }

//    fun disablePlugin(plugin: String) {
//        writePluginsFile(readPluginsFile()
//            .map { line -> if (line == plugin) pluginString(line, false) else line }
//            .toList()
//        )
//    }

    private fun pluginString(plugin: String, enable: Boolean = true) = if (enable) "*$plugin" else plugin

//    fun removePlugin(plugin: String) {
//        writePluginsFile(readPluginsFile()
//            .filter { line -> line != plugin && line != "*$plugin" }
//            .toList()
//        )
//    }

//    fun installPlugin(plugin: Plugin) {
//        writePluginsFile(readPlugins().toMutableList().apply { add(plugin) })
//    }

    fun readPlugins() =
        readPluginsFile()
            .filter { line -> !line.startsWith("#") }
            .map { line -> Plugin(line.replace("*", ""), line.startsWith('*')) }
            .toMutableList()
}
