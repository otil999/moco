package hu.otilsoft.moco

import hu.otilsoft.moco.model.*


class ConflictManager {
    fun createAllBriefConflicts(mods: List<Mod>): Map<Mod, Conflict> {
        val result = mutableMapOf<Mod, Conflict>()
        for (mod in mods) {
            val s = System.currentTimeMillis()
            println(">>>${mod.name}")
            val conflict = BriefConflict(mod)
            conflict.findConflicts(mods)
            result[mod] = conflict
            println("<<<${mod.name}:${System.currentTimeMillis() - s}")
        }
        return result
    }

    fun createDetailedConflicts(mod: Mod, otherMods: List<Mod>): Conflict {
        val conflict = DetailedConflict(mod)
        conflict.findConflicts(otherMods)
        return conflict
    }
}
