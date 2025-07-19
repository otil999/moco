package hu.otilsoft.moco

import hu.otilsoft.moco.model.*


class ConflictManager {
    fun createAllBriefConflicts(mods: List<Mod>, listener: (String, Double) -> Unit): Map<Mod, Conflict> {
        val result = mutableMapOf<Mod, Conflict>()
        for ((i, mod) in mods.withIndex()) {
            val conflict = BriefConflict(mod)
            conflict.findConflicts(mods)
            result[mod] = conflict
            listener(mod.name, i.toDouble() / mods.size)
        }
        return result
    }

    fun createBriefConflict(mod: Mod, otherMods: List<Mod>) = BriefConflict(mod).apply { findConflicts(otherMods) }

    fun createDetailedConflicts(mod: Mod, otherMods: List<Mod>) = DetailedConflict(mod).apply { findConflicts(otherMods) }
}
