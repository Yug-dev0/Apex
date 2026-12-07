package dev.apex.designsystem.specimen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.painter.BrushPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.apex.designsystem.component.AttentionCard
import dev.apex.designsystem.component.AvatarStatus
import dev.apex.designsystem.component.Badge
import dev.apex.designsystem.component.BadgeSize
import dev.apex.designsystem.component.ApexAnnounce
import dev.apex.designsystem.component.ApexButton
import dev.apex.designsystem.component.ApexButtonSize
import dev.apex.designsystem.component.ApexButtonVariant
import dev.apex.designsystem.component.ApexChip
import dev.apex.designsystem.component.ApexDialogCard
import dev.apex.designsystem.component.ApexFab
import dev.apex.designsystem.component.ApexFavorite
import dev.apex.designsystem.component.ApexFilterChip
import dev.apex.designsystem.component.ApexIcon
import dev.apex.designsystem.component.ApexIconButton
import dev.apex.designsystem.component.ApexIconButtonVariant
import dev.apex.designsystem.component.ApexLoader
import dev.apex.designsystem.component.ApexNavItem
import dev.apex.designsystem.component.ApexNavigationSuite
import dev.apex.designsystem.component.ApexSheetBody
import dev.apex.designsystem.component.ApexSheetHandle
import dev.apex.designsystem.component.ApexSnackbar
import dev.apex.designsystem.component.ApexSnackbarTone
import dev.apex.designsystem.component.ApexTextField
import dev.apex.designsystem.component.ApexTone
import dev.apex.designsystem.component.ApexTopBar
import dev.apex.designsystem.component.BrandLogo
import dev.apex.designsystem.component.BrandMark
import dev.apex.designsystem.component.Callout
import dev.apex.designsystem.component.CalloutTone
import dev.apex.designsystem.component.CodeField
import dev.apex.designsystem.component.CrockfordCode
import dev.apex.designsystem.component.EmptyState
import dev.apex.designsystem.component.ErrorState
import dev.apex.designsystem.component.FileKind
import dev.apex.designsystem.component.FloatingAction
import dev.apex.designsystem.component.FloatingActionBarContent
import dev.apex.designsystem.component.KindIcon
import dev.apex.designsystem.component.ListRow
import dev.apex.designsystem.component.LoadingState
import dev.apex.designsystem.component.NavigationLayout
import dev.apex.designsystem.component.ProgressBar
import dev.apex.designsystem.component.ProgressRing
import dev.apex.designsystem.component.QrMatrix
import dev.apex.designsystem.component.QrView
import dev.apex.designsystem.component.SasEmojiRow
import dev.apex.designsystem.component.SectionHeader
import dev.apex.designsystem.component.SegmentOption
import dev.apex.designsystem.component.SegmentedButtons
import dev.apex.designsystem.component.SettingsRow
import dev.apex.designsystem.component.StatusAvatar
import dev.apex.designsystem.component.StatusDot
import dev.apex.designsystem.component.SwitchRow
import dev.apex.designsystem.component.Thumbnail
import dev.apex.designsystem.component.VideoBadge
import dev.apex.designsystem.component.apexSnackbarPreviewData
import dev.apex.designsystem.component.fileKindLabel
import dev.apex.designsystem.generated.ApexIconCatalog
import dev.apex.designsystem.generated.ApexIcons
import dev.apex.designsystem.generated.ApexNavIcons
import dev.apex.designsystem.theme.ApexShapes
import dev.apex.designsystem.theme.ApexTheme
import dev.apex.strings.R as StringsR

