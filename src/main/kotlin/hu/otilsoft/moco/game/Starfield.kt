package hu.otilsoft.moco.game

import java.nio.file.Path
import kotlin.io.path.createDirectories

class StarField : CommonGame(
    name = "starfield",
    gameRoot = Path.of("s:", "SteamLibrary", "steamapps", "common", "Starfield"),
    gameModSubDir = "Data",
    mocoDataDir = Path.of("s:", "Modding", "moco")
) {
    init {
        val gameMocoDir = mocoDataDir.resolve(name)
        gameMocoDir.resolve("profiles").createDirectories()
        gameMocoDir.resolve("mods").createDirectories()
    }

    val providedPlugins = listOf(
        "sfbgs00a_a.esm",
        "sfbgs00a_d.esm",
        "sfbgs00a_e.esm",
        "sfbgs00a_f.esm",
        "sfbgs00a_g.esm",
        "sfbgs00a_i.esm",
        "sfbgs00a_j.esm",
        "sfbgs00c.esm",
        "sfbgs019.esm",
        "sfbgs021.esm",
        "sfbgs023.esm",
        "kgcdoom.esm"
    )

    val userPlugins = listOf(
        "AvontechShipyards.esm",
        "Nomad_Spacesuit_Z.esm",
        "Eit_Clothiers_Z.esm",
        "AmmoFramework.esm",
        "polyamory.esm",
        "KZ_AIO.esm",
        "Starfield_Gadgets_Z.esm"
    )
}
