package hu.otilsoft.moco.model


class Conflict(private val mod: Mod) {
    val winners = mutableMapOf<String, MutableSet<Mod>>()
    val losers = mutableMapOf<String, MutableSet<Mod>>()
    val noConflicts = mutableSetOf<String>()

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
            for (path in otherMod.settings.files) {
                if (mod.settings.files.contains(path)) {
                    if (myIndex > index) {
                        addPathToWinners(path, mod)
                    } else {
                        addPathToLosers(path, mod)
                    }
                }
            }
        }
    }

    private fun addPathToWinners(path: String, mod: Mod) {
        if (winners[path] == null) {
            winners[path] = mutableSetOf()
        }
        winners[path]!!.add(mod)
    }

    private fun addPathToLosers(path: String, mod: Mod) {
        if (losers[path] == null) {
            losers[path] = mutableSetOf()
        }
        losers[path]!!.add(mod)
    }

    private fun populateNoConflicts() {
        noConflicts.clear()

        val content = mod.settings.files.toMutableSet()
        content.removeAll(winners.keys)
        content.removeAll(losers.keys)
        noConflicts.addAll(content)
    }
}
