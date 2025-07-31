package hu.otilsoft.moco.model

import java.nio.file.Path

class Conflict(private val mod: Mod) {
    val winners = mutableMapOf<Path, MutableSet<Mod>>()
    val losers = mutableMapOf<Path, MutableSet<Mod>>()
    val noConflicts = mutableSetOf<Path>()

    fun numOfWinnerMods() = winners.values.flatten().toSet().size
    fun numOfLoserMods() = losers.values.flatten().toSet().size

    fun findConflicts(mods: List<Mod>) {
        populateWinnersLosers(mods)
        populateNoConflicts()
    }

    private fun populateWinnersLosers(mods: List<Mod>) {
        val myIndex = mods.indexOf(mod)
        winners.clear()
        losers.clear()
        for (index in mods.indices) {
            if (mods[index] == mod) {
                continue
            }
            val otherMod = mods[index]
            for (path in otherMod.files) {
                if (mod.files.contains(path)) {
                    if (myIndex > index) {
                        addPathToLosers(path, otherMod)
                    } else {
                        addPathToWinners(path, otherMod)
                    }
                }
            }
        }
    }

    private fun addPathToWinners(path: Path, mod: Mod) {
        if (winners[path] == null) {
            winners[path] = mutableSetOf()
        }
        winners[path]!!.add(mod)
    }

    private fun addPathToLosers(path: Path, mod: Mod) {
        if (losers[path] == null) {
            losers[path] = mutableSetOf()
        }
        losers[path]!!.add(mod)
    }

    private fun populateNoConflicts() {
        noConflicts.clear()

        val content = mod.files.toMutableSet()
        content.removeAll(winners.keys)
        content.removeAll(losers.keys)
        noConflicts.addAll(content)
    }

    private fun lastDeployedMod(mods: Set<Mod>) = mods.lastOrNull { mod -> mod.isDeployed() }

    private fun conflictWinnerDeployedMods(fileConflicts: Map<Path, Set<Mod>>) = fileConflicts
        .filterValues { mods -> lastDeployedMod(mods) != null }
        .map { (file, mods) -> file to lastDeployedMod(mods)!! }
        .toMap()

    fun winnerOfLosers(): Map<Path, Mod> = conflictWinnerDeployedMods(losers)
    fun winnerOfWinners(): Map<Path, Mod> = conflictWinnerDeployedMods(winners)
}
