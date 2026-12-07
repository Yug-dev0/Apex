package dev.apex.feature.pairing

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.apex.designsystem.component.ApexAnnounce
import dev.apex.designsystem.component.ApexButton
import dev.apex.designsystem.component.ApexButtonSize
import dev.apex.designsystem.component.ApexButtonVariant
import dev.apex.designsystem.component.Callout
import dev.apex.designsystem.component.CalloutTone
import dev.apex.designsystem.component.QrView
import dev.apex.designsystem.generated.ApexIcons
import dev.apex.designsystem.theme.ApexHaptic
import dev.apex.designsystem.theme.ApexShapes
import dev.apex.designsystem.theme.ApexTheme
import dev.apex.designsystem.theme.apexHaptics
import dev.apex.feature.recovery.Hero
import dev.apex.feature.recovery.HeroTone
import dev.apex.feature.recovery.ObscuredTouchGuard
import dev.apex.feature.recovery.SecureWindow
import dev.apex.feature.recovery.SensitiveClipboard
import dev.apex.feature.recovery.SetupScaffold
import dev.apex.feature.recovery.toMatrix
import dev.apex.strings.R as StringsR

/**
 * Ajustes › Dispositivos › Añadir dispositivo with this phone as host (product/android.md §9): large QR, the code,
 * countdown and `Compartir enlace` (FLAG_SECURE), then "¿Añadir «…»?" with the emojis, then the outcome.
 */
