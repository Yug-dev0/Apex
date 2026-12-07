package dev.apex.designsystem

import androidx.activity.ComponentActivity
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.apex.designsystem.component.AvatarStatus
import dev.apex.designsystem.component.ApexButton
import dev.apex.designsystem.component.ApexButtonSize
import dev.apex.designsystem.component.ApexDialog
import dev.apex.designsystem.component.ApexFilterChip
import dev.apex.designsystem.component.ApexIconButton
import dev.apex.designsystem.component.ApexNavItem
import dev.apex.designsystem.component.ApexNavigationSuite
import dev.apex.designsystem.component.ApexSheet
import dev.apex.designsystem.component.ApexSnackbarHost
import dev.apex.designsystem.component.ApexSnackbarHostState
import dev.apex.designsystem.component.ApexTestTags
import dev.apex.designsystem.component.ApexTextField
import dev.apex.designsystem.component.CodeField
import dev.apex.designsystem.component.CrockfordCode
import dev.apex.designsystem.component.FloatingAction
import dev.apex.designsystem.component.FloatingActionBar
import dev.apex.designsystem.component.SasEmojiRow
import dev.apex.designsystem.component.SegmentOption
import dev.apex.designsystem.component.SegmentedButtons
import dev.apex.designsystem.component.StatusAvatar
import dev.apex.designsystem.component.Thumbnail
import dev.apex.designsystem.component.apexLoaderAnimatedVector
import dev.apex.designsystem.generated.ApexIcons
import dev.apex.designsystem.generated.ApexNavIcons
import dev.apex.designsystem.theme.ApexHaptic
import dev.apex.designsystem.theme.ApexHaptics
import dev.apex.designsystem.theme.ApexTheme
import dev.apex.designsystem.theme.LocalApexHaptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "es-w411dp-h900dp")
class PrimitiveBehaviorTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val haptics = mutableListOf<ApexHaptic>()

    private fun setApex(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalApexHaptics provides ApexHaptics { haptics += it }) {
                ApexTheme(darkTheme = false) { content() }
            }
        }
    }

    /** Writes test state on the UI thread and publishes it before the next frame. */
    private fun update(block: () -> Unit) {
        compose.runOnUiThread {
            block()
            Snapshot.sendApplyNotifications()
        }
    }

    // ---- CodeField -------------------------------------------------------------------------------------------

    @Test
    fun codeFieldGroupsWithDashesAndKeepsNormalizedState() {
        val state = TextFieldState()
        setApex { CodeField(state, "Código de vinculación") }
        compose.onNodeWithContentDescription("Código de vinculación").performTextInput("7kq2m9x")
        compose.runOnIdle { assertEquals("7KQ2M9X", state.text.toString()) }
        compose.onNodeWithContentDescription("Código de vinculación").assert(hasText("7KQ2-M9X"))
        compose.onNodeWithContentDescription("Código de vinculación")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "7 de 12 caracteres"))
    }

    @Test
    fun codeFieldAcceptsPastedCodesAndLinksAndCompletesOnce() {
        val state = TextFieldState()
        val completed = mutableListOf<String>()
        setApex { CodeField(state, "Código", onComplete = { completed += it }) }
        val node = compose.onNodeWithContentDescription("Código")
        node.performTextReplacement("https://apex.example/join#v=1&c=7kq2-m9xw-d4ph")
        compose.runOnIdle { assertEquals("7KQ2M9XWD4PH", state.text.toString()) }
        node.assert(hasText("7KQ2-M9XW-D4PH"))
        node.performTextReplacement("apex://join?v=1&c=ABCD-EFGH-JKMN")
        compose.runOnIdle { assertEquals(listOf("7KQ2M9XWD4PH", "ABCDEFGHJKMN"), completed) }
        node.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Código completo"))
    }

    @Test
    fun codeFieldNormalizesCrockfordAndCapsLength() {
        val state = TextFieldState()
        setApex { CodeField(state, "Código") }
        val node = compose.onNodeWithContentDescription("Código")
        node.performTextInput("iLoU-o")
        compose.runOnIdle { assertEquals("1100", state.text.toString()) }
        node.performTextReplacement("0123456789ABCDEFGHJK")
        compose.runOnIdle { assertEquals(CrockfordCode.PAIRING_LENGTH, state.text.length) }
    }

    @Test
    fun codeFieldErrorIsAnnouncedAndPlaysReject() {
        var error by mutableStateOf<String?>(null)
        setApex { CodeField(TextFieldState("7KQ2M9XWD4PA"), "Código", error = error) }
        compose.runOnIdle { assertTrue(haptics.isEmpty()) }
        error = "El código no coincide."
        compose.onNodeWithContentDescription("Código")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "El código no coincide."))
        compose.runOnIdle { assertEquals(listOf(ApexHaptic.Reject), haptics) }
    }

    @Test
    fun fieldErrorIsAnAssertiveLiveRegionSoAutoSubmittedCodesAnnounceIt() {
        var error by mutableStateOf<String?>(null)
        setApex { CodeField(TextFieldState("7KQ2M9XWD4PA"), "Código", hint = "Lo ves en tu computador", error = error) }
        val message = compose.onNodeWithTag(ApexTestTags.FieldMessage)
        message.assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive))
        message.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        update { error = "El código no coincide." }
        message.assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("El código no coincide.")))
        message.assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive))
    }

    // ---- SAS, avatar -----------------------------------------------------------------------------------------

    @Test
    fun sasEmojiRowIsOneSentenceForTalkBack() {
        setApex { SasEmojiRow(listOf("🐶", "🔑", "🌵", "🎈")) }
        compose.onNodeWithContentDescription("Emojis de verificación: 🐶 🔑 🌵 🎈")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Image))
        compose.onAllNodesWithText("🐶").assertCountEquals(0)
    }

    @Test
    fun statusAvatarReadsNameAndEveryState() {
        var status by mutableStateOf(AvatarStatus.Idle)
        var progress by mutableStateOf<Float?>(null)
        var clicks = 0
        setApex { StatusAvatar("Ana", status, onClick = { clicks++ }, progress = progress) }
        val expected = mapOf(
            AvatarStatus.Idle to "Todo al día",
            AvatarStatus.Syncing to "Sincronizando",
            AvatarStatus.Attention to "Algo necesita tu atención",
            AvatarStatus.Offline to "Sin conexión",
            AvatarStatus.Paused to "Respaldo en pausa"
        )
        for ((s, text) in expected) {
            status = s
            compose.onNodeWithContentDescription("Cuenta y actividad de Ana. $text").assertExists()
        }
        status = AvatarStatus.Syncing
        progress = 0.42f
        compose.onNodeWithContentDescription("Sincronizando, 42", substring = true)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    // ---- Thumbnail ---------------------------------------------------------------------------------------------

    @Test
    fun thumbnailShowsPlaceholderThenFadesTheImageIn() {
        var painter by mutableStateOf<Painter?>(null)
        compose.mainClock.autoAdvance = false
        setApex { Thumbnail(painter, "Foto", Modifier.width(96.dp)) }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag(ApexTestTags.ThumbnailPlaceholder, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(ApexTestTags.ThumbnailImage, useUnmergedTree = true).assertDoesNotExist()

        update { painter = ColorPainter(Color.Gray) }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(64)
        // Mid-fade: the image is drawn over the placeholder.
        compose.onNodeWithTag(ApexTestTags.ThumbnailImage, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(ApexTestTags.ThumbnailPlaceholder, useUnmergedTree = true).assertExists()

        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithTag(ApexTestTags.ThumbnailPlaceholder, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun cachedThumbnailAppearsWithoutFade() {
        compose.mainClock.autoAdvance = false
        setApex { Thumbnail(ColorPainter(Color.Gray), "Foto", Modifier.width(96.dp)) }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag(ApexTestTags.ThumbnailImage, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(ApexTestTags.ThumbnailPlaceholder, useUnmergedTree = true).assertDoesNotExist()
    }

    // ---- Floating action bar -----------------------------------------------------------------------------------

    @Test
    fun floatingActionBarSlidesInRunsActionsAndCloses() {
        var visible by mutableStateOf(false)
        val events = mutableListOf<String>()
        setApex {
            FloatingActionBar(
                visible = visible,
                actions = listOf(
                    FloatingAction(ApexIcons.Share2, "Compartir", { events += "share" }),
                    FloatingAction(ApexIcons.Trash2, "Eliminar", { events += "delete" }, destructive = true)
                ),
                overflow = listOf(FloatingAction(ApexIcons.Send, "Enviar por Telegram…", { events += "telegram" })),
                onClose = { events += "close" },
                title = "2 seleccionados"
            )
        }
        compose.onNodeWithTag(ApexTestTags.FloatingActionBar).assertDoesNotExist()
        visible = true
        compose.onNodeWithTag(ApexTestTags.FloatingActionBar).assertExists()
        compose.onNodeWithContentDescription("Eliminar").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithContentDescription("Más opciones").performClick()
        compose.onNodeWithText("Enviar por Telegram…").performClick()
        compose.onNodeWithContentDescription("Cancelar selección").performClick()
        compose.runOnIdle { assertEquals(listOf("delete", "telegram", "close"), events) }
        visible = false
        compose.onNodeWithTag(ApexTestTags.FloatingActionBar).assertDoesNotExist()
    }

    @Test
    fun floatingActionBarShowsOnlyTheCountWhenTheTitleDoesNotFit() {
        var scale by mutableStateOf(1f)
        var actions by mutableStateOf(1)
        setApex {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                Box(Modifier.width(411.dp)) {
                    FloatingActionBar(
                        visible = true,
                        actions = List(actions) { FloatingAction(ApexIcons.Share2, "Acción $it", {}) },
                        overflow = listOf(FloatingAction(ApexIcons.Send, "Enviar", {})),
                        onClose = {},
                        title = "2 seleccionados",
                        compactTitle = "2"
                    )
                }
            }
        }
        compose.onNodeWithText("2 seleccionados").assertExists()
        update {
            scale = 2f
            actions = 4
        }
        compose.onNodeWithText("2").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("2 seleccionados")))
        compose.onAllNodesWithText("2 seleccionados").assertCountEquals(0)
    }

    // ---- Snackbar ------------------------------------------------------------------------------------------------

    @Test
    fun undoSnackbarStaysSixSecondsThenDismisses() {
        val host = ApexSnackbarHostState()
        lateinit var scope: CoroutineScope
        var undone: Boolean? = null
        compose.mainClock.autoAdvance = false
        setApex {
            scope = rememberCoroutineScope()
            ApexSnackbarHost(host)
        }
        compose.runOnIdle { scope.launch { undone = host.showUndo("Se movió a la Papelera", "Deshacer") } }
        compose.mainClock.advanceTimeBy(5_800)
        compose.onNodeWithText("Se movió a la Papelera").assertExists()
        compose.onNodeWithText("Deshacer").assertExists()
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithText("Se movió a la Papelera").assertDoesNotExist()
        compose.runOnIdle { assertEquals(false, undone) }
    }

    @Test
    fun undoActionResolvesTheSnackbar() {
        val host = ApexSnackbarHostState()
        lateinit var scope: CoroutineScope
        var undone: Boolean? = null
        setApex {
            scope = rememberCoroutineScope()
            ApexSnackbarHost(host)
        }
        compose.runOnIdle { scope.launch { undone = host.showUndo("Se movió a la Papelera", "Deshacer") } }
        compose.onNodeWithText("Deshacer").performClick()
        compose.runOnIdle { assertEquals(true, undone) }
        compose.onNodeWithText("Se movió a la Papelera").assertDoesNotExist()
        assertEquals(6_000L, ApexSnackbarHostState.UNDO_DURATION_MS)
    }

    // ---- Targets, buttons, selection --------------------------------------------------------------------------

    @Test
    fun denseControlsAcceptTouchesAcrossFortyEightDp() {
        // 40 dp visuals (36 dp for chips) must still take a tap 3 dp outside their drawn edge.
        val clicks = mutableListOf<String>()
        setApex {
            androidx.compose.foundation.layout.Column(
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp)
            ) {
                ApexButton("Guardar", { clicks += "button" }, size = ApexButtonSize.Small)
                ApexIconButton(ApexIcons.EllipsisVertical, "Más opciones", { clicks += "icon" }, dense = true)
                ApexFilterChip("Fotos", selected = false, onSelectedChange = { clicks += "chip" })
            }
        }
        for (node in listOf(
            compose.onNodeWithText("Guardar"),
            compose.onNodeWithContentDescription("Más opciones"),
            compose.onNodeWithText("Fotos")
        )) {
            node.performTouchInput { click(androidx.compose.ui.geometry.Offset(centerX, -3.dp.toPx())) }
        }
        compose.runOnIdle { assertEquals(listOf("button", "icon", "chip"), clicks) }
    }

    @Test
    fun loadingButtonIsBusyAndNotClickable() {
        var clicks = 0
        setApex { ApexButton("Subir archivos", { clicks++ }, loading = true) }
        compose.onNodeWithText("Subir archivos")
            .assertIsNotEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Cargando…"))
            .performClick()
        compose.runOnIdle { assertEquals(0, clicks) }
    }

    @Test
    fun segmentedButtonsAreARadioGroupWithTickHaptic() {
        var selected by mutableStateOf("grid")
        setApex {
            SegmentedButtons(
                listOf(SegmentOption("grid", "Cuadrícula"), SegmentOption("list", "Lista")),
                selected = selected,
                onSelect = { selected = it },
                tickHaptic = true
            )
        }
        compose.onNodeWithText("Cuadrícula").assertIsSelected()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        compose.onNodeWithText("Lista").performClick().assertIsSelected()
        compose.runOnIdle { assertEquals(listOf(ApexHaptic.SegmentTick), haptics) }
    }

    @Test
    fun iconButtonTooltipAnchorIsNotASecondFocusStop() {
        setApex { ApexIconButton(ApexIcons.Share2, "Compartir", {}) }
        // Exactly one actionable node: the tooltip anchor must not add an unlabeled one for TalkBack / Switch Access.
        compose.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick).or(SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick))
        )
            .assertCountEquals(1)
        compose.onNodeWithContentDescription("Compartir")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
    }

    @Test
    fun iconButtonShowsItsTooltipOnLongPress() {
        setApex { ApexIconButton(ApexIcons.Share2, "Compartir", {}) }
        compose.onNodeWithContentDescription("Compartir").performTouchInput { longClick() }
        compose.onNodeWithText("Compartir").assertExists()
    }

    @Test
    fun secureFieldTogglesVisibility() {
        setApex { ApexTextField(TextFieldState("secreto"), "Contraseña", secure = true) }
        compose.onNodeWithContentDescription("Mostrar contraseña").performClick()
        compose.onNodeWithContentDescription("Ocultar contraseña").assertExists()
    }

    // ---- Navigation, overlays ------------------------------------------------------------------------------------

    @Test
    fun navigationSuiteUsesBarOnCompactAndRailOnWideAndReportsReselect() {
        var width by mutableStateOf(400)
        val events = mutableListOf<String>()
        setApex {
            Box(Modifier.requiredWidth(width.dp)) {
                ApexNavigationSuite(
                    listOf(
                        ApexNavItem("photos", "Fotos", ApexNavIcons.Images),
                        ApexNavItem("files", "Archivos", ApexNavIcons.FolderClosed)
                    ),
                    selectedKey = "photos",
                    onSelect = { events += "select:$it" },
                    onReselect = { events += "reselect:$it" }
                ) {}
            }
        }
        compose.onNodeWithTag(ApexTestTags.NavigationBar).assertExists()
        compose.onNodeWithText("Fotos").assertIsSelected().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        compose.onNodeWithText("Archivos").performClick()
        compose.onNodeWithText("Fotos").performClick()
        compose.runOnIdle { assertEquals(listOf("select:files", "reselect:photos"), events) }
        width = 700
        compose.onNodeWithTag(ApexTestTags.NavigationRail).assertExists()
        compose.onNodeWithTag(ApexTestTags.NavigationBar).assertDoesNotExist()
    }

    @Test
    fun sheetDismissesWithBack() {
        // Material's ModalBottomSheet registers the predictive-back handler (scale + dismiss); back must close it.
        var open by mutableStateOf(true)
        setApex { if (open) ApexSheet(onDismissRequest = { open = false }, title = "Cuenta y actividad") {} }
        compose.onNodeWithText("Cuenta y actividad").assertExists()
        Espresso.pressBack()
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(false, open) }
        compose.onNodeWithText("Cuenta y actividad").assertDoesNotExist()
    }

    @Test
    fun destructiveDialogConfirmsAndCancels() {
        val events = mutableListOf<String>()
        setApex {
            ApexDialog(
                title = "¿Quitar este dispositivo?",
                consequence = "Dejará de sincronizar.",
                confirmLabel = "Quitar dispositivo",
                onConfirm = { events += "confirm" },
                onDismissRequest = { events += "dismiss" }
            )
        }
        compose.onNodeWithText("Dejará de sincronizar.").assertExists()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Quitar dispositivo").performClick()
        compose.runOnIdle { assertEquals(listOf("dismiss", "confirm"), events) }
    }

    @OptIn(ExperimentalAnimationGraphicsApi::class)
    @Test
    fun loaderAnimatedVectorLoadsForTheSplash() {
        var viewport = 0f
        var duration = 0
        setApex {
            val avd = apexLoaderAnimatedVector()
            viewport = avd.imageVector.viewportWidth
            duration = avd.totalDuration
        }
        // 108-unit adaptive/splash canvas; the cells loop forever (repeatCount infinite).
        compose.runOnIdle {
            assertEquals(108f, viewport)
            assertEquals(Int.MAX_VALUE, duration)
        }
    }
}
