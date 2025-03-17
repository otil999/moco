package hu.otilsoft.moco.model

import hu.otilsoft.moco.*
import hu.otilsoft.moco.SerDeser.Companion.serDeser
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.serializer
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.*
import kotlin.streams.toList


enum class SupportedGame(val internalName: String, val displayName: String) {
    MORROWIND("morrowind","Morrowind") {
        override fun newInstance() = Morrowind().apply { setDefaults() }
    },
    OBLIVION("oblivion","Oblivion") {
        override fun newInstance() = Oblivion().apply { setDefaults() }
    },
    FALLOUT3("fallout3","Fallout 3") {
        override fun newInstance() = Fallout3().apply { setDefaults() }
    };

    companion object {
        fun internalNameOf(internalName: String) = entries.first { it.internalName == internalName }
    }
    abstract fun newInstance(): Game
}


interface Game {
    val name: String
    val internalName: String
    var mocoDataDir: Path
    var gameDir: Path
    var gameModDir: Path
    var launcherExecutable: Path
    var gameExecutable: Path
    var savesDir: Path
    var launchCommand: List<String>
    var useHardLinks: Boolean

    var pluginManager: PluginManager
    var mods: MutableSet<Mod>

    fun getModByName(name: String): Mod = mods.first { it.name == name }
    fun mocoModsDir(): Path = mocoDataDir.resolve("mods")
    fun mocoProfilesDir(): Path = mocoDataDir.resolve("profiles")
    fun mocoSavesDir(): Path = mocoDataDir.resolve("saves")
    fun modSettingsFile(modName: String): File = mocoModsDir().resolve("$modName.json").toFile()
    fun profileSettingsFile(profileName: String): File = mocoProfilesDir().resolve("$profileName.json").toFile()

    fun setDefaults()
    fun initialize()
    fun availableProfileNames(): Set<String>
    fun launch()
    fun delete()

    fun listModsInProfile(profile: Profile): List<Mod> {
        val gameModNames = mods.map { it.name }
        return profile
            .listModNames()
            .filter { gameModNames.contains(it) }
            .map { getModByName(it) }
    }

    fun profileModsSublistFromMod(profile: Profile, mod: Mod): List<Mod> {
        val profileMods = listModsInProfile(profile)
        return profileMods.subList(profile.indexOf(mod) + 1, profileMods.size)
    }
}


@Serializable
abstract class AbstractGame(
    override val name: String = "Game",
    override val internalName: String = "game"
) : Game {
    @Serializable(with = PathSerializer::class)
    override var mocoDataDir: Path = Path.of(System.getenv("LOCALAPPDATA"), "moco")

    @Serializable(with = PathSerializer::class)
    override var gameDir: Path = defaultPath

    @Serializable(with = PathSerializer::class)
    override var gameModDir: Path = defaultPath

    @Serializable(with = PathSerializer::class)
    override var launcherExecutable: Path = defaultPath

    @Serializable(with = PathSerializer::class)
    override var gameExecutable: Path = defaultPath

    override var launchCommand: List<String> = emptyList()

    @Serializable(with = PathSerializer::class)
    override var savesDir: Path = defaultPath

    override var useHardLinks: Boolean = true

    @Transient
    override lateinit var pluginManager: PluginManager

    @Transient
    override var mods = mutableSetOf<Mod>()

    @OptIn(ExperimentalPathApi::class)
    override fun delete() {
        mocoDataDir.deleteRecursively()
    }

    override fun initialize() {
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
        mods.addAll(loadModMetadataFiles().map { serDeser.load(modSettingsFile(it.nameWithoutExtension)) })
    }

    private fun loadModMetadataFiles(): List<Path> =
        Files
            .walk(mocoModsDir(), 1)
            .filter { it.isRegularFile() && it.extension == "json" }
            .toList()

    override fun availableProfileNames(): Set<String> =
        Files
            .walk(mocoProfilesDir(), 1)
            .filter { it.isRegularFile() && it.extension == "json" }
            .map { it.nameWithoutExtension }
            .toList()
            .toSet()

    override fun launch() {
        val processBuilder = ProcessBuilder(launchCommand)
        processBuilder.directory(gameDir.toFile())
        processBuilder.start()
        if (launcherExecutable != defaultPath) {
            if (waitForProcess(launcherExecutable.name)) {
                waitForProcess(gameExecutable.name)
            }
        } else {
            waitForProcess(gameExecutable.name)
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


@Serializable
class Morrowind : AbstractGame(SupportedGame.MORROWIND.displayName, SupportedGame.MORROWIND.internalName) {
    override fun setDefaults() {
        gameDir = Path.of("E:", "SteamLibrary", "steamapps", "common", "Morrowind")
        launcherExecutable = gameDir.resolve("Morrowind Launcher.exe")
        gameExecutable = gameDir.resolve("Morrowind.exe")
        gameModDir = gameDir.resolve("Data Files")
        savesDir = gameDir.resolve("Saves")
        mocoDataDir = Path.of("E:", "Modding", "moco", "morrowind")
        launchCommand = listOf(
            Path.of("C:", "Program Files (x86)", "Steam", "steam.exe").toString(),
            "steam://rungameid/22320"
        )
    }

    override fun createPluginManager() = MorrowindPluginsManager(gameDir, gameModDir)
}


@Serializable
class Oblivion : AbstractGame(SupportedGame.OBLIVION.displayName, SupportedGame.OBLIVION.internalName) {
    override fun setDefaults() {
        gameDir = Path.of("E:", "SteamLibrary", "steamapps", "common", "Oblivion")
        gameExecutable = gameDir.resolve("Oblivion.exe")
        launcherExecutable = gameDir.resolve("OblivionLauncher.exe")
        gameModDir = gameDir.resolve("Data")
        savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Oblivion", "Saves")
        mocoDataDir = Path.of("E:", "Modding", "moco", "oblivion")
        launchCommand = listOf(
            Path.of("C:", "Program Files (x86)", "Steam", "steam.exe").toString(),
            "steam://rungameid/22330"
        )
    }

    override fun createPluginManager() = OblivionPluginManager(gameModDir)
}


@Serializable
class Fallout3 : AbstractGame(SupportedGame.FALLOUT3.displayName, SupportedGame.FALLOUT3.internalName) {
    override fun setDefaults() {
        gameDir = Path.of(System.getenv("PROGRAMFILES(X86)"), "Steam", "steamapps", "common", "Fallout 3 goty")
        gameExecutable = gameDir.resolve("Fallout3.exe")
        launcherExecutable = gameDir.resolve("Fallout3Launcher.exe")
        gameModDir = gameDir.resolve("Data")
        savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Fallout3", "Saves")
        mocoDataDir = Path.of(System.getenv("USERPROFILE"), "moco", "fallout3")
        launchCommand = listOf(
            Path.of(System.getenv("PROGRAMFILES(X86)"), "Steam", "steam.exe").toString(),
            "steam://rungameid/22370"
        )
    }

    override fun createPluginManager() = Fallout3PluginManager(gameModDir)
}


val module = SerializersModule {
    polymorphic(baseClass = Game::class, actualClass = Morrowind::class, actualSerializer = serializer())
    polymorphic(baseClass = Game::class, actualClass = Oblivion::class, actualSerializer = serializer())
    polymorphic(baseClass = Game::class, actualClass = Fallout3::class, actualSerializer = serializer())
}
