package hu.otilsoft.moco.model

import hu.otilsoft.moco.*
import hu.otilsoft.moco.SerDeser.Companion.serDeser
import hu.otilsoft.moco.view.UpdateGameContentController.Action
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.*


enum class SupportedGame(val internalName: String, val displayName: String) {
    MORROWIND("morrowind","Morrowind") {
        override fun newInstance() = Morrowind().apply { setDefaults() }
    },
    OBLIVION("oblivion","Oblivion") {
        override fun newInstance() = Oblivion().apply { setDefaults() }
    },
    FALLOUT3("fallout3","Fallout 3") {
        override fun newInstance() = Fallout3().apply { setDefaults() }
    },
    NEWVEGAS("newvegas","Fallout: New Vegas") {
        override fun newInstance() = NewVegas().apply { setDefaults() }
    };

    companion object {
        fun of(internalName: String) = entries.first { it.internalName == internalName }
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
    var profiles: MutableSet<Profile>

    fun getModByName(name: String): Mod = mods.first { it.name == name }
    fun mocoModsDir(): Path = mocoDataDir.resolve("mods")
    fun mocoSavesDir(): Path = mocoDataDir.resolve("saves")
    fun modSettingsFile(modName: String): File = mocoModsDir().resolve("$modName.json").toFile()
    fun gameIniFile(): Path

    fun setDefaults()

    @OptIn(ExperimentalPathApi::class)
    fun delete() {
        mocoDataDir.deleteRecursively()
    }

    fun createPluginManager(): PluginManager

    fun initialize() {
        if (!mocoModsDir().exists()) {
            mocoModsDir().createDirectories()
        }
        pluginManager = createPluginManager()
        loadMods()
    }

    private fun loadMods() {
        val loadedMods = Files
            .walk(mocoModsDir(), 1)
            .filter { it.isRegularFile() && it.extension == "json" }
            .map { serDeser.load<Mod>(modSettingsFile(it.nameWithoutExtension)) }
            .toList()
        mods.addAll(loadedMods)
    }

    fun listModsInProfile(profile: Profile): List<Mod> {
        val gameModNames = mods.map { it.name }
        return profile
            .listModNames()
            .filter { gameModNames.contains(it) }
            .map { getModByName(it) }
    }

    fun modLocation(mod: Mod): Path = mocoModsDir().resolve(mod.name)

    fun buildModContent(mod: Mod) {
        val location = modLocation(mod)
        mod.files.clear()
        mod.files.addAll(location
            .toFile()
            .walk()
            .filter { it.isFile }
            .map { location.relativize(it.toPath()) }
            .toList()
        )
        serDeser.save(modSettingsFile(mod.name), mod)
    }

    fun availableProfileNames(): Set<String> = profiles.map { it.name }.toSet()

    fun getProfile(name: String) = profiles.first { it.name == name }

    fun relocateModContent(oldName: String, newName: String) =
        mocoModsDir().resolve(oldName).toFile().renameTo(mocoModsDir().resolve(newName).toFile())

    fun deployMod(mod: Mod, listener: (Action, String) -> Unit) {
        val modSourcePath = mocoModsDir().resolve(mod.name)
        mod.files.forEach {
            listener(Action.DEPLOY, it.toString())
            try {
                val contentFile = gameModDir.resolve(it)
                contentFile.parent?.let { Files.createDirectories(contentFile.parent) }

                if (useHardLinks) {
                    Files.deleteIfExists(contentFile)
                    Files.createLink(contentFile, modSourcePath.resolve(it))
                } else {
                    Files.copy(modSourcePath.resolve(it), contentFile)
                }
            } catch (ex: IOException) {
                println("Link already exists: $it.")
            }
        }
    }

    fun undeployMod(mod: Mod, listener: (Action, String) -> Unit) {
        val subDirsToDelete = mutableSetOf<Path>()
        mod.files.forEach { path ->
            println(path)
            val sourcePath = gameModDir.resolve(path)
            listener(Action.UNDEPLOY, path.toString())
            if (sourcePath.isRegularFile()) {
                try {
                    sourcePath.deleteIfExists()
                    var parent = sourcePath.parent
                    while (parent != gameModDir) {
                        subDirsToDelete.add(parent)
                        parent = parent.parent
                    }
                } catch (ex: IOException) {
                    ex.printStackTrace()
                }
            }
        }
        subDirsToDelete.sortedDescending().forEach {
            try {
                it.deleteIfExists()
            } catch (ex: IOException) {
                ex.printStackTrace()
            }
        }
    }

    fun deleteMod(mod: Mod, listener: (Action, String) -> Unit) {
        undeployMod(mod, listener)
        mocoModsDir().resolve(mod.name).recursiveDelete(listener)
    }

    // TODO: Copy mod content from a folder
//    fun copy(printStream: PrintStream = System.out) {
//        Files.walk(pack).forEach { source ->
//            run {
//                printStream.print(source)
//                Files.copy(source, mocoModDestinationPath.resolve(source.relativeTo(pack)))
//                printStream.println("...done")
//            }
//        }
//    }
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

    override var profiles: MutableSet<Profile> = mutableSetOf()
}


@Serializable
class Morrowind : AbstractGame(SupportedGame.MORROWIND.displayName, SupportedGame.MORROWIND.internalName) {
    override fun setDefaults() {
        gameDir = Path.of("E:", "SteamLibrary", "steamapps", "common", "Morrowind")
        launcherExecutable = gameDir.resolve("Morrowind Launcher.exe")
        gameExecutable = gameDir.resolve("Morrowind.exe")
        gameModDir = gameDir.resolve("Data Files")
        savesDir = gameDir.resolve("Saves")
        mocoDataDir = mocoDataDir.resolve("morrowind")
        launchCommand = listOf(
            Path.of("C:", "Program Files (x86)", "Steam", "steam.exe").toString(),
            "steam://rungameid/22320"
        )
    }