@Composable
fun HostPairingScreen(onClose: () -> Unit, modifier: Modifier = Modifier, viewModel: HostPairingViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = apexHaptics()
    val close = {
        viewModel.close()
        onClose()
    }
    BackHandler(onBack = close)
    LaunchedEffect(state.phase) { if (state.phase == HostPhase.Completed) haptics.perform(ApexHaptic.Confirm) }
    val shareTitle = stringResource(StringsR.string.pairing_host_share_title)
    HostPairingContent(
        state = state,
        onClose = close,
        onRetry = viewModel::start,
        onApprove = { viewModel.decide(true) },
        onReject = { viewModel.decide(false) },
        onCopyCode = { code -> SensitiveClipboard.copy(context, code) },
        onShareLink = { link ->
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
            runCatching { context.startActivity(Intent.createChooser(send, shareTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        },
        modifier = modifier
    )
}

@Suppress("LongMethod", "CyclomaticComplexMethod")
@Composable
fun HostPairingContent(
    state: HostState,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onCopyCode: (String) -> Boolean,
    onShareLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pairing = state.pairing
    val peer = pairing?.peer?.let { deviceDisplayName(it.deviceName, it.platform) }.orEmpty()
    val done: @Composable ColumnScope.() -> Unit = {
        ApexButton(
            stringResource(StringsR.string.pairing_host_done),
            onClose,
            Modifier.fillMaxWidth(),
            variant = ApexButtonVariant.Primary,
            size = ApexButtonSize.Large
        )
    }
    val retry: @Composable ColumnScope.() -> Unit = {
        ApexButton(
            stringResource(StringsR.string.pairing_host_new_code),
            onRetry,
            Modifier.fillMaxWidth(),
            variant = ApexButtonVariant.Primary,
            size = ApexButtonSize.Large,
            leadingIcon = ApexIcons.RotateCw
        )
        ApexButton(
            stringResource(StringsR.string.common_action_close),
            onClose,
            Modifier.fillMaxWidth(),
            variant = ApexButtonVariant.Ghost
        )
    }
    when (state.phase) {
        HostPhase.Loading -> SetupScaffold(
            title = stringResource(StringsR.string.pairing_host_title),
            body = stringResource(StringsR.string.pairing_host_loading),
            hero = Hero.Loader,
            onBack = onClose,
            modifier = modifier
        )

        HostPhase.Code -> {
            SecureWindow()
            CodeView(state, onClose, onCopyCode, onShareLink, modifier)
        }

        HostPhase.Approve -> SetupScaffold(
            title = stringResource(StringsR.string.pairing_host_approve_title, peer),
            body = stringResource(StringsR.string.pairing_host_approve_body),
            onBack = onClose,
            modifier = modifier,
            actions = {
                ObscuredTouchGuard() // an overlay must not hide the emojis while a tap lands on "Añadir" (SEC-09)
                ApexButton(
                    stringResource(StringsR.string.pairing_host_approve),
                    onApprove,
                    Modifier.fillMaxWidth(),
                    variant = ApexButtonVariant.Primary,
                    size = ApexButtonSize.Large,
                    loading = state.acting
                )
                ApexButton(
                    stringResource(StringsR.string.pairing_host_reject),
                    onReject,
                    Modifier.fillMaxWidth(),
                    size = ApexButtonSize.Large,
                    enabled = !state.acting
                )
            }
        ) {
            pairing?.sas?.let { PairingSas(it) }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(StringsR.string.pairing_host_sas_hint),
                color = ApexTheme.colors.inkMuted,
                style = ApexTheme.typography.metadata,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (state.actionFailed) {
                Spacer(Modifier.height(12.dp))
                Callout(
                    tone = CalloutTone.Danger,
                    body = stringResource(StringsR.string.common_error_generic),
                    announce = ApexAnnounce.Assertive
                )
            }
        }

        HostPhase.Approving, HostPhase.GuestLogin -> SetupScaffold(
            title = stringResource(StringsR.string.pairing_host_title),
            hero = Hero.Loader,
            onBack = onClose,
            modifier = modifier
        ) {
            StatusLine(
                stringResource(
                    if (state.phase ==
                        HostPhase.GuestLogin
                    ) {
                        StringsR.string.pairing_host_guest_login
                    } else {
                        StringsR.string.pairing_host_approving
                    },
                    peer
                )
            )
        }

        HostPhase.Completed -> SetupScaffold(
            title = stringResource(StringsR.string.pairing_host_completed_title),
            body = stringResource(StringsR.string.pairing_host_completed_body, peer),
            hero = Hero.Icon(ApexIcons.CircleCheck, HeroTone.Success),
            modifier = modifier,
            actions = done
        )

        HostPhase.Rejected -> SetupScaffold(
            title = stringResource(StringsR.string.pairing_host_rejected_title),
            body = stringResource(StringsR.string.pairing_host_rejected_body),
            hero = Hero.Icon(ApexIcons.ShieldCheck),
            modifier = modifier,
            actions = done
        )

        HostPhase.Expired -> SetupScaffold(
            title = stringResource(StringsR.string.pairing_host_expired_title),
            body = stringResource(StringsR.string.pairing_host_expired_body),
            hero = Hero.Icon(ApexIcons.Timer, HeroTone.Warning),
            onBack = onClose,
            modifier = modifier,
            actions = retry
        )

        HostPhase.RelayUnavailable -> SetupScaffold(
            title = stringResource(StringsR.string.pairing_host_relay_title),
            body = stringResource(StringsR.string.pairing_host_relay_body),
            hero = Hero.Icon(ApexIcons.Unplug, HeroTone.Warning),
            onBack = onClose,
            modifier = modifier,
            actions = retry
        ) {
            Callout(tone = CalloutTone.Info, body = stringResource(StringsR.string.pairing_host_relay_fallback))
        }

        HostPhase.StartFailed, HostPhase.Failed -> SetupScaffold(
            title = stringResource(StringsR.string.pairing_host_failed_title),
            body = stringResource(
                if (state.phase ==
                    HostPhase.StartFailed
                ) {
                    StringsR.string.pairing_host_start_failed
                } else {
                    pairingProblemText(pairingProblem(pairing?.error?.code))
                }
            ),
            hero = Hero.Icon(ApexIcons.TriangleAlert, HeroTone.Danger),
            onBack = onClose,
            modifier = modifier,
            actions = retry
        )
    }
}

@Suppress("LongMethod")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CodeView(
    state: HostState,
    onClose: () -> Unit,
    onCopyCode: (String) -> Boolean,
    onShareLink: (String) -> Unit,
    modifier: Modifier
) {
    val pairing = state.pairing ?: return
    val c = ApexTheme.colors
    var copied by remember { mutableStateOf(false) }
    val code = pairing.code.orEmpty()
    val link = pairing.webLink ?: pairing.link
    val spoken = stringResource(StringsR.string.pairing_host_code_spoken, code.toCharArray().filter { it != '-' }.joinToString(" "))
    SetupScaffold(
        title = stringResource(StringsR.string.pairing_host_title),
        body = stringResource(StringsR.string.pairing_host_instructions),
        onBack = onClose,
        modifier = modifier,
        actions = {
            if (link != null) {
                ApexButton(
                    stringResource(StringsR.string.pairing_host_share_link),
                    { onShareLink(link) },
                    Modifier.fillMaxWidth(),
                    variant = ApexButtonVariant.Primary,
                    size = ApexButtonSize.Large,
                    leadingIcon = ApexIcons.Share2
                )
            }
            ApexButton(
                stringResource(StringsR.string.common_action_cancel),
                onClose,
                Modifier.fillMaxWidth(),
                variant = ApexButtonVariant.Ghost
            )
        }
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            pairing.qr?.let {
                QrView(
                    it.toMatrix(),
                    Modifier.fillMaxWidth(0.86f),
                    contentDescription = stringResource(StringsR.string.pairing_host_qr_label)
                )
            }
            Text(
                code,
                color = c.ink,
                style = ApexTheme.typography.monoLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(ApexShapes.lg)
                    .background(c.sunken)
                    .border(1.dp, c.line, ApexShapes.lg)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .clearAndSetSemantics { contentDescription = spoken }
            )
            state.secondsLeft?.let { left ->
                Text(
                    stringResource(StringsR.string.pairing_host_expires_in, "%d:%02d".format(left / 60, left % 60)),
                    color = c.inkMuted,
                    style = ApexTheme.typography.numeric
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                ApexButton(
                    stringResource(if (copied) StringsR.string.pairing_host_copied else StringsR.string.pairing_host_copy_code),
                    { copied = onCopyCode(code) },
                    size = ApexButtonSize.Small,
                    leadingIcon = if (copied) ApexIcons.Check else ApexIcons.Copy
                )
            }
            StatusLine(
                stringResource(
                    if (pairing.state ==
                        "connected"
                    ) {
                        StringsR.string.pairing_host_connecting
                    } else {
                        StringsR.string.pairing_host_waiting
                    }
                )
            )
        }
    }
}
