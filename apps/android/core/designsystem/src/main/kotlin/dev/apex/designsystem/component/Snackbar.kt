package dev.apex.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.apex.designsystem.generated.ApexIcons
import dev.apex.designsystem.theme.ApexElevation
import dev.apex.designsystem.theme.ApexShapes
import dev.apex.designsystem.theme.ApexTheme
import dev.apex.designsystem.theme.apexShadow
import dev.apex.strings.R as StringsR
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

public enum class ApexSnackbarResult { Dismissed, ActionPerformed }

public enum class ApexSnackbarTone { Neutral, Success, Danger }

/** One visible message. Resolve it with [performAction] or [dismiss]. */
@Stable
public class ApexSnackbarData internal constructor(
    public val message: String,
    public val actionLabel: String?,
    public val durationMillis: Long,
    public val tone: ApexSnackbarTone,
    private val continuation: CancellableContinuation<ApexSnackbarResult>?
) {
    public fun performAction() {
        if (continuation?.isActive == true) continuation.resume(ApexSnackbarResult.ActionPerformed)
    }

    public fun dismiss() {
        if (continuation?.isActive == true) continuation.resume(ApexSnackbarResult.Dismissed)
    }
}

/**
 * Queue of snackbars, one at a time. Undo messages stay [UNDO_DURATION_MS] (6 s, product/android.md §1.5); others
 * [DEFAULT_DURATION_MS]. Both are stretched by the system's accessibility timeout when the user asked for more time.
 */
@Stable
public class ApexSnackbarHostState {
    private val mutex = Mutex()

    public var current: ApexSnackbarData? by mutableStateOf(null)
        private set

    public suspend fun show(
        message: String,
        actionLabel: String? = null,
        durationMillis: Long = if (actionLabel != null) UNDO_DURATION_MS else DEFAULT_DURATION_MS,
        tone: ApexSnackbarTone = ApexSnackbarTone.Neutral
    ): ApexSnackbarResult = mutex.withLock {
        try {
            suspendCancellableCoroutine { cont -> current = ApexSnackbarData(message, actionLabel, durationMillis, tone, cont) }
        } finally {
            current = null
        }
    }

    /** "Se movió a la Papelera · Deshacer". Returns true when the person tapped the undo action. */
    public suspend fun showUndo(message: String, undoLabel: String): Boolean =
        show(message, actionLabel = undoLabel) == ApexSnackbarResult.ActionPerformed

    public companion object {
        public const val UNDO_DURATION_MS: Long = 6_000
        public const val DEFAULT_DURATION_MS: Long = 4_000
    }
}

/** Static data for previews and screenshots. */
internal fun apexSnackbarPreviewData(
    message: String,
    actionLabel: String?,
    tone: ApexSnackbarTone = ApexSnackbarTone.Neutral
): ApexSnackbarData = ApexSnackbarData(message, actionLabel, ApexSnackbarHostState.DEFAULT_DURATION_MS, tone, continuation = null)

@Composable
internal fun ApexSnackbar(data: ApexSnackbarData, modifier: Modifier = Modifier) {
    val c = ApexTheme.colors
    val (icon, tint) = when (data.tone) {
        ApexSnackbarTone.Neutral -> null to c.inkMuted
        ApexSnackbarTone.Success -> ApexIcons.CircleCheck to c.successInk
        ApexSnackbarTone.Danger -> ApexIcons.CircleAlert to c.dangerInk
    }
    Row(
        modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .apexShadow(ApexElevation.Lg, ApexShapes.lg)
            .clip(ApexShapes.lg)
            .background(c.raised)
            .border(1.dp, c.line, ApexShapes.lg)
            .semantics { liveRegion = if (data.tone == ApexSnackbarTone.Danger) LiveRegionMode.Assertive else LiveRegionMode.Polite }
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) ApexIcon(icon, contentDescription = null, tint = tint)
        Text(data.message, color = c.ink, style = ApexTheme.typography.body, modifier = Modifier.weight(1f).padding(vertical = 14.dp))
        if (data.actionLabel != null) {
            ApexTextAction(data.actionLabel, onClick = data::performAction)
        }
        ApexIconButton(ApexIcons.X, stringResource(StringsR.string.ds_dismiss), onClick = data::dismiss, dense = true)
    }
}

/** Accent text action used inside snackbars and section headers. */
@Composable
public fun ApexTextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = ApexTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(ApexShapes.md)
            .clickable(interaction, ripple(), role = Role.Button, onClick = onClick)
            .apexFocusRing(interaction, ApexShapes.md)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = c.accentInk, style = ApexTheme.typography.labelStrong)
    }
}

/**
 * Hosts [ApexSnackbarHostState] above the navigation bar / FAB. Slides up (fade with reduced motion) and
 * dismisses itself after the duration, extended by the accessibility timeout.
 */
@Composable
public fun ApexSnackbarHost(hostState: ApexSnackbarHostState, modifier: Modifier = Modifier) {
    val current = hostState.current
    val accessibility = LocalAccessibilityManager.current
    // Keeps the last message on screen while it animates out.
    val lastShown = remember { mutableStateOf<ApexSnackbarData?>(null) }
    SideEffect { if (current != null) lastShown.value = current }
    val shown = current ?: lastShown.value
    LaunchedEffect(current) {
        if (current != null) {
            val timeout = accessibility?.calculateRecommendedTimeoutMillis(
                current.durationMillis,
                containsIcons = true,
                containsText = true,
                containsControls = current.actionLabel != null
            ) ?: current.durationMillis
            delay(timeout)
            current.dismiss()
        }
    }
    val motion = ApexTheme.motion
    Box(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(visible = current != null, enter = motion.slideUpIn, exit = motion.slideDownOut) {
            shown?.let { ApexSnackbar(it) }
        }
    }
}
