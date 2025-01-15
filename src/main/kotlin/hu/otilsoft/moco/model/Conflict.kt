package hu.otilsoft.moco.model

import java.nio.file.Path


class Conflict(private val mod: Mod) {
    val winners = mutableMapOf<Path, MutableSet<Mod>>()
    val losers = mutableMapOf<Path, MutableSet<Mod>>()
    val noConflicts = mutableSetOf<Path>()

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
            for (path in otherMod.content) {
                if (mod.content.contains(path)) {
                    if (myIndex > index) {
                        addPathToWinners(path, mod)
                    } else {
                        addPathToLosers(path, mod)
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

        val content = mod.content.toMutableSet()
        content.removeAll(winners.keys)
        content.removeAll(losers.keys)
        noConflicts.addAll(content)
    }
}
