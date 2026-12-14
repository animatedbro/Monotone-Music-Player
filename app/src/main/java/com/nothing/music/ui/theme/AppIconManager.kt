package com.nothing.music.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.nothing.music.data.prefs.AppIconStyle

object AppIconManager {
    private const val DEFAULT_ALIAS = "com.nothing.music.MainActivityDefault"
    private const val ALT_ALIAS = "com.nothing.music.MainActivityAlt"

    fun applyIcon(context: Context, style: AppIconStyle) {
        val pm = context.packageManager
        val defaultComp = ComponentName(context, DEFAULT_ALIAS)
        val altComp = ComponentName(context, ALT_ALIAS)

        val enableDefault = style == AppIconStyle.DEFAULT
        pm.setComponentEnabledSetting(
            defaultComp,
            if (enableDefault) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
        pm.setComponentEnabledSetting(
            altComp,
            if (!enableDefault) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
    }
}
