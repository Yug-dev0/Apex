package dev.apex.designsystem.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView

/** The only haptic moments in Apex (design-system/android.md §7). No haptics on scroll or routine taps. */
public enum class ApexHaptic {
    /** Entering selection mode. */
    LongPress,

    /** Grid density steps and fast-scroller year ticks. */
    SegmentTick,

    /** Successful pairing or QR detection. */
    Confirm,

    /** Invalid code. */
    Reject
}

public fun interface ApexHaptics {
    public fun perform(haptic: ApexHaptic)
}

/** Uses [View.performHapticFeedback], which honors the system haptics setting (no ignore flags). */
internal class ViewHaptics(private val view: View) : ApexHaptics {
    override fun perform(haptic: ApexHaptic) {
        val constant = when (haptic) {
            ApexHaptic.LongPress -> HapticFeedbackConstants.LONG_PRESS

            ApexHaptic.SegmentTick ->
                if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK

            ApexHaptic.Confirm ->
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY

            ApexHaptic.Reject ->
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(constant)
    }
}

/** Override in tests to record haptics. `null` means: use the current view. */
public val LocalApexHaptics: androidx.compose.runtime.ProvidableCompositionLocal<ApexHaptics?> =
    staticCompositionLocalOf { null }

@Composable
@ReadOnlyComposable
public fun apexHaptics(): ApexHaptics = LocalApexHaptics.current ?: ViewHaptics(LocalView.current)
