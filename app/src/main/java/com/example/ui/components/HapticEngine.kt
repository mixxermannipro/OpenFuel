package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Tactile haptic feedback engine tuned for modern Android linear actuators (Pixel / Samsung / OnePlus)
 * with crisp iOS Taptic Engine–like micro-ticks for sliders, switches, tabs, and confirmation actions.
 */
object HapticEngine {

    /** Subtle micro-tick for individual slider / ruler steps (every 1 cm, 0.1 kg, day/month/year). */
    fun tick(view: View) {
        val performed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        if (!performed) {
            vibratePrimitive(view.context, isMajor = false)
        }
    }

    /** Crisp accented notch when crossing major ruler milestones (1.0 kg, 10 cm, 0 kcal, tab boundary). */
    fun majorTick(view: View) {
        val performed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        if (!performed) {
            vibratePrimitive(view.context, isMajor = true)
        }
    }

    /** Clean tactile click for buttons, cards, chips, and segmented controls. */
    fun tap(view: View) {
        val performed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (!performed) {
            vibratePrimitive(view.context, isMajor = false)
        }
    }

    /** Distinct toggle feel for switches and rest-day toggles. */
    fun toggle(view: View, enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val constant = if (enabled) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
            if (view.performHapticFeedback(constant)) return
        }
        if (enabled) majorTick(view) else tick(view)
    }

    /** Confident confirmation pulse for saving, adding meals, completing onboarding, or opening (+). */
    fun confirm(view: View) {
        val performed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
        if (!performed) {
            vibrateEffect(view.context, heavy = true)
        }
    }

    /** Soft thud for destructive actions (delete) or drag-cancel snapback. */
    fun reject(view: View) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (view.performHapticFeedback(HapticFeedbackConstants.REJECT)) return
        }
        vibrateEffect(view.context, heavy = true)
    }

    /** Context-only fallback used inside pointerInput blocks where a View reference is optional. */
    @Suppress("DEPRECATION")
    fun vibrateEffect(context: Context, heavy: Boolean) {
        runCatching {
            val vibrator = getVibrator(context) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val effect = if (heavy) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK
                vibrator.vibrate(VibrationEffect.createPredefined(effect))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(
                        if (heavy) 16L else 8L,
                        VibrationEffect.DEFAULT_AMPLITUDE
                    )
                )
            } else {
                vibrator.vibrate(if (heavy) 16L else 8L)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibratePrimitive(context: Context, isMajor: Boolean) {
        runCatching {
            val vibrator = getVibrator(context) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val primitive = if (isMajor) {
                    VibrationEffect.Composition.PRIMITIVE_TICK
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                } else {
                    VibrationEffect.Composition.PRIMITIVE_TICK
                }
                if (vibrator.areAllPrimitivesSupported(primitive)) {
                    val scale = if (isMajor) 0.72f else 0.38f
                    val comp = VibrationEffect.startComposition().addPrimitive(primitive, scale).compose()
                    vibrator.vibrate(comp)
                    return
                }
            }
            vibrateEffect(context, heavy = isMajor)
        }
    }

    @Suppress("DEPRECATION")
    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
