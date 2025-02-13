package hu.otilsoft.moco.model

import hu.otilsoft.moco.MorrowindPluginsManager
import hu.otilsoft.moco.PluginManager
import hu.otilsoft.moco.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.BufferedReader
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Path
import kotlin.io.path.*

class Game(val name: String) {
    private val settingsFile = Path.of(System.getenv("APPDATA"), "moco-${name}.json").toFile()
    var settings = GameSettings()
    var mods = mutableSetOf<Mod>()
    var pluginManager : PluginManager? = null

    fun mocoModsDir(): Path = settings.mocoDataDir.resolve("mods")
    fun mocoProfilesDir(): Path = settings.mocoDataDir.resolve("profiles")
    fun mocoSavesDir(): Path = settings.mocoDataDir.resolve("saves")
    fun savesDir() = settings.savesDir

    @OptIn(ExperimentalSerializationApi::class)
    fun save() {
        val fos = FileOutputStream(settingsFile)
        AutoCloseable { fos.close() }.use { json.encodeToStream(settings, fos) }
    }

    @OptIn(ExperimentalSerializationApi::class)
    fun load() {
        val fis = FileInputStream(settingsFile)
        AutoCloseable { fis.close() }.use { settings = json.decodeFromStream(fis) }
    }

    fun initialize() {
        load()
        if (!mocoModsDir().exists()) {
            mocoModsDir().createDirectories()
        }
        if (!mocoProfilesDir().exists()) {
            mocoProfilesDir().createDirectories()
        }
        loadMods()
        // TODO: Set proper plugin manager
        pluginManager = MorrowindPluginsManager(settings.gameDir.resolve("Morrowind.ini"))
    }

    private fun loadMods() {
        mods.addAll(loadModMetadataFiles().map { Mod(this, it.nameWithoutExtension).apply { load() } })
    }

    private fun loadModMetadataFiles(): List<Path> =
        mocoModsDir()
            .toFile()
            .walk()
            .filter { it.isFile && it.extension == "json" }
            .map { it.toPath() }
            .toList()

    fun findModByName(name: String): Mod? = mods.find { it.settings.name == name }

    fun availableProfiles(): List<Profile> =
        mocoProfilesDir()
            .toFile()
            .walk()
            .filter { it.isFile && it.extension == "json" }
            .map { Profile(this, it.nameWithoutExtension) }
            .toList()

    fun startGame() {
//        val processBuilder = ProcessBuilder(settings.gameExecutable.toString())
        val processBuilder = ProcessBuilder("C:\\Program Files (x86)\\Steam\\steam.exe", "steam://rungameid/22320")
        processBuilder.directory(settings.gameDir.toFile())
        val process = processBuilder.start()

        waitForProcess("Morrowind.exe")

        BufferedReader(process.inputReader()).readLines().forEach { println(it) }
    }

    private fun waitForProcess(processName: String) {
        while (true) {
            if (ProcessHandle
                .allProcesses()
                .map { it.info().command() }
                .anyMatch { it.isPresent && it.get().contains(processName) }
            ) {
                break
            }
            Thread.sleep(1000)
        }
        while (true) {
            if (!ProcessHandle
                    .allProcesses()
                    .map { it.info().command() }
                    .anyMatch { it.isPresent && it.get().contains(processName) }
            ) {
                break
            }
            Thread.sleep(1000)
        }
    }

    @OptIn(ExperimentalPathApi::class)
    fun delete() {
        mocoModsDir().parent.deleteRecursively()
        settingsFile.delete()
    }
}
