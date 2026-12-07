package dev.apex.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.apex.designsystem.generated.ApexColorTokens
import dev.apex.designsystem.generated.ApexShadowTokens
import dev.apex.designsystem.generated.ApexTokens

/** The active palette. Feature code reads colors only through [ApexTheme.colors]. */
public typealias ApexColors = ApexColorTokens

internal val LocalApexColors = staticCompositionLocalOf { ApexTokens.LightColors }
internal val LocalApexShadows = staticCompositionLocalOf { ApexTokens.LightShadows }
internal val LocalApexTypography = staticCompositionLocalOf { ApexTypography.Default }
internal val LocalApexIsDark = staticCompositionLocalOf { false }
internal val LocalApexIsMedia = staticCompositionLocalOf { false }

/**
 * Apex's theme: Material 3 for behavior, every color/type/shape slot filled from Apex tokens.
 * Dynamic color is never used (design-system/android.md §1).
 *
 * @param darkTheme follow the system by default; the app passes the user's Automático/Claro/Oscuro choice.
 * @param reducedMotion `null` reads the system setting (animator duration scale 0 / "remove animations").
 */
@Composable
public fun ApexTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reducedMotion: Boolean? = null,
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) ApexTokens.DarkColors else ApexTokens.LightColors
    val shadows = if (darkTheme) ApexTokens.DarkShadows else ApexTokens.LightShadows
    ApexThemeImpl(colors, shadows, darkTheme, media = false, reducedMotion = reducedMotion, content = content)
}

/** The viewer and video player always use the dark `media` scheme, whatever the app theme (brand.md §14). */
@Composable
public fun ApexMediaTheme(reducedMotion: Boolean? = null, content: @Composable () -> Unit) {
    val colors = remember {
        ApexTokens.DarkColors.copy(
            tray = ApexTokens.media,
            surface = ApexTokens.media,
            raised = ApexTokens.mediaRaised,
            subtle = ApexTokens.mediaRaised,
            sunken = ApexTokens.media
        )
    }
    ApexThemeImpl(colors, ApexTokens.DarkShadows, dark = true, media = true, reducedMotion = reducedMotion, content = content)
}

@Composable
private fun ApexThemeImpl(
    colors: ApexColors,
    shadows: ApexShadowTokens,
    dark: Boolean,
    media: Boolean,
    reducedMotion: Boolean?,
    content: @Composable () -> Unit
) {
    val scheme = remember(colors, dark) { apexColorScheme(colors, dark) }
    val systemReduced = rememberSystemReducedMotion()
    val motion = remember(reducedMotion, systemReduced) { ApexMotion(reduced = reducedMotion ?: systemReduced) }
    val selection =
        remember(colors) { TextSelectionColors(handleColor = colors.accent, backgroundColor = colors.accent.copy(alpha = 0.28f)) }
    MaterialTheme(colorScheme = scheme, typography = ApexTypography.Default.material, shapes = ApexShapes.material) {
        CompositionLocalProvider(
            LocalApexColors provides colors,
            LocalApexShadows provides shadows,
            LocalApexTypography provides ApexTypography.Default,
            LocalApexIsDark provides dark,
            LocalApexIsMedia provides media,
            LocalApexMotion provides motion,
            LocalContentColor provides colors.ink,
            LocalTextSelectionColors provides selection,
            content = content
        )
    }
}

/** Accessors for the current Apex theme. */
public object ApexTheme {
    public val colors: ApexColors
        @Composable @ReadOnlyComposable
        get() = LocalApexColors.current

    public val typography: ApexTypography
        @Composable @ReadOnlyComposable
        get() = LocalApexTypography.current

    public val shadows: ApexShadowTokens
        @Composable @ReadOnlyComposable
        get() = LocalApexShadows.current

    public val motion: ApexMotion
        @Composable @ReadOnlyComposable
        get() = LocalApexMotion.current

    public val isDark: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalApexIsDark.current

    /** True inside [ApexMediaTheme]. */
    public val isMedia: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalApexIsMedia.current
}

/** Corner radii with the nested rule (outer = inner + gap), brand.md §6 + the mobile control exception. */
public object ApexShapes {
    public val xs: RoundedCornerShape = RoundedCornerShape(ApexTokens.Radius.xs)
    public val sm: RoundedCornerShape = RoundedCornerShape(ApexTokens.Radius.sm)
    public val md: RoundedCornerShape = RoundedCornerShape(ApexTokens.Radius.md)

    /** Fields and buttons at 48 dp on phones. */
    public val control: RoundedCornerShape = RoundedCornerShape(ApexTokens.Radius.controlMobile)
    public val lg: RoundedCornerShape = RoundedCornerShape(ApexTokens.Radius.lg)
    public val xl: RoundedCornerShape = RoundedCornerShape(ApexTokens.Radius.xl)
    public val hero: RoundedCornerShape = RoundedCornerShape(ApexTokens.Radius.xxl)
    public val sheet: RoundedCornerShape = RoundedCornerShape(topStart = ApexTokens.Radius.xl, topEnd = ApexTokens.Radius.xl)
    public val full: RoundedCornerShape = RoundedCornerShape(percent = 50)

