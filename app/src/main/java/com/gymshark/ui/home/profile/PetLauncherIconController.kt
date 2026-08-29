package com.gymshark.ui.home.profile

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

class PetLauncherIconController(
    context: Context
) {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    private val defaultAlias = aliasClassName("DefaultLauncherAlias")
    private val aliasesByPetId = mapOf(
        "cat" to aliasClassName("CatLauncherAlias"),
        "fox" to aliasClassName("FoxLauncherAlias"),
        "rabbit" to aliasClassName("RabbitLauncherAlias"),
        "owl" to aliasClassName("OwlLauncherAlias"),
        "wolf" to aliasClassName("WolfLauncherAlias"),
        "panda" to aliasClassName("PandaLauncherAlias"),
        "bear" to aliasClassName("BearLauncherAlias"),
        "tiger" to aliasClassName("TigerLauncherAlias")
    )
    private val allAliases = listOf(defaultAlias) + aliasesByPetId.values

    fun sync(companion: AnimalCompanion?) {
        val activeAlias = companion?.id?.let(aliasesByPetId::get) ?: defaultAlias
        enableAlias(activeAlias)
        allAliases
            .filterNot { it == activeAlias }
            .forEach(::disableAlias)
    }

    private fun enableAlias(className: String) {
        setAliasState(className, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
    }

    private fun disableAlias(className: String) {
        setAliasState(className, PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
    }

    private fun setAliasState(className: String, state: Int) {
        val componentName = ComponentName(appContext.packageName, className)
        if (packageManager.getComponentEnabledSetting(componentName) == state) return
        packageManager.setComponentEnabledSetting(
            componentName,
            state,
            PackageManager.DONT_KILL_APP
        )
    }

    private fun aliasClassName(aliasName: String): String =
        "${appContext.packageName}.launcher.$aliasName"
}
