package hu.otilsoft.moco.model

import hu.otilsoft.moco.defaultPath
import java.nio.file.Path


//interface Conflict {
//    fun findConflicts(mods: List<Mod>)
//    fun listWinners(): Map<Path, MutableSet<Mod>>
//    fun listLosers(): Map<Path, MutableSet<Mod>>
//    fun listNoConflicts(): Set<Path>
//
//    fun listLoserMods() = listLosers().values.flatten().toSet()
//    fun listWinnerMods() = listWinners().values.flatten().toSet()
//    fun numOfWinnerMods() = listWinnerMods().size
//    fun numOfLoserMods() = listLoserMods().size
//}


//class BriefConflict(private val mod: Mod) : Conflict {
//    private val winners = mutableMapOf<Path, MutableSet<Mod>>()
//    private val losers = mutableMapOf<Path, MutableSet<Mod>>()
//    private val noConflicts = emptySet<Path>()
//
//    override fun findConflicts(mods: List<Mod>) {
//        populateWinnersLosers(mods)
//    }
//
//    private fun populateWinnersLosers(mods: List<Mod>) {
//        val myIndex = mods.indexOf(mod)
//        winners[defaultPath] = mutableSetOf()
//        losers[defaultPath] = mutableSetOf()
//        for (index in mods.indices) {
//            if (mods[index] == mod) {
//                continue
//            }
//            val otherMod = mods[index]
//            for (path in otherMod.files) {
//                if (mod.files.contains(path)) {
//                    if (myIndex > index) {
//                        if (losers[defaultPath]!!.isEmpty()) {
//                            losers[defaultPath]!!.add(otherMod)
//                        }
//                    } else {
//                        if (winners[defaultPath]!!.isEmpty()) {
//                            winners[defaultPath]!!.add(otherMod)
//                        }
//                    }
//                }
//            }
//        }
//    }
//
//    override fun listLosers() = losers
//    override fun listWinners() = winners
//    override fun listNoConflicts() = noConflicts
//}


//class DetailedConflict(private val mod: Mod) : Conflict {
//    private val winners = mutableMapOf<Path, MutableSet<Mod>>()
//    private val losers = mutableMapOf<Path, MutableSet<Mod>>()
//    private val noConflicts = mutableSetOf<Path>()
//
//    override fun listWinners() = winners
//    override fun listLosers() = losers
//    override fun listNoConflicts() = noConflicts
//
//    override fun findConflicts(mods: List<Mod>) {
//        populateWinnersLosers(mods)
//        populateNoConflicts()
//    }
//
//    private fun populateWinnersLosers(mods: List<Mod>) {
//        val myIndex = mods.indexOf(mod)
//        winners.clear()
//        losers.clear()
//        for (index in mods.indices) {
//            if (mods[index] == mod) {
//                continue
//            }
//            val otherMod = mods[index]
//            for (path in otherMod.files) {
//                if (mod.files.contains(path)) {
//                    if (myIndex > index) {
//                        addPathToLosers(path, otherMod)
//                    } else {
//                        addPathToWinners(path, otherMod)
//                    }
//                }
//            }
//        }
//    }
//
//    private fun addPathToWinners(path: Path, mod: Mod) {
//        if (winners[path] == null) {
//            winners[path] = mutableSetOf()
//        }
//        winners[path]!!.add(mod)
//    }
//
//    private fun addPathToLosers(path: Path, mod: Mod) {
//        if (losers[path] == null) {
//            losers[path] = mutableSetOf()
//        }
//        losers[path]!!.add(mod)
//    }
//
//    private fun populateNoConflicts() {
//        noConflicts.clear()
//
//        val content = mod.files.toMutableSet()
//        content.removeAll(winners.keys)
//        content.removeAll(losers.keys)
//        noConflicts.addAll(content)
//    }
//}

class DetailedConflict(private val mod: Mod) {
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

    fun winnerOfLosers(): Map<Path, Mod> = losers.map { (file, mods) -> file to mods.last { mod -> mod.isDeployed() } }.toMap()

    fun winnerOfWinners(): Map<Path, Mod> = winners.map { (file, mods) -> file to mods.last { mod -> mod.isDeployed() } }.toMap()
}
