package dev.apex.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.apex.designsystem.theme.ApexColors
import dev.apex.designsystem.theme.ApexElevation
import dev.apex.designsystem.theme.ApexShapes
import dev.apex.designsystem.theme.ApexTheme
import dev.apex.designsystem.theme.apexShadow
import dev.apex.strings.R as StringsR

/** One `Primary` per zone. Destructive actions use `Danger` and a sheet or dialog that states the consequence. */
public enum class ApexButtonVariant { Primary, Secondary, Ghost, Danger, DangerGhost }

/** Visual heights; every size keeps a 48 dp touch target. */
public enum class ApexButtonSize(internal val height: Dp, internal val padding: Dp, internal val icon: Dp) {
    Small(40.dp, 14.dp, 18.dp),
    Medium(48.dp, 18.dp, 20.dp),
    Large(56.dp, 24.dp, 20.dp)
}

internal data class ButtonColors(val container: Color, val content: Color, val border: Color?)

/**
 * Pressed fills use the `-hover` tokens only in light mode, where they darken. In dark mode they lighten and white text
 * would drop below 4.5:1 (accent-hover 4.1:1, danger-hover 3.8:1), so the ripple alone marks the press.
 */
internal fun buttonColors(variant: ApexButtonVariant, c: ApexColors, pressed: Boolean, dark: Boolean): ButtonColors = when (variant) {
    ApexButtonVariant.Primary -> ButtonColors(if (pressed && !dark) c.accentHover else c.accent, c.onAccent, null)
    ApexButtonVariant.Secondary -> ButtonColors(if (pressed) c.subtle else c.raised, c.ink, if (pressed) c.lineStrong else c.line)
    ApexButtonVariant.Ghost -> ButtonColors(Color.Transparent, if (pressed) c.ink else c.inkMuted, null)
    ApexButtonVariant.Danger -> ButtonColors(if (pressed && !dark) c.dangerHover else c.danger, c.onDanger, null)
    ApexButtonVariant.DangerGhost -> ButtonColors(if (pressed) c.dangerSoft else Color.Transparent, c.dangerInk, null)
}

/**
 * Apex button. Labels are verbs ("Subir archivos"), never "OK". While [loading] the button is busy: it keeps its
 * label, shows a ring instead of the leading icon, ignores taps and announces [loadingLabel].
 */
// Variant x state color matrix; splitting it hides the token mapping.
@Suppress("CyclomaticComplexMethod")
@Composable
public fun ApexButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ApexButtonVariant = ApexButtonVariant.Secondary,
    size: ApexButtonSize = ApexButtonSize.Medium,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingLabel: String = stringResource(StringsR.string.ds_loading)
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = ApexTheme.motion
    val target = buttonColors(variant, ApexTheme.colors, pressed, ApexTheme.isDark)
    val container by animateColorAsState(target.container, motion.color(), label = "button-container")
    val content by animateColorAsState(target.content, motion.color(), label = "button-content")
    val pressScale by animateFloatAsState(if (pressed && !motion.reduced) 0.98f else 1f, motion.color(), label = "button-press")
    val shape = if (size == ApexButtonSize.Small) ApexShapes.md else ApexShapes.control
    val active = enabled && !loading
    val elevation = when (variant) {
        ApexButtonVariant.Secondary -> ApexElevation.Xs
        ApexButtonVariant.Primary, ApexButtonVariant.Danger -> ApexElevation.Sm
        else -> ApexElevation.None
    }

    Box(
        modifier
            .minimumInteractiveComponentSize()
            .semantics { if (loading) stateDescription = loadingLabel }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .then(if (enabled && elevation != ApexElevation.None) Modifier.apexShadow(elevation, shape) else Modifier)
            .clip(shape)
            .background(container)
            .then(target.border?.let { Modifier.border(BorderStroke(1.dp, it), shape) } ?: Modifier)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                enabled = active,
                role = Role.Button,
                onClick = onClick
            )
            .apexFocusRing(interaction, shape)
            .heightIn(min = size.height)
            .defaultMinSize(minWidth = size.height)
            .padding(PaddingValues(horizontal = size.padding)),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides content) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    loading -> ProgressRing(progress = null, size = size.icon, strokeWidth = 2.dp, color = content, label = null)
                    leadingIcon != null -> ApexIcon(leadingIcon, contentDescription = null, size = size.icon)
                }
                Text(
                    text,
                    style = if (size == ApexButtonSize.Large) ApexTheme.typography.bodyStrong else ApexTheme.typography.label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                if (trailingIcon != null) ApexIcon(trailingIcon, contentDescription = null, size = size.icon)
            }
        }
    }
}

