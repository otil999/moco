package hu.otilsoft.moco

import hu.otilsoft.moco.model.*
import hu.otilsoft.moco.view.OperationTask
import javafx.application.Platform


//fun createAllBriefConflicts(mods: List<Mod>, listener: (String, Double) -> Unit): Map<Mod, Conflict> {
//    val result = mutableMapOf<Mod, Conflict>()
//    for ((i, mod) in mods.withIndex()) {
//        val conflict = BriefConflict(mod)
//        conflict.findConflicts(mods)
//        result[mod] = conflict
//        listener(mod.name, i.toDouble() / mods.size)
//    }
//    return result
//}
//
//fun createBriefConflict(mod: Mod, otherMods: List<Mod>) = BriefConflict(mod).apply { findConflicts(otherMods) }

fun createAllDetailedConflicts(mods: List<Mod>, listener: (String, Double) -> Unit): Map<Mod, DetailedConflict> {
    val result = mutableMapOf<Mod, DetailedConflict>()
    for ((i, mod) in mods.withIndex()) {
        val conflict = DetailedConflict(mod)
        conflict.findConflicts(mods)
        result[mod] = conflict
        listener(mod.name, i.toDouble() / mods.size)
    }
    return result
}

fun createDetailedConflicts(mod: Mod, otherMods: List<Mod>) = DetailedConflict(mod).apply { findConflicts(otherMods) }

//class ConflictDetectorTask(private val mods: List<Mod>) : OperationTask<Map<Mod, Conflict>>() {
//    override fun call(): Map<Mod, Conflict> =
//        createAllBriefConflicts(mods) { modName, progressValue ->
//            Platform.runLater {
//                labelOperation.text = "${resources.getString("LABEL.TASK")}: $modName"
//                progressBar.progress = progressValue
//            }
//        }
//        .toMutableMap()
//
//    override fun succeeded() {
//        Platform.runLater {
//            progressBar.progress = 1.0
//            stage.close()
//        }
//    }
//}

class ConflictDetectorTask(private val mods: List<Mod>) : OperationTask<Map<Mod, DetailedConflict>>() {
    override fun call(): Map<Mod, DetailedConflict> =
        createAllDetailedConflicts(mods) { modName, progressValue ->
            Platform.runLater {
                labelOperation.text = "${resources.getString("LABEL.TASK")}: $modName"
                progressBar.progress = progressValue
            }
        }
        .toMutableMap()

    override fun succeeded() {
        Platform.runLater {
            progressBar.progress = 1.0
            stage.close()
        }
    }
}
