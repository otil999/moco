package hu.otilsoft.moco.model

import hu.otilsoft.moco.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Path
import kotlin.io.path.*
import kotlin.reflect.KClass


interface Game {
    val name: String
    val internalName: String
    var settings: GameSettings
    var pluginManager: PluginManager
    var mods: MutableSet<Mod>
    var gameContentManager: GameContentManager?

    fun load()
    fun save()
    fun delete()
    fun initialize()

    fun mocoModsDir(): Path
    fun mocoProfilesDir(): Path
    fun mocoSavesDir(): Path
    fun savesDir(): Path

    fun availableProfiles(): List<Profile>
    fun findModByName(name: String): Mod?
    fun launch()
}


abstract class AbstractGame(final override val name: String, final override val internalName: String) : Game {
    private val settingsFile = Path.of(System.getenv("APPDATA"), "moco-${internalName}.json").toFile()
    final override var settings = GameSettings()
    override lateinit var pluginManager: PluginManager
    override var mods = mutableSetOf<Mod>()

    override var gameContentManager: GameContentManager? = null

    override fun mocoModsDir(): Path = settings.mocoDataDir.resolve("mods")
    override fun mocoProfilesDir(): Path = settings.mocoDataDir.resolve("profiles")
    override fun mocoSavesDir(): Path = settings.mocoDataDir.resolve("saves")
    override fun savesDir() = settings.savesDir

    @OptIn(ExperimentalSerializationApi::class)
    override fun load() {
        val fis = FileInputStream(settingsFile)
        AutoCloseable { fis.close() }.use { settings = json.decodeFromStream(fis) }
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun save() {
        val fos = FileOutputStream(settingsFile)
        AutoCloseable { fos.close() }.use { json.encodeToStream(settings, fos) }
    }

    @OptIn(ExperimentalPathApi::class)
    override fun delete() {
        mocoModsDir().parent.deleteRecursively()
        settingsFile.delete()
    }

    override fun initialize() {
        load()
        if (!mocoModsDir().exists()) {
            mocoModsDir().createDirectories()
        }
        if (!mocoProfilesDir().exists()) {
            mocoProfilesDir().createDirectories()
        }
        pluginManager = createPluginManager()
        loadMods()
    }

    protected abstract fun createPluginManager(): PluginManager

    private fun loadMods() {
        mods.addAll(loadModMetadataFiles().map { Mod.load(gameContentManager!!.modSettingsFile(this, it.name)) })
//        mods.addAll(loadModMetadataFiles().map { Mod(this, it.nameWithoutExtension).apply { load() } })
    }

    private fun loadModMetadataFiles(): List<Path> =
        mocoModsDir()
            .toFile()
            .walk()
            .filter { it.isFile && it.extension == "json" }
            .map { it.toPath() }
            .toList()

    override fun findModByName(name: String): Mod? = mods.find { it.name == name }

    override fun availableProfiles(): List<Profile> =
        mocoProfilesDir()
            .toFile()
            .walk()
            .filter { it.isFile && it.extension == "json" }
            .map { Profile(this, it.nameWithoutExtension) }
            .toList()

    override fun launch() {
        val processBuilder = ProcessBuilder(settings.launchCommand)
        processBuilder.directory(settings.gameDir.toFile())
        processBuilder.start()
        if (settings.launcherExecutable != defaultPath) {
            if (waitForProcess(settings.launcherExecutable.name)) {
                waitForProcess(settings.gameExecutable.name)
            }
        } else {
            waitForProcess(settings.gameExecutable.name)
        }
    }

    private fun waitForProcess(processName: String, retry: Int = 3): Boolean {
        var retryCounter = 0
        while (true) {
            if (findProcess(processName)) {
                break
            }
            Thread.sleep(1000)
            retryCounter++
            if (retryCounter > retry) {
                return false
            }
        }
        while (true) {
            if (!findProcess(processName)) {
                break
            }
            Thread.sleep(1000)
        }
        return true
    }

    private fun findProcess(processName: String) = ProcessHandle
        .allProcesses()
        .map { it.info().command() }
        .anyMatch { it.isPresent && it.get().contains(processName) }
}


class Morrowind : AbstractGame("Morrowind", "morrowind") {
    init {
        settings.gameDir = Path.of("E:", "SteamLibrary", "steamapps", "common", "Morrowind")
        settings.launcherExecutable = settings.gameDir.resolve("Morrowind Launcher.exe")
        settings.gameExecutable = settings.gameDir.resolve("Morrowind.exe")
        settings.gameModDir = settings.gameDir.resolve("Data Files")
        settings.savesDir = settings.gameDir.resolve("Saves")
        settings.mocoDataDir = Path.of("E:", "Modding", "moco", "morrowind")
        settings.launchCommand = listOf(
            Path.of("C:", "Program Files (x86)", "Steam", "steam.exe").toString(),
            "steam://rungameid/22320"
        )
    }

    override fun createPluginManager() = MorrowindPluginsManager(settings)
}


class Oblivion : AbstractGame("Oblivion", "oblivion") {
    init {
        settings.gameDir = Path.of("E:", "SteamLibrary", "steamapps", "common", "Oblivion")
        settings.gameExecutable = settings.gameDir.resolve("Oblivion.exe")
        settings.launcherExecutable = settings.gameDir.resolve("OblivionLauncher.exe")
        settings.gameModDir = settings.gameDir.resolve("Data")
        settings.savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Oblivion", "Saves")
        settings.mocoDataDir = Path.of("E:", "Modding", "moco", "oblivion")
        settings.launchCommand = listOf(
            Path.of("C:", "Program Files (x86)", "Steam", "steam.exe").toString(),
            "steam://rungameid/22330"
        )
    }

    override fun createPluginManager() = OblivionPluginManager()
}


class Fallout3 : AbstractGame("Fallout 3", "fallout3") {
    init {
        settings.gameDir = Path.of("E:", "SteamLibrary", "steamapps", "common", "Fallout 3 goty")
        settings.gameExecutable = settings.gameDir.resolve("Fallout3.exe")
        settings.gameModDir = settings.gameDir.resolve("Data")
        settings.savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Fallout3", "Saves")
        settings.mocoDataDir = Path.of("E:", "Modding", "moco", "fallout3")
        settings.launchCommand = listOf(
            Path.of("C:", "Program Files (x86)", "Steam", "steam.exe").toString(),
            "steam://rungameid/22370"
        )
    }

    override fun createPluginManager() = Fallout3PluginManager()
}


class GameFactory {
    fun create(kClass: KClass<out Game>) = kClass.constructors.first().call()
}