    override fun createPluginManager() = MorrowindPluginsManager(gameDir, gameModDir)
    override fun gameIniFile() = gameDir.resolve("Morrowind.ini")
}


@Serializable
class Oblivion : AbstractGame(SupportedGame.OBLIVION.displayName, SupportedGame.OBLIVION.internalName) {
    override fun setDefaults() {
        gameDir = Path.of("E:", "SteamLibrary", "steamapps", "common", "Oblivion")
        gameExecutable = gameDir.resolve("Oblivion.exe")
        launcherExecutable = gameDir.resolve("OblivionLauncher.exe")
        gameModDir = gameDir.resolve("Data")
        savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Oblivion", "Saves")
        mocoDataDir = mocoDataDir.resolve("oblivion")
        launchCommand = listOf(
            Path.of("C:", "Program Files (x86)", "Steam", "steam.exe").toString(),
            "steam://rungameid/22330"
        )
    }

    override fun createPluginManager() = OblivionPluginManager(gameModDir)
    override fun gameIniFile() = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Oblivion", "Oblivion.ini")
}


@Serializable
class Fallout3 : AbstractGame(SupportedGame.FALLOUT3.displayName, SupportedGame.FALLOUT3.internalName) {
    override fun setDefaults() {
        gameDir = Path.of(System.getenv("PROGRAMFILES(X86)"), "Steam", "steamapps", "common", "Fallout 3 goty")
        gameExecutable = gameDir.resolve("Fallout3.exe")
        launcherExecutable = gameDir.resolve("Fallout3Launcher.exe")
        gameModDir = gameDir.resolve("Data")
        savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Fallout3", "Saves")
        mocoDataDir = mocoDataDir.resolve("fallout3")
        launchCommand = listOf(
            Path.of(System.getenv("PROGRAMFILES(X86)"), "Steam", "steam.exe").toString(),
            "steam://rungameid/22370"
        )
    }

    override fun createPluginManager() = Fallout3PluginManager(gameModDir)
    override fun gameIniFile() = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Fallout3", "Fallout3.ini")
}


@Serializable
class NewVegas : AbstractGame(SupportedGame.NEWVEGAS.displayName, SupportedGame.NEWVEGAS.internalName) {
    override fun setDefaults() {
        gameDir = Path.of(System.getenv("PROGRAMFILES(X86)"), "Steam", "steamapps", "common", "Fallout New Vegas enplczru")
        gameExecutable = gameDir.resolve("FalloutNV.exe")
        launcherExecutable = gameDir.resolve("FalloutNVLauncher.exe")
        gameModDir = gameDir.resolve("Data")
        savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "FalloutNV", "Saves")
        mocoDataDir = mocoDataDir.resolve(SupportedGame.NEWVEGAS.internalName)
        launchCommand = listOf(
            Path.of(System.getenv("PROGRAMFILES(X86)"), "Steam", "steam.exe").toString(),
            "steam://rungameid/22490"
        )
    }

    override fun createPluginManager() = FalloutNewVegasPluginManager(gameModDir)
    override fun gameIniFile() = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "FalloutNV", "FalloutPrefs.ini")
}
