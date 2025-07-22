package hu.otilsoft.moco.model

data class Plugin(val name: String, var enabled: Boolean = false, var mod: Mod?)