/** A named primitive state group, shared by previews, the kitchen sink and the Roborazzi suite. */
public class Specimen(public val name: String, public val content: @Composable () -> Unit) {
    override fun toString(): String = name
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Flow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

/** A photo-like painter from kind tokens, so screenshots need no image files. */
@Composable
internal fun samplePhotoBrush(seed: Int = 0): Brush {
    val c = ApexTheme.colors
    val pairs = listOf(c.kindVideo to c.kindSheet, c.kindFolder to c.kindSlides, c.kindImage to c.kindDoc, c.kindSheet to c.kindFolder)
    val (a, b) = pairs[seed % pairs.size]
    return Brush.linearGradient(listOf(a, b))
}

@Composable
internal fun samplePhoto(seed: Int = 0): Painter = BrushPainter(samplePhotoBrush(seed))

internal val sampleQr: QrMatrix = QrMatrix.fromRows(
    listOf(
        "111111101011101111111",
        "100000101100101000001",
        "101110100111001011101",
        "101110101010101011101",
        "101110100101101011101",
        "100000101110001000001",
        "111111101010101111111",
        "000000001101100000000",
        "110110111011011011011",
        "010011010110100110100",
        "101101101001011101101",
        "011010010110110010010",
        "110101111010101101011",
        "000000001011001001010",
        "111111100110110110101",
        "100000101011011010010",
        "101110101101100101101",
        "101110100010110110010",
        "101110101101011011101",
        "100000100110101100010",
        "111111101011010110101"
    )
)

@Composable
private fun navItems(): List<ApexNavItem> = listOf(
    ApexNavItem("photos", "Fotos", ApexNavIcons.Images),
    ApexNavItem("files", "Archivos", ApexNavIcons.FolderClosed),
    ApexNavItem("collections", "Colecciones", ApexNavIcons.SquareLibrary)
)

@Composable
private fun Placeholder(height: Int) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height.dp)
            .padding(8.dp)
            .clip(ApexShapes.xl)
            .background(ApexTheme.colors.surface)
    )
}

