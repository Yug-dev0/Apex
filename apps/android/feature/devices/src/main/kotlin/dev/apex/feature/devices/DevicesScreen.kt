package dev.apex.feature.devices

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.apex.api.generated.DeviceResponse
import dev.apex.api.generated.PairingRequestItem
import dev.apex.designsystem.component.AttentionCard
import dev.apex.designsystem.component.Badge
import dev.apex.designsystem.component.ApexAnnounce
import dev.apex.designsystem.component.ApexButton
import dev.apex.designsystem.component.ApexButtonSize
import dev.apex.designsystem.component.ApexButtonVariant
import dev.apex.designsystem.component.ApexIcon
import dev.apex.designsystem.component.ApexSheet
import dev.apex.designsystem.component.ApexTextField
import dev.apex.designsystem.component.ApexTone
import dev.apex.designsystem.component.Callout
import dev.apex.designsystem.component.CalloutTone
import dev.apex.designsystem.component.EmptyState
import dev.apex.designsystem.component.ErrorState
import dev.apex.designsystem.component.ListRow
import dev.apex.designsystem.component.LoadingState
import dev.apex.designsystem.component.SectionHeader
import dev.apex.designsystem.generated.ApexIcons
import dev.apex.designsystem.theme.ApexShapes
import dev.apex.designsystem.theme.ApexTheme
import dev.apex.feature.pairing.DeviceLabels
import dev.apex.feature.pairing.deviceDisplayName
import dev.apex.feature.pairing.platformLabel
import dev.apex.feature.recovery.KitOccasion
import dev.apex.feature.recovery.ObscuredTouchGuard
import dev.apex.feature.recovery.RecoveryKitScreen
import dev.apex.feature.recovery.SetupScaffold
import dev.apex.feature.recovery.TrustDates
import dev.apex.strings.R as StringsR

/**
 * Ajustes › Dispositivos (product/android.md §9): pending reviews and join requests at the top, then every device
 * ("Este teléfono" first) with platform icon and last seen; rename; `Añadir dispositivo` (phone as host);
 * `Quitar` with the removal preview, exclusions and the mandatory new kit.
 */
@Composable
fun DevicesScreen(
    onBack: () -> Unit,
    onAddDevice: () -> Unit,
    onReviewRequest: (String) -> Unit,
    onConnectTelegram: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DevicesViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.load()
        viewModel.watchRequests(true)
        onPauseOrDispose { viewModel.watchRequests(false) }
    }
    val result = state.result
    if (result != null) {
        RecoveryKitScreen(
            code = result.code,
            qr = result.qr,
            occasion = KitOccasion.NewAfterRemoval,
            vaultCreatedAt = state.vaultCreatedAt,
            onConfirmed = viewModel::kitSaved,
            modifier = modifier
        )
        return
    }
    DevicesContent(
        state = state,
        actions = DevicesActions(
            onBack = onBack,
            onRetry = viewModel::load,
            onAdd = onAddDevice,
            onConnect = onConnectTelegram,
            onReviewRequest = onReviewRequest,
            onRename = viewModel::startRename,
            onRenameSave = viewModel::rename,
            onRenameCancel = viewModel::cancelRename,
            onRemove = viewModel::startRemoval,
            onToggleKeep = viewModel::toggleKeep,
            onConfirmRemoval = viewModel::confirmRemoval,
            onCancelRemoval = viewModel::cancelRemoval,
            onAcknowledge = viewModel::acknowledge,
            onDismissNotice = viewModel::dismissNotice
        ),
        modifier = modifier
    )
}

data class DevicesActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onConnect: () -> Unit = {},
    val onReviewRequest: (String) -> Unit = {},
    val onRename: (DeviceResponse) -> Unit = {},
    val onRenameSave: (String) -> Unit = {},
    val onRenameCancel: () -> Unit = {},
    val onRemove: (DeviceResponse) -> Unit = {},
    val onToggleKeep: (String, Boolean) -> Unit = { _, _ -> },
    val onConfirmRemoval: () -> Unit = {},
    val onCancelRemoval: () -> Unit = {},
    val onAcknowledge: (DeviceResponse) -> Unit = {},
    val onDismissNotice: () -> Unit = {}
)

