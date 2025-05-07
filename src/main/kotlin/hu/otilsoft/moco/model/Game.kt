package hu.otilsoft.moco.model

import hu.otilsoft.moco.*
import hu.otilsoft.moco.SerDeser.Companion.serDeser
import hu.otilsoft.moco.view.UpdateGameContentController.Action
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.io.*
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.time.LocalDateTime
import java.time.ZoneOffset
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
    },
    SKYRIM("skyrim","Skyrim") {
        override fun newInstance() = Skyrim().apply { setDefaults() }
    },
    FALLOUT4("fallout4","Fallout4") {
        override fun newInstance() = Fallout4().apply { setDefaults() }
    },
    STARFIELD("starfield","Starfield") {
        override fun newInstance() = Starfield().apply { setDefaults() }
    },
    STALKER_CLEAR_SKY("stalkercs","Stalker: Clear Sky") {
        override fun newInstance() = StalkerClearSky().apply { setDefaults() }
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
    var gameLaunchExecutable: Path
    var gameLaunchStartDir: Path
    var gameLaunchArguments: String
    var savesDir: Path
    var useHardLinks: Boolean
    var invalidateArchives: Boolean

    var pluginManager: PluginManager
    var availableMods: MutableSet<Mod>
    var enabledMods: MutableList<EnabledMod>

    fun getModByName(name: String): Mod = availableMods.first { it.name == name }
    fun mocoModsDir(): Path = mocoDataDir.resolve("mods")
    fun mocoSavesDir(): Path = mocoDataDir.resolve("saves")
    fun modSettingsFile(modName: String): File = mocoModsDir().resolve("$modName.moco").toFile()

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
        availableMods.clear()
        val loadedMods = Files
            .walk(mocoModsDir(), 1)
            .filter { it.isRegularFile() && it.extension == "moco" }
            .map { serDeser.load<Mod>(modSettingsFile(it.nameWithoutExtension)) }
            .toList()
        availableMods.addAll(loadedMods)
    }

    fun listEnabledMods(): List<Mod> {
        val gameModNames = availableMods.map { it.name }
        return enabledMods.filter { gameModNames.contains(it.name) }.map { getModByName(it.name) }
    }

    fun getEnabledMod(name: String) = enabledMods.first { it.name == name }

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

    fun relocateModContent(oldName: String, newName: String) =
        mocoModsDir().resolve(oldName).toFile().renameTo(mocoModsDir().resolve(newName).toFile())

    fun deployMod(mod: Mod, listener: (Action, String) -> Unit) {
        val modSourcePath = mocoModsDir().resolve(mod.name)
        mod.files.forEach {
            listener(Action.DEPLOY, it.toString())
            val contentFile = gameModDir.resolve(it)
            contentFile.parent?.let { Files.createDirectories(contentFile.parent) }

            if (useHardLinks) {
                try {
                    println("Creating link $it.")
                    Files.deleteIfExists(contentFile)
                    Files.createLink(contentFile, modSourcePath.resolve(it))
                } catch (ex: IOException) {
                    println("Link already exists: $it.")
                }
            } else {
                Files.copy(modSourcePath.resolve(it), contentFile)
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
    override var gameLaunchExecutable: Path = defaultPath

    @Serializable(with = PathSerializer::class)
    override var gameLaunchStartDir: Path = defaultPath

    override var gameLaunchArguments: String = ""

    @Serializable(with = PathSerializer::class)
    override var savesDir: Path = defaultPath

    override var useHardLinks: Boolean = true
    override var invalidateArchives: Boolean = false

    @Transient
    override lateinit var pluginManager: PluginManager

    @Transient
    override var availableMods = mutableSetOf<Mod>()

    override var enabledMods = mutableListOf<EnabledMod>()
}


@Serializable
class Morrowind : AbstractGame(SupportedGame.MORROWIND.displayName, SupportedGame.MORROWIND.internalName) {
    override fun setDefaults() {
        gameDir = Path.of(System.getenv("PROGRAMFILES(X86)"),"SteamLibrary", "steamapps", "common", "Morrowind")
        gameLaunchExecutable = Path.of("C:", "Program Files (x86)", "Steam", "steam.exe")
        gameLaunchStartDir = gameDir
        gameLaunchArguments = "steam://rungameid/22320"
        gameModDir = gameDir.resolve("Data Files")
        savesDir = gameDir.resolve("Saves")
        mocoDataDir = mocoDataDir.resolve("morrowind")
    }

    override fun createPluginManager() = MorrowindPluginsManager(gameDir, gameModDir)
}


@Serializable
class Oblivion : AbstractGame(SupportedGame.OBLIVION.displayName, SupportedGame.OBLIVION.internalName) {
    override fun setDefaults() {
        gameDir = Path.of(System.getenv("PROGRAMFILES(X86)"), "Steam", "steamapps", "common", "Oblivion")
        gameLaunchExecutable = Path.of("C:", "Program Files (x86)", "Steam", "steam.exe")
        gameLaunchStartDir = gameDir
        gameLaunchArguments = "steam://rungameid/22330"
        gameModDir = gameDir.resolve("Data")
        savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Oblivion", "Saves")
        mocoDataDir = mocoDataDir.resolve("oblivion")
    }

    override fun createPluginManager() = OblivionPluginManager(gameModDir)
}


@Serializable
class Fallout3 : AbstractGame(SupportedGame.FALLOUT3.displayName, SupportedGame.FALLOUT3.internalName) {
    override fun setDefaults() {
        gameDir = Path.of(System.getenv("PROGRAMFILES(X86)"), "Steam", "steamapps", "common", "Fallout 3 goty")
        gameLaunchExecutable = gameDir.resolve("fose.exe")
        gameLaunchStartDir = gameDir
        gameModDir = gameDir.resolve("Data")
        savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Fallout3", "Saves")
        mocoDataDir = mocoDataDir.resolve("fallout3")
    }

    override fun createPluginManager() = Fallout3PluginManager(gameModDir)
}


@Serializable
class NewVegas : AbstractGame(SupportedGame.NEWVEGAS.displayName, SupportedGame.NEWVEGAS.internalName) {
    override fun setDefaults() {
        gameDir = Path.of(System.getenv("PROGRAMFILES(X86)"), "Steam", "steamapps", "common", "Fallout New Vegas enplczru")
        gameLaunchExecutable = gameDir.resolve("fnve_loader.exe")
        gameLaunchStartDir = gameDir
        gameModDir = gameDir.resolve("Data")
        savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "FalloutNV", "Saves")
        mocoDataDir = mocoDataDir.resolve(SupportedGame.NEWVEGAS.internalName)
    }

    override fun createPluginManager() = FalloutNewVegasPluginManager(gameModDir)

    private fun invalidateArchives() {
        val customIni = savesDir.parent.resolve("Fallout.ini")
        customIni.setAttribute("dos:readonly", false)

        val br = BufferedReader(FileReader(customIni.toFile()))
        var text: String
        AutoCloseable { br.close() }.use { text = br.readText() }

        text = text.replace("SInvalidationFile=ArchiveInvalidation.txt", "SInvalidationFile=")
        text = text.replace(
            "SArchiveList=Fallout - Textures.bsa, Fallout - Textures2.bsa, Fallout - Meshes.bsa, Fallout - Voices1.bsa, Fallout - Sound.bsa,  Fallout - Misc.bsa",
            "SArchiveList=ArchiveInvalidationInvalidated!.bsa, Fallout - Textures.bsa, Fallout - Textures2.bsa, Fallout - Meshes.bsa, Fallout - Voices1.bsa, Fallout - Sound.bsa,  Fallout - Misc.bsa"
        )

        val bw = BufferedWriter(FileWriter(customIni.toFile()))
        AutoCloseable { bw.close() }.use { bw.write(text) }

        val fileDate = LocalDateTime.now().toInstant(ZoneOffset.UTC)
        gameModDir.resolve("ArchiveInvalidationInvalidated!.bsa").setLastModifiedTime(FileTime.from(fileDate))
    }
}


@Serializable
class Skyrim : AbstractGame(SupportedGame.SKYRIM.displayName, SupportedGame.SKYRIM.internalName) {
    override fun setDefaults() {
        gameDir = Path.of(System.getenv("PROGRAMFILES(X86)"), "Steam", "steamapps", "common", "Skyrim Special Edition")
        gameLaunchExecutable = Path.of("C:", "Program Files (x86)", "Steam", "steam.exe")
        gameLaunchStartDir = gameDir
        gameModDir = gameDir.resolve("Data")
        savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Skyrim Special Edition", "Saves")
        mocoDataDir = mocoDataDir.resolve(SupportedGame.SKYRIM.internalName)
    }

    override fun createPluginManager() = SkyrimPluginManager(gameModDir)
}


@Serializable
class Fallout4 : AbstractGame(SupportedGame.FALLOUT4.displayName, SupportedGame.FALLOUT4.internalName) {
    override fun setDefaults() {
        gameDir = Path.of(System.getenv("PROGRAMFILES(X86)"), "Steam", "steamapps", "common", "Fallout 4")
        gameLaunchExecutable = Path.of("C:", "Program Files (x86)", "Steam", "steam.exe")
        gameLaunchStartDir = gameDir
        gameModDir = gameDir.resolve("Data")
        savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Fallout4", "Saves")
        mocoDataDir = mocoDataDir.resolve(SupportedGame.FALLOUT4.internalName)
    }

    override fun createPluginManager() = Fallout4PluginManager(gameModDir)
}

@Serializable
class Starfield : AbstractGame(SupportedGame.STARFIELD.displayName, SupportedGame.STARFIELD.internalName) {
    override fun setDefaults() {
        gameDir = Path.of(System.getenv("PROGRAMFILES(X86)"), "Steam", "steamapps", "common", "Starfield")
        gameLaunchExecutable = Path.of("C:", "Program Files (x86)", "Steam", "steam.exe")
        gameLaunchStartDir = gameDir
        gameLaunchArguments = "steam://rungameid/1716740"
        gameModDir = gameDir.resolve("Data")
        savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "My Games", "Starfield", "Saves")
        mocoDataDir = mocoDataDir.resolve(SupportedGame.STARFIELD.internalName)
    }

    override fun createPluginManager() = StarfieldPluginManager(gameModDir)
}

@Serializable
class StalkerClearSky : AbstractGame(SupportedGame.STALKER_CLEAR_SKY.internalName, SupportedGame.STALKER_CLEAR_SKY.internalName) {
    override fun setDefaults() {
        gameDir = Path.of("C:", "GOG", "S.T.A.L.K.E.R. Clear Sky")
        gameLaunchExecutable = gameDir.resolve("bin").resolve("xrEngine.exe")
        gameLaunchStartDir = gameDir
        gameLaunchArguments = ""
        gameModDir = gameDir.resolve("gamedata")
        savesDir = Path.of(System.getenv("USERPROFILE"), "Documents", "Stalker-STCS", "savedgames")
        mocoDataDir = mocoDataDir.resolve(SupportedGame.STALKER_CLEAR_SKY.internalName)
    }

    override fun createPluginManager() = StalkerClearSkyPluginManager()
}