public enum class ApexIconButtonVariant { Ghost, Secondary, Accent, Overlay }

/**
 * Icon-only control: always has [contentDescription] and a long-press/hover tooltip with the same text.
 * [dense] draws a 40 dp visual inside the 48 dp touch target.
 */
// Variant x state color matrix; splitting it hides the token mapping.
@Suppress("CyclomaticComplexMethod")
@Composable
public fun ApexIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ApexIconButtonVariant = ApexIconButtonVariant.Ghost,
    dense: Boolean = false,
    enabled: Boolean = true,
    selected: Boolean = false,
    tint: Color = Color.Unspecified
) {
    val c = ApexTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val (container, content) = when (variant) {
        ApexIconButtonVariant.Ghost -> (
            if (selected) {
                c.accentSoft
            } else if (pressed) {
                c.pressed
            } else {
                Color.Transparent
            }
            ) to
            (
                if (selected) {
                    c.accentInk
                } else if (pressed) {
                    c.ink
                } else {
                    c.inkMuted
                }
                )

        ApexIconButtonVariant.Secondary -> (if (pressed) c.subtle else c.raised) to c.ink

        ApexIconButtonVariant.Accent -> (if (pressed) c.accentSoftHover else c.accentSoft) to c.accentInk

        ApexIconButtonVariant.Overlay -> c.black.copy(alpha = if (pressed) 0.55f else 0.4f) to c.white
    }
    val animatedContainer by animateColorAsState(container, ApexTheme.motion.color(), label = "icon-button")
    val visual = if (dense) 40.dp else 48.dp
    ApexTooltip(contentDescription, modifier) {
        Box(
            Modifier
                .minimumInteractiveComponentSize()
                .size(visual)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .clip(ApexShapes.full)
                .background(animatedContainer)
                .then(if (variant == ApexIconButtonVariant.Secondary) Modifier.border(1.dp, c.line, ApexShapes.full) else Modifier)
                .clickable(interaction, ripple(), enabled = enabled, role = Role.Button, onClickLabel = null, onClick = onClick)
                .semantics { if (selected) this.selected = true }
                .apexFocusRing(interaction, ApexShapes.full),
            contentAlignment = Alignment.Center
        ) {
            ApexIcon(
                icon,
                contentDescription = contentDescription,
                tint = if (tint != Color.Unspecified) tint else content,
                size = if (dense) ApexIconSize.Standard else ApexIconSize.Large
            )
        }
    }
}

/** The extended floating action button (`+ Nuevo` in Archivos). Collapses to the icon when [expanded] is false. */
@Composable
public fun ApexFab(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = true
) {
    val c = ApexTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val container by animateColorAsState(
        if (pressed &&
            !ApexTheme.isDark
        ) {
            c.accentHover
        } else {
            c.accent
        },
        ApexTheme.motion.color(),
        label = "fab"
    )
    Box(
        modifier
            .apexShadow(ApexElevation.Lg, ApexShapes.lg)
            .clip(ApexShapes.lg)
            .background(container)
            .clickable(interaction, ripple(color = c.onAccent), role = Role.Button, onClick = onClick)
            .semantics { if (!expanded) contentDescription = text }
            .apexFocusRing(interaction, ApexShapes.lg)
            .heightIn(min = 56.dp)
            .defaultMinSize(minWidth = 56.dp)
            .padding(horizontal = if (expanded) 20.dp else 16.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides c.onAccent) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                ApexIcon(icon, contentDescription = null, size = ApexIconSize.Large)
                if (expanded) Text(text, style = ApexTheme.typography.bodyStrong, maxLines = 1)
            }
        }
    }
}

internal const val DISABLED_ALPHA = 0.45f