@Composable
fun DevicesContent(state: DevicesState, actions: DevicesActions, modifier: Modifier = Modifier, now: Long = System.currentTimeMillis()) {
    var menuFor by remember { mutableStateOf<DeviceResponse?>(null) }
    SetupScaffold(
        title = stringResource(StringsR.string.devices_title),
        body = stringResource(StringsR.string.devices_body),
        onBack = actions.onBack,
        modifier = modifier,
        actions = if (state.localOnly || state.loading) {
            null
        } else {
            {
                ApexButton(
                    stringResource(StringsR.string.devices_add),
                    actions.onAdd,
                    Modifier.fillMaxWidth(),
                    variant = ApexButtonVariant.Primary,
                    size = ApexButtonSize.Large,
                    leadingIcon = ApexIcons.Plus
                )
            }
        }
    ) {
        when {
            state.loading -> LoadingState(label = stringResource(StringsR.string.devices_loading))

            state.localOnly -> EmptyState(
                title = stringResource(StringsR.string.devices_local_title),
                body = stringResource(StringsR.string.devices_local_body),
                icon = ApexIcons.MonitorSmartphone,
                action = {
                    ApexButton(stringResource(StringsR.string.devices_connect), actions.onConnect, variant = ApexButtonVariant.Primary)
                }
            )

            state.loadFailed -> ErrorState(body = stringResource(StringsR.string.devices_load_failed), onRetry = actions.onRetry)

            else -> DeviceList(state, actions, now, onMenu = { menuFor = it })
        }
    }
    menuFor?.let { device ->
        DeviceMenu(
            device = device,
            onRename = {
                menuFor = null
                actions.onRename(device)
            },
            onRemove = {
                menuFor = null
                actions.onRemove(device)
            },
            onDismiss = { menuFor = null }
        )
    }
    state.renaming?.let { RenameSheet(it, state.renameBusy, state.renameFailed, actions) }
    state.removal?.let { RemovalSheet(it, actions) }
}

@Composable
private fun DeviceList(state: DevicesState, actions: DevicesActions, now: Long, onMenu: (DeviceResponse) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.notice?.let { RemovalNoticeCard(it, actions.onDismissNotice) }
        state.requests.forEach { RequestCard(it, actions.onReviewRequest) }
        state.pendingReviews.forEach { device ->
            ReviewCard(
                device,
                busy = state.acknowledging == device.id,
                failed =
                    state.reviewFailed == device.id,
                actions = actions
            )
        }
        SectionHeader(stringResource(StringsR.string.devices_section_all))
        Column(
            Modifier.fillMaxWidth().clip(
                ApexShapes.lg
            ).background(ApexTheme.colors.raised).border(1.dp, ApexTheme.colors.line, ApexShapes.lg)
        ) {
            state.devices.forEach { device -> DeviceRow(device, now, onClick = { onMenu(device) }) }
        }
    }
}

@Composable
private fun DeviceRow(device: DeviceResponse, now: Long, onClick: () -> Unit) {
    val c = ApexTheme.colors
    val supporting = when {
        device.current -> stringResource(StringsR.string.devices_this_phone)
        else -> lastSeen(device, now)
    }
    ListRow(
        headline = deviceDisplayName(device.name, device.platform),
        supporting = supporting,
        leading = {
            Box(Modifier.size(40.dp).clip(ApexShapes.md).background(c.subtle), contentAlignment = Alignment.Center) {
                ApexIcon(DeviceLabels.icon(device.platform), contentDescription = platformLabel(device.platform), tint = c.inkMuted)
            }
        },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (device.needsReview) Badge(stringResource(StringsR.string.devices_new), tone = ApexTone.Warning)
                ApexIcon(ApexIcons.EllipsisVertical, contentDescription = null, tint = c.inkMuted)
            }
        },
        onClick = onClick,
        onClickLabel = stringResource(StringsR.string.devices_options, device.name)
    )
}

@Composable
private fun lastSeen(device: DeviceResponse, now: Long): String {
    val seen = TrustDates.parse(device.lastSeenAt)?.toEpochMilli()
    return when {
        seen == null -> stringResource(StringsR.string.devices_added_on, TrustDates.long(device.addedAt).orEmpty())

        now - seen < ACTIVE_WINDOW_MS -> stringResource(StringsR.string.devices_active_now)

        else -> stringResource(
            StringsR.string.devices_last_seen,
            DateUtils.getRelativeTimeSpanString(seen, now, DateUtils.MINUTE_IN_MILLIS).toString().replaceFirstChar { it.lowercase() }
        )
    }
}

private const val ACTIVE_WINDOW_MS = 5 * 60 * 1000L

