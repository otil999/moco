package hu.otilsoft.moco.model


class FXProfile(val profile: Profile) {
    var fxMods = mutableListOf<FXMod>()

    fun initialize() {
        profile.initialize()
        fxMods = profile.listMods().map { FXMod(it) }.toMutableList()
    }

    fun getModIndex(fxMod: FXMod) = fxMods.indexOf(fxMod)

    fun addMod(fxMod: FXMod) {
        profile.addMod(fxMod.mod)
        fxMods.add(fxMod)
    }
}