/** Every primitive of design-system/android.md §8 with its states. */
public val ApexSpecimens: List<Specimen> = listOf(
    Specimen("brand") {
        Group {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                BrandMark(size = 16.dp)
                BrandMark(size = 28.dp)
                BrandMark(size = 48.dp, contentDescription = "Apex")
                BrandLogo()
                BrandLogo(markSize = 40.dp)
            }
        }
    },
    Specimen("loader") {
        Group {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                ApexLoader()
                ApexLoader(size = 56.dp)
            }
            LoadingState()
        }
    },
    Specimen("top-bar") {
        Column(Modifier.background(ApexTheme.colors.tray)) {
            ApexTopBar(
                stringResource(StringsR.string.common_action_search_apex),
                onSearchClick = {},
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0)
            ) { StatusAvatar("Ana Pérez", AvatarStatus.Syncing, onClick = {}, progress = 0.42f) }
            ApexTopBar(
                stringResource(StringsR.string.common_action_search_apex),
                onSearchClick = {},
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0)
            ) { StatusAvatar("Ana Pérez", AvatarStatus.Idle, onClick = {}) }
        }
    },
    Specimen("status-avatar") {
        Group {
            Flow {
                AvatarStatus.entries.forEach { StatusAvatar("Ana Pérez", it, onClick = {}) }
                StatusAvatar("Ana Pérez", AvatarStatus.Syncing, onClick = {}, progress = 0.7f)
                StatusAvatar("Luis", AvatarStatus.Idle, onClick = {}, image = samplePhoto(1))
            }
        }
    },
    Specimen("navigation-bar") {
        Box(Modifier.height(200.dp)) {
            ApexNavigationSuite(navItems(), "photos", {}, layout = NavigationLayout.Bar) { Placeholder(120) }
        }
    },
    Specimen("navigation-rail") {
        Box(Modifier.height(360.dp)) {
            ApexNavigationSuite(
                navItems(),
                "files",
                {},
                layout = NavigationLayout.Rail,
                railHeader = { BrandMark(size = 32.dp) }
            ) { Placeholder(360) }
        }
    },
    Specimen("button-variants") {
        Group {
            ApexButtonVariant.entries.forEach { v ->
                ApexButton(
                    when (v) {
                        ApexButtonVariant.Primary -> "Subir archivos"
                        ApexButtonVariant.Secondary -> "Crear álbum"
                        ApexButtonVariant.Ghost -> "Ahora no"
                        ApexButtonVariant.Danger -> "Eliminar para siempre"
                        ApexButtonVariant.DangerGhost -> "Quitar dispositivo"
                    },
                    onClick = {},
                    variant = v,
                    leadingIcon = if (v == ApexButtonVariant.Primary) ApexIcons.Upload else null
                )
            }
        }
    },
    Specimen("button-states") {
        Group {
            Flow {
                ApexButtonSize.entries.forEach { ApexButton("Guardar", {}, variant = ApexButtonVariant.Primary, size = it) }
            }
            Flow {
                ApexButton("Subiendo…", {}, variant = ApexButtonVariant.Primary, loading = true)
                ApexButton("Reintentar", {}, leadingIcon = ApexIcons.RotateCw)
                ApexButton("Continuar", {}, trailingIcon = ApexIcons.ChevronRight, variant = ApexButtonVariant.Primary, enabled = false)
            }
            ApexButton("Liberar espacio en el teléfono", {
            }, Modifier.fillMaxWidth(), variant = ApexButtonVariant.Primary, size = ApexButtonSize.Large)
        }
    },
    Specimen("icon-button") {
        Group {
            Flow {
                ApexIconButton(ApexIcons.Share2, "Compartir", {})
                ApexIconButton(ApexIcons.Download, "Descargar al teléfono", {}, variant = ApexIconButtonVariant.Secondary)
                ApexIconButton(ApexIcons.Plus, "Nuevo", {}, variant = ApexIconButtonVariant.Accent)
                ApexIconButton(ApexIcons.LayoutGrid, "Vista de cuadrícula", {}, selected = true)
                ApexIconButton(ApexIcons.EllipsisVertical, "Más opciones", {}, dense = true)
                ApexIconButton(ApexIcons.Trash2, "Eliminar", {}, enabled = false)
            }
            Box(Modifier.clip(ApexShapes.lg).background(samplePhotoBrush(2)).padding(8.dp)) {
                Row {
                    ApexIconButton(ApexIcons.ArrowLeft, "Atrás", {}, variant = ApexIconButtonVariant.Overlay)
                    ApexIconButton(ApexIcons.Share2, "Compartir", {}, variant = ApexIconButtonVariant.Overlay)
                }
            }
        }
    },
    Specimen("fab") {
        Group {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ApexFab(stringResource(StringsR.string.common_action_new), ApexIcons.Plus, {})
                ApexFab(stringResource(StringsR.string.common_action_new), ApexIcons.Plus, {}, expanded = false)
            }
        }
    },
    Specimen("text-field") {
        Group {
            ApexTextField(rememberTextFieldState(), "Nombre del álbum", placeholder = "Viaje a Cartagena")
            ApexTextField(rememberTextFieldState("Vacaciones 2024"), "Nombre del álbum", hint = "Puedes cambiarlo después.")
            ApexTextField(rememberTextFieldState("ana@"), "Correo", error = "Escribe un correo completo.", leadingIcon = ApexIcons.User)
            ApexTextField(
                rememberTextFieldState("contraseña"),
                "Contraseña de Telegram",
                secure = true,
                hint = "La de verificación en dos pasos."
            )
            ApexTextField(rememberTextFieldState("Read only"), "Folder", enabled = false)
        }
    },
    Specimen("code-field") {
        Group {
            CodeField(rememberTextFieldState(), "Código de vinculación", hint = "Lo ves en el computador, en Añadir dispositivo.")
            CodeField(rememberTextFieldState("7KQ2M9"), "Código de vinculación")
            CodeField(rememberTextFieldState("7KQ2M9XWD4PH"), "Código de vinculación")
            CodeField(
                rememberTextFieldState("7KQ2M9XWD4PA"),
                "Código de vinculación",
                error = "El código no coincide. Revísalo en el computador."
            )
            CodeField(
                rememberTextFieldState("ABCD1234EFGH5678JKMN9012PQRS3456TVWX"),
                "Código de recuperación",
                length = CrockfordCode.RECOVERY_LENGTH
            )
        }
    },
    Specimen("segmented") {
        Group {
            SegmentedButtons(
                listOf(SegmentOption("auto", "Automático"), SegmentOption("light", "Claro"), SegmentOption("dark", "Oscuro")),
                selected = "light",
                onSelect = {},
                modifier = Modifier.fillMaxWidth()
            )
            SegmentedButtons(
                listOf(SegmentOption("grid", "Cuadrícula", ApexIcons.LayoutGrid), SegmentOption("list", "Lista", ApexIcons.List)),
                selected = "grid",
                onSelect = {},
                iconOnly = true,
                modifier = Modifier.width(128.dp)
            )
        }
    },
    Specimen("chips") {
        Group {
            Flow {
                ApexChip("Tipo", {}, trailingIcon = ApexIcons.ChevronDown)
                ApexFilterChip("Fotos", selected = true, onSelectedChange = {})
                ApexFilterChip("Videos", selected = false, onSelectedChange = {})
                ApexFilterChip("Documentos", selected = false, onSelectedChange = {}, leadingIcon = ApexIcons.FileText)
                ApexChip("Este teléfono", {}, leadingIcon = ApexIcons.Smartphone, enabled = false)
            }
        }
    },
    Specimen("sheet") {
        Column(Modifier.fillMaxWidth().background(ApexTheme.colors.scrim).padding(top = 48.dp)) {
            Column(Modifier.fillMaxWidth().clip(ApexShapes.sheet).background(ApexTheme.colors.raised)) {
                ApexSheetHandle()
                ApexSheetBody("Cuenta y actividad") {
                    ListRow("Todo al día", supporting = "1,2 TB en tu nube · 3 dispositivos", leading = {
                        StatusAvatar("Ana Pérez", AvatarStatus.Idle, {})
                    })
                    SettingsRow("Devices", {}, icon = ApexIcons.Smartphone, value = "3")
                    SettingsRow("Ajustes", {}, icon = ApexIcons.Settings2)
                }
            }
        }
    },
    Specimen("dialog") {
        Box(Modifier.fillMaxWidth().background(ApexTheme.colors.scrim).padding(24.dp), contentAlignment = Alignment.Center) {
            ApexDialogCard(
                title = "¿Eliminar para siempre 3 archivos?",
                consequence = "Se borrarán de tu nube y de todos tus dispositivos. No se puede deshacer.",
                confirmLabel = "Eliminar para siempre",
                onConfirm = {},
                dismissLabel = stringResource(StringsR.string.common_action_cancel),
                onDismiss = {},
                icon = ApexIcons.Trash2
            )
        }
    },
    Specimen("callout") {
        Group {
            Callout(tone = CalloutTone.Neutral, body = "Las miniaturas se crean en segundo plano.")
            Callout(tone = CalloutTone.Info, title = "Respaldo activado", body = "Apex guarda tus fotos nuevas en tu nube.")
            Callout(tone = CalloutTone.Success, title = "Todo al día", body = "Tus 3 dispositivos están sincronizados.")
            Callout(
                tone = CalloutTone.Warning,
                title = "Telegram pidió esperar",
                body = stringResource(StringsR.string.common_error_flood_wait, "4 min"),
                announce = ApexAnnounce.Polite
            ) { ApexButton("Ver actividad", {}, size = ApexButtonSize.Small) }
            Callout(
                tone = CalloutTone.Danger,
                title = stringResource(StringsR.string.common_error_session_revoked),
                body = "Tu biblioteca sigue visible."
            ) {
                ApexButton(stringResource(StringsR.string.common_action_reconnect), {
                }, size = ApexButtonSize.Small, variant = ApexButtonVariant.Primary)
            }
        }
    },
    Specimen("attention-card") {
        Group {
            AttentionCard("Hay una versión nueva", "Apex 1.2 trae mejoras de respaldo.", "Actualizar", {
            }, icon = ApexIcons.Download, onDismiss = {})
            AttentionCard(
                "El teléfono no tiene espacio",
                "Pausamos el respaldo hasta que haya espacio.",
                stringResource(StringsR.string.common_action_free_space),
                {},
                tone = CalloutTone.Warning
            )
        }
    },
    Specimen("badge") {
        Group {
            Flow {
                Badge("Neutral")
                Badge("Indexado", tone = ApexTone.Success, dot = true)
                Badge("Subiendo", tone = ApexTone.Accent, dot = true, pulse = true)
                Badge("Pendiente", tone = ApexTone.Warning, icon = ApexIcons.CloudUpload)
                Badge("Falló", tone = ApexTone.Danger, size = BadgeSize.Medium)
                Badge("Recomendado", tone = ApexTone.Shu)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ApexTone.entries.filter { it != ApexTone.Shu }.forEach { StatusDot(tone = it) }
                Text("Estados", color = ApexTheme.colors.inkMuted, style = ApexTheme.typography.metadata)
            }
        }
    },
    Specimen("progress") {
        Group {
            ProgressBar(0.42f, label = "Subiendo 3 archivos")
            ProgressBar(1f, tone = ApexTone.Success, label = "Listo")
            ProgressBar(null, label = "Preparando")
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(0.25f, trackColor = ApexTheme.colors.sunken, label = "Respaldo")
                ProgressRing(0.75f, size = 40.dp, trackColor = ApexTheme.colors.sunken, label = "Respaldo")
                ProgressRing(null, label = "Cargando")
            }
        }
    },
    Specimen("empty-state") {
        Group {
            EmptyState("Aún no hay archivos", "Sube archivos o crea carpetas.") {
                ApexButton("Subir archivos", {}, variant = ApexButtonVariant.Primary, leadingIcon = ApexIcons.Upload)
            }
            EmptyState("No encontramos nada", "Prueba con otras palabras.", icon = ApexIcons.Search, compact = true)
        }
    },
    Specimen("error-state") {
        Group {
            ErrorState(stringResource(StringsR.string.common_error_generic), onRetry = {})
            ErrorState(stringResource(StringsR.string.common_error_network), title = "Sin conexión")
        }
    },
    Specimen("thumbnail") {
        Group {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Thumbnail(null, "Foto, pendiente", Modifier.size(96.dp))
                Thumbnail(samplePhoto(0), "Foto", Modifier.size(96.dp)) {
                    ApexFavorite(true, Modifier.align(Alignment.BottomStart).padding(6.dp), size = 16.dp)
                }
                Thumbnail(samplePhoto(1), "Video", Modifier.size(96.dp)) {
                    VideoBadge("0:42", Modifier.align(Alignment.TopEnd).padding(6.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Thumbnail(samplePhoto(2), "Foto, seleccionada", Modifier.size(96.dp), selected = true, selectionMode = true)
                Thumbnail(samplePhoto(3), "Foto", Modifier.size(96.dp), selectionMode = true)
                Thumbnail(samplePhoto(0), "Panorámica", Modifier.width(194.dp), aspectRatio = 2f)
            }
        }
    },
    Specimen("floating-action-bar") {
        Box(Modifier.fillMaxWidth().background(ApexTheme.colors.tray).padding(vertical = 8.dp)) {
            FloatingActionBarContent(
                actions = listOf(
                    FloatingAction(ApexIcons.Share2, "Compartir", {}),
                    FloatingAction(ApexIcons.ImagePlus, "Añadir a álbum", {}),
                    FloatingAction(ApexIcons.Heart, "Favorito", {}),
                    FloatingAction(ApexIcons.Trash2, "Eliminar", {}, destructive = true)
                ),
                onClose = {},
                title = pluralStringResource(StringsR.plurals.common_count_selected, 12, "12"),
                overflow = listOf(FloatingAction(ApexIcons.Send, "Enviar por Telegram…", {})),
                closeLabel = "Cancelar selección"
            )
        }
    },
    Specimen("snackbar") {
        Group {
            ApexSnackbar(apexSnackbarPreviewData("Se movió a la Papelera", stringResource(StringsR.string.common_action_undo)))
            ApexSnackbar(apexSnackbarPreviewData("Álbum creado", null, ApexSnackbarTone.Success))
            ApexSnackbar(
                apexSnackbarPreviewData(
                    stringResource(StringsR.string.common_error_generic),
                    stringResource(StringsR.string.common_action_retry),
                    ApexSnackbarTone.Danger
                )
            )
        }
    },
    Specimen("sas-emoji") {
        Group { SasEmojiRow(listOf("🐶", "🔑", "🌵", "🎈")) }
    },
    Specimen("qr") {
        Group { QrView(sampleQr, Modifier.size(200.dp)) }
    },
    Specimen("kind-icon") {
        Group {
            Flow { FileKind.entries.forEach { KindIcon(it) } }
            Flow { FileKind.entries.take(5).forEach { KindIcon(it, large = true, contentDescription = fileKindLabel(it)) } }
        }
    },
    Specimen("list-row") {
        Column(Modifier.fillMaxWidth().background(ApexTheme.colors.surface)) {
            ListRow("Facturas", supporting = "12 archivos · hace 2 días", leading = { KindIcon(FileKind.Folder) }, onClick = {})
            ListRow("contrato-arriendo.pdf", supporting = "1,5 MB", leading = { KindIcon(FileKind.Pdf) }, trailing = {
                ApexIconButton(ApexIcons.EllipsisVertical, "Más opciones", {}, dense = true)
            }, onClick = {})
            ListRow("presupuesto.xlsx", supporting = "Seleccionado", leading = { KindIcon(FileKind.Sheet) }, selected = true, onClick = {})
            ListRow("Sin conexión", leading = { ApexIcon(ApexIcons.CloudOff, null, tint = ApexTheme.colors.inkMuted) }, enabled = false)
        }
    },
    Specimen("section-header") {
        Column(Modifier.fillMaxWidth()) {
            SectionHeader("Álbumes", actionLabel = "Ver todo", onAction = {})
            SectionHeader("Del teléfono")
        }
    },
    Specimen("settings-row") {
        Column(Modifier.fillMaxWidth().background(ApexTheme.colors.surface)) {
            SettingsRow("Language", {}, icon = ApexIcons.Settings2, value = "English")
            SettingsRow("Devices", {}, summary = "3 devices in your cloud", icon = ApexIcons.Smartphone)
            SwitchRow("Respaldo del teléfono", checked = true, onCheckedChange = {
            }, summary = "Solo con Wi-Fi", icon = ApexIcons.CloudUpload)
            SwitchRow("Bloqueo de la app", checked = false, onCheckedChange = {}, icon = ApexIcons.Lock)
            SwitchRow("Usar datos móviles", checked = false, onCheckedChange = {}, enabled = false)
        }
    },
    Specimen("icons") {
        Group {
            Flow {
                ApexIconCatalog.forEach { (name, icon) -> ApexIcon(icon, name, tint = ApexTheme.colors.ink, size = 24.dp) }
            }
        }
    },
    Specimen("typography") {
        val t = ApexTheme.typography
        Group {
            Text("1.248 fotos", style = t.hero)
            Text("Archivos", style = t.pageTitle)
            Text("Marzo de 2024", style = t.monthHeader)
            Text("Cuenta y actividad", style = t.sectionTitle)
            Text("Tu nube privada, en orden. Todo en su lugar.", style = t.body)
            Text("Subir archivos", style = t.label)
            Text("1,5 MB · hace 2 días", style = t.metadata, color = ApexTheme.colors.inkMuted)
            Text("7KQ2-M9XW-D4PH", style = t.monoLarge)
        }
    },
    Specimen("palette") {
        val c = ApexTheme.colors
        val swatches = listOf(
            "tray" to c.tray, "surface" to c.surface, "raised" to c.raised, "subtle" to c.subtle, "sunken" to c.sunken,
            "ink" to c.ink, "ink-muted" to c.inkMuted, "ink-subtle" to c.inkSubtle, "accent" to c.accent, "accent-soft" to c.accentSoft,
            "accent-ink" to c.accentInk, "shu" to c.shu, "success" to c.success, "warning" to c.warning, "danger" to c.danger
        )
        Group {
            Flow {
                swatches.forEach { (name, color) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(48.dp).clip(ApexShapes.md).background(color).then(Modifier))
                        Text(name, style = ApexTheme.typography.caption, color = c.inkMuted)
                    }
                }
            }
        }
    }
)
