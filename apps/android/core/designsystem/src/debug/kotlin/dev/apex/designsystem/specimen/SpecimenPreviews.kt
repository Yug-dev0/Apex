package dev.apex.designsystem.specimen

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.apex.designsystem.theme.ApexTheme

/** Light, dark, 200 % font, compact and expanded widths (design-system/android.md §9). */
@Preview(name = "Light", widthDp = 411)
@Preview(name = "Dark", widthDp = 411, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Font 200 %", widthDp = 411, fontScale = 2f)
@Preview(name = "Compact", widthDp = 320)
@Preview(name = "Expanded", widthDp = 840)
public annotation class ApexPreviews

/** Renders one specimen on the `surface` compartment of the current theme. */
@Composable
public fun SpecimenFrame(dark: Boolean = isSystemInDarkTheme(), reducedMotion: Boolean = false, content: @Composable () -> Unit) {
    ApexTheme(darkTheme = dark, reducedMotion = reducedMotion) {
        Box(Modifier.background(ApexTheme.colors.surface)) { content() }
    }
}

@Composable
private fun SpecimenPreview(name: String) {
    SpecimenFrame { ApexSpecimens.first { it.name == name }.content() }
}

@ApexPreviews
@Composable
private fun BrandPreview() = SpecimenPreview("brand")

@ApexPreviews
@Composable
private fun LoaderPreview() = SpecimenPreview("loader")

@ApexPreviews
@Composable
private fun TopBarPreview() = SpecimenPreview("top-bar")

@ApexPreviews
@Composable
private fun StatusAvatarPreview() = SpecimenPreview("status-avatar")

@ApexPreviews
@Composable
private fun NavigationBarPreview() = SpecimenPreview("navigation-bar")

@ApexPreviews
@Composable
private fun NavigationRailPreview() = SpecimenPreview("navigation-rail")

@ApexPreviews
@Composable
private fun ButtonVariantsPreview() = SpecimenPreview("button-variants")

@ApexPreviews
@Composable
private fun ButtonStatesPreview() = SpecimenPreview("button-states")

@ApexPreviews
@Composable
private fun IconButtonPreview() = SpecimenPreview("icon-button")

@ApexPreviews
@Composable
private fun FabPreview() = SpecimenPreview("fab")

@ApexPreviews
@Composable
private fun TextFieldPreview() = SpecimenPreview("text-field")

@ApexPreviews
@Composable
private fun CodeFieldPreview() = SpecimenPreview("code-field")

@ApexPreviews
@Composable
private fun SegmentedPreview() = SpecimenPreview("segmented")

@ApexPreviews
@Composable
private fun ChipsPreview() = SpecimenPreview("chips")

@ApexPreviews
@Composable
private fun SheetPreview() = SpecimenPreview("sheet")

@ApexPreviews
@Composable
private fun DialogPreview() = SpecimenPreview("dialog")

@ApexPreviews
@Composable
private fun CalloutPreview() = SpecimenPreview("callout")

@ApexPreviews
@Composable
private fun AttentionCardPreview() = SpecimenPreview("attention-card")

@ApexPreviews
@Composable
private fun BadgePreview() = SpecimenPreview("badge")

@ApexPreviews
@Composable
private fun ProgressPreview() = SpecimenPreview("progress")

@ApexPreviews
@Composable
private fun EmptyStatePreview() = SpecimenPreview("empty-state")

@ApexPreviews
@Composable
private fun ErrorStatePreview() = SpecimenPreview("error-state")

@ApexPreviews
@Composable
private fun ThumbnailPreview() = SpecimenPreview("thumbnail")

@ApexPreviews
@Composable
private fun FloatingActionBarPreview() = SpecimenPreview("floating-action-bar")

@ApexPreviews
@Composable
private fun SnackbarPreview() = SpecimenPreview("snackbar")

@ApexPreviews
@Composable
private fun SasEmojiPreview() = SpecimenPreview("sas-emoji")

@ApexPreviews
@Composable
private fun QrPreview() = SpecimenPreview("qr")

@ApexPreviews
@Composable
private fun KindIconPreview() = SpecimenPreview("kind-icon")

@ApexPreviews
@Composable
private fun ListRowPreview() = SpecimenPreview("list-row")

@ApexPreviews
@Composable
private fun SectionHeaderPreview() = SpecimenPreview("section-header")

@ApexPreviews
@Composable
private fun SettingsRowPreview() = SpecimenPreview("settings-row")

@ApexPreviews
@Composable
private fun IconsPreview() = SpecimenPreview("icons")

@ApexPreviews
@Composable
private fun TypographyPreview() = SpecimenPreview("typography")

@ApexPreviews
@Composable
private fun PalettePreview() = SpecimenPreview("palette")
