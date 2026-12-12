package com.example.ui.components

import android.app.Activity
import android.os.Build
import android.view.Display

/**
 * Enables the highest native display refresh rate supported by the device (e.g., 120 Hz / 90 Hz / 60 Hz)
 * at the active physical screen resolution so animations and scrolling stay locked at peak smoothness.
 */
object DisplayRefreshRateHelper {

    fun enableHighRefreshRate(activity: Activity) {
        runCatching {
            val window = activity.window ?: return
            val display: Display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display ?: return
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay ?: return
            }

            val currentMode = display.mode
            val supportedModes = display.supportedModes
            if (supportedModes.isNullOrEmpty()) return

            // Match current physical resolution and pick the highest refresh rate (e.g., 120Hz or 144Hz, at least 60Hz)
            val bestMode = supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: supportedModes.maxByOrNull { it.refreshRate }
                ?: return

            val params = window.attributes
            var changed = false
            if (params.preferredDisplayModeId != bestMode.modeId) {
                params.preferredDisplayModeId = bestMode.modeId
                changed = true
            }
            val targetHz = bestMode.refreshRate.coerceAtLeast(60f)
            if (params.preferredRefreshRate != targetHz) {
                params.preferredRefreshRate = targetHz
                changed = true
            }
            if (changed) {
                window.attributes = params
            }

            // Enable touch frame-rate boost on Android 15+ so gestures immediately ramp to 120Hz+
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                window.frameRateBoostOnTouchEnabled = true
            }
        }
    }
}