@Composable
private fun RequestCard(request: PairingRequestItem, onReview: (String) -> Unit) {
    AttentionCard(
        title = stringResource(StringsR.string.devices_request_title),
        body = stringResource(StringsR.string.devices_request_body, deviceDisplayName(request.deviceName, request.platform)),
        actionLabel = stringResource(StringsR.string.common_action_review),
        onAction = { onReview(request.id) },
        tone = CalloutTone.Info,
        icon = ApexIcons.MonitorSmartphone
    )
}

/** "Se añadió «X» a tu nube…": `Es mío` acknowledges, `No lo reconozco` starts the removal. */
@Composable
fun ReviewCard(device: DeviceResponse, busy: Boolean, failed: Boolean, actions: DevicesActions, modifier: Modifier = Modifier) {
    val c = ApexTheme.colors
    val date = TrustDates.long(device.firstSeenAt ?: device.addedAt).orEmpty()
    Column(
        modifier.fillMaxWidth().clip(ApexShapes.lg).background(c.warningSoft).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ApexIcon(ApexIcons.ShieldAlert, contentDescription = null, tint = c.warningInk)
            Text(
                stringResource(StringsR.string.devices_review_title, deviceDisplayName(device.name, device.platform)),
                color = c.ink,
                style = ApexTheme.typography.bodyStrong
            )
        }
        Text(stringResource(StringsR.string.devices_review_body, date), color = c.ink, style = ApexTheme.typography.body)
        if (failed) Text(stringResource(StringsR.string.devices_review_failed), color = c.dangerInk, style = ApexTheme.typography.metadata)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ApexButton(stringResource(StringsR.string.devices_review_mine), {
                actions.onAcknowledge(device)
            }, variant = ApexButtonVariant.Primary, size = ApexButtonSize.Small, loading = busy)
            ApexButton(stringResource(StringsR.string.devices_review_unknown), {
                actions.onRemove(device)
            }, variant = ApexButtonVariant.DangerGhost, size = ApexButtonSize.Small, enabled = !busy)
        }
    }
}

@Composable
private fun RemovalNoticeCard(notice: RemovalNotice, onDismiss: () -> Unit) {
    val body = buildString {
        append(
            if (notice.alsoRemoved > 0) {
                pluralStringResource(StringsR.plurals.devices_removed_more, notice.alsoRemoved, notice.name, notice.alsoRemoved)
            } else {
                stringResource(StringsR.string.devices_removed, notice.name)
            }
        )
        if (notice.sessionOpen) append(' ').append(stringResource(StringsR.string.devices_session_open, notice.name))
        if (notice.excludedSessionsOpen) append(' ').append(stringResource(StringsR.string.devices_excluded_sessions_open))
    }
    Callout(
        tone = CalloutTone.Success,
        body = body,
        icon = ApexIcons.CircleCheck,
        announce = ApexAnnounce.Polite,
        action = {
            ApexButton(
                stringResource(StringsR.string.common_action_close),
                onDismiss,
                variant = ApexButtonVariant.Ghost,
                size = ApexButtonSize.Small
            )
        }
    )
}

@Composable
private fun DeviceMenu(device: DeviceResponse, onRename: () -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    ApexSheet(onDismissRequest = onDismiss, title = deviceDisplayName(device.name, device.platform)) {
        Column(Modifier.padding(bottom = 16.dp)) {
            ListRow(
                headline = stringResource(StringsR.string.common_action_rename),
                leading = { ApexIcon(ApexIcons.PencilLine, contentDescription = null, tint = ApexTheme.colors.inkMuted) },
                onClick = onRename
            )
            if (!device.current) {
                ListRow(
                    headline = stringResource(StringsR.string.devices_remove_action),
                    leading = { ApexIcon(ApexIcons.Trash2, contentDescription = null, tint = ApexTheme.colors.dangerInk) },
                    onClick = onRemove
                )
            }
        }
    }
}

@Composable
private fun RenameSheet(device: DeviceResponse, busy: Boolean, failed: Boolean, actions: DevicesActions) {
    val name = remember(device.id) { TextFieldState(device.name) }
    ApexSheet(onDismissRequest = actions.onRenameCancel, title = stringResource(StringsR.string.devices_rename_title)) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ApexTextField(
                state = name,
                label = stringResource(StringsR.string.devices_rename_label),
                error = if (failed) stringResource(StringsR.string.devices_rename_failed) else null,
                onKeyboardAction = { actions.onRenameSave(name.text.toString()) }
            )
            ApexButton(
                stringResource(StringsR.string.common_action_save),
                { actions.onRenameSave(name.text.toString()) },
                Modifier.fillMaxWidth(),
                variant = ApexButtonVariant.Primary,
                enabled = name.text.isNotBlank(),
                loading = busy
            )
        }
    }
}

