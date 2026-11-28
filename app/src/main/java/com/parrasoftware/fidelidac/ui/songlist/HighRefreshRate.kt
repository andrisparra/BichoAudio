package com.parrasoftware.fidelidac.ui.songlist

import android.app.Activity
import android.os.Build

/** Pide a Android la tasa de refresco más alta de la pantalla (120 Hz o la que tenga) con la resolución actual. */
object HighRefreshRate {
    fun enable(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        @Suppress("DEPRECATION")
        val display = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) activity.display
        else activity.windowManager.defaultDisplay) ?: return
        val current = display.mode
        val best = display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        activity.window.attributes = activity.window.attributes.apply { preferredDisplayModeId = best.modeId }
    }
}
