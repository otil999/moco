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

    fun createBriefConflict(mod: Mod, otherMods: List<Mod>) = BriefConflict(mod).apply { findConflicts(otherMods) }

    fun createDetailedConflicts(mod: Mod, otherMods: List<Mod>) = DetailedConflict(mod).apply { findConflicts(otherMods) }
}