/**
 * Quitar dispositivo: the consequences in plain sentences, who keeps access (uncheck unknown ones to remove them
 * too), then the irreversible confirm. The new recovery kit follows immediately.
 */
@Composable
fun RemovalSheet(removal: RemovalState, actions: DevicesActions) {
    ApexSheet(
        onDismissRequest = actions.onCancelRemoval,
        title = stringResource(StringsR.string.devices_remove_title, removal.device.name)
    ) {
        RemovalSheetBody(removal, actions)
    }
}

@Suppress("LongMethod")
@Composable
fun RemovalSheetBody(removal: RemovalState, actions: DevicesActions) {
    ObscuredTouchGuard() // SEC-09: the sheet's own window drops touches through overlays
    val c = ApexTheme.colors
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(StringsR.string.devices_remove_title, deviceDisplayName(removal.device.name, removal.device.platform)),
            color = c.ink,
            style = ApexTheme.typography.sectionTitle
        )
        listOf(
            StringsR.string.devices_remove_consequence_sync,
            StringsR.string.devices_remove_consequence_local,
            StringsR.string.devices_remove_consequence_kit
        ).forEach {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ApexIcon(ApexIcons.Info, contentDescription = null, tint = c.inkMuted, modifier = Modifier.padding(top = 2.dp))
                Text(stringResource(it), color = c.ink, style = ApexTheme.typography.body)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(stringResource(StringsR.string.devices_remove_keep_title), color = c.ink, style = ApexTheme.typography.labelStrong)
        when {
            removal.loadingPreview -> Text(
                stringResource(StringsR.string.devices_remove_keep_loading),
                color = c.inkMuted,
                style = ApexTheme.typography.body
            )

            removal.previewFailed -> Callout(tone = CalloutTone.Warning, body = stringResource(StringsR.string.devices_remove_keep_failed))

            else -> {
                Text(stringResource(StringsR.string.devices_remove_keep_body), color = c.inkMuted, style = ApexTheme.typography.metadata)
                removal.recipients.forEach { recipient ->
                    if (recipient.current) {
                        ListRow(
                            headline = deviceDisplayName(recipient.name, recipient.platform),
                            supporting = stringResource(StringsR.string.devices_remove_this_keeps),
                            leading = { ApexIcon(ApexIcons.Smartphone, contentDescription = null, tint = c.inkMuted) }
                        )
                    } else {
                        dev.apex.designsystem.component.SwitchRow(
                            title = deviceDisplayName(recipient.name, recipient.platform),
                            summary = if (recipient.needsReview) stringResource(StringsR.string.devices_remove_unreviewed) else null,
                            checked = recipient.id !in removal.excluded,
                            onCheckedChange = { keep -> actions.onToggleKeep(recipient.id, keep) },
                            icon = DeviceLabels.icon(recipient.platform)
                        )
                    }
                }
            }
        }
        if (removal.excluded.isNotEmpty()) {
            Callout(
                tone = CalloutTone.Warning,
                title = pluralStringResource(StringsR.plurals.devices_remove_excluded, removal.excluded.size, removal.excluded.size),
                body = stringResource(StringsR.string.devices_remove_excluded_body)
            )
        }
        removal.failed?.let {
            Callout(
                tone = CalloutTone.Danger,
                body = stringResource(
                    if (it ==
                        RemovalFailure.ExclusionInvalid
                    ) {
                        StringsR.string.devices_remove_exclusion_invalid
                    } else {
                        StringsR.string.devices_remove_failed
                    }
                ),
                announce = ApexAnnounce.Assertive
            )
        }
        val count = 1 + removal.excluded.size
        ApexButton(
            text = if (count >
                1
            ) {
                pluralStringResource(StringsR.plurals.devices_remove_confirm_many, count, count)
            } else {
                stringResource(StringsR.string.devices_remove_confirm)
            },
            onClick = actions.onConfirmRemoval,
            modifier = Modifier.fillMaxWidth(),
            variant = ApexButtonVariant.Danger,
            size = ApexButtonSize.Large,
            enabled = !removal.loadingPreview,
            loading = removal.removing
        )
        ApexButton(
            stringResource(StringsR.string.common_action_cancel),
            actions.onCancelRemoval,
            Modifier.fillMaxWidth(),
            variant = ApexButtonVariant.Ghost,
            enabled = !removal.removing
        )
    }
}