    internal val material: Shapes = Shapes(
        extraSmall = xs,
        small = sm,
        medium = control,
        large = lg,
        extraLarge = xl
    )
}

/** Maps Apex roles onto every Material 3 slot (design-system/android.md §1 table). */
internal fun apexColorScheme(c: ApexColors, dark: Boolean): ColorScheme {
    // Tertiary and secondary are deliberately neutral: shu is never a Material role.
    val build = if (dark) ::darkScheme else ::lightScheme
    return build(c)
}

private fun lightScheme(c: ApexColors): ColorScheme = lightColorScheme(
    primary = c.accent,
    onPrimary = c.onAccent,
    primaryContainer = c.accentSoft,
    onPrimaryContainer = c.accentInk,
    inversePrimary = ApexTokens.DarkColors.accentInk,
    secondary = c.inkMuted,
    onSecondary = c.raised,
    secondaryContainer = c.accentSoft,
    onSecondaryContainer = c.accentInk,
    tertiary = c.inkMuted,
    onTertiary = c.raised,
    tertiaryContainer = c.sunken,
    onTertiaryContainer = c.ink,
    background = c.tray,
    onBackground = c.ink,
    surface = c.surface,
    onSurface = c.ink,
    surfaceVariant = c.subtle,
    onSurfaceVariant = c.inkMuted,
    surfaceTint = Color.Transparent,
    inverseSurface = c.tooltip,
    inverseOnSurface = c.inkInverse,
    error = c.danger,
    onError = c.onDanger,
    errorContainer = c.dangerSoft,
    onErrorContainer = c.dangerInk,
    outline = c.lineStrong,
    outlineVariant = c.line,
    scrim = c.scrim,
    surfaceBright = c.raised,
    surfaceContainer = c.subtle,
    surfaceContainerHigh = c.raised,
    surfaceContainerHighest = c.raised,
    surfaceContainerLow = c.surface,
    surfaceContainerLowest = c.raised,
    surfaceDim = c.sunken,
    primaryFixed = c.accentSoft,
    primaryFixedDim = c.accentSoftHover,
    onPrimaryFixed = c.accentInk,
    onPrimaryFixedVariant = c.accentInk,
    secondaryFixed = c.subtle,
    secondaryFixedDim = c.sunken,
    onSecondaryFixed = c.ink,
    onSecondaryFixedVariant = c.inkMuted,
    tertiaryFixed = c.subtle,
    tertiaryFixedDim = c.sunken,
    onTertiaryFixed = c.ink,
    onTertiaryFixedVariant = c.inkMuted
)

private fun darkScheme(c: ApexColors): ColorScheme = darkColorScheme(
    primary = c.accent,
    onPrimary = c.onAccent,
    primaryContainer = c.accentSoft,
    onPrimaryContainer = c.accentInk,
    inversePrimary = ApexTokens.LightColors.accentInk,
    secondary = c.inkMuted,
    onSecondary = c.raised,
    secondaryContainer = c.accentSoft,
    onSecondaryContainer = c.accentInk,
    tertiary = c.inkMuted,
    onTertiary = c.raised,
    tertiaryContainer = c.sunken,
    onTertiaryContainer = c.ink,
    background = c.tray,
    onBackground = c.ink,
    surface = c.surface,
    onSurface = c.ink,
    surfaceVariant = c.subtle,
    onSurfaceVariant = c.inkMuted,
    surfaceTint = Color.Transparent,
    inverseSurface = c.tooltip,
    inverseOnSurface = c.inkInverse,
    error = c.danger,
    onError = c.onDanger,
    errorContainer = c.dangerSoft,
    onErrorContainer = c.dangerInk,
    outline = c.lineStrong,
    outlineVariant = c.line,
    scrim = c.scrim,
    surfaceBright = c.raised,
    surfaceContainer = c.subtle,
    surfaceContainerHigh = c.raised,
    surfaceContainerHighest = c.raised,
    surfaceContainerLow = c.surface,
    surfaceContainerLowest = c.raised,
    surfaceDim = c.sunken,
    primaryFixed = c.accentSoft,
    primaryFixedDim = c.accentSoftHover,
    onPrimaryFixed = c.accentInk,
    onPrimaryFixedVariant = c.accentInk,
    secondaryFixed = c.subtle,
    secondaryFixedDim = c.sunken,
    onSecondaryFixed = c.ink,
    onSecondaryFixedVariant = c.inkMuted,
    tertiaryFixed = c.subtle,
    tertiaryFixedDim = c.sunken,
    onTertiaryFixed = c.ink,
    onTertiaryFixedVariant = c.inkMuted
)
