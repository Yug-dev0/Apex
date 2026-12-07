package dev.apex.feature.pairing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.apex.api.generated.PairingVaultResponse
import dev.apex.designsystem.component.ApexIcon
import dev.apex.designsystem.component.ProgressRing
import dev.apex.designsystem.component.SasEmojiRow
import dev.apex.designsystem.generated.ApexIcons
import dev.apex.designsystem.theme.ApexShapes
import dev.apex.designsystem.theme.ApexTheme
import dev.apex.feature.recovery.TrustDates
import dev.apex.strings.R as StringsR

/** The four SAS emojis; TalkBack reads one sentence with every emoji (the system speaks their names). */
@Composable
fun PairingSas(emojis: List<String>, modifier: Modifier = Modifier) {
    SasEmojiRow(emojis, modifier.padding(vertical = 8.dp))
}

/** A polite live status line with a small ring ("Esperando la confirmación…"). */
@Composable
fun StatusLine(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
    ) {
        ProgressRing(progress = null, size = 18.dp)
        Text(text, color = ApexTheme.colors.inkMuted, style = ApexTheme.typography.label)
    }
}

/** What a Sync-channel guest shows next to the emojis: the cloud's creation date and the host's device count. */
@Composable
fun VaultSummary(vault: PairingVaultResponse?, modifier: Modifier = Modifier) {
    if (vault == null) return
    val c = ApexTheme.colors
    val created = TrustDates.long(vault.createdAt)
    Column(
        modifier
            .fillMaxWidth()
            .clip(ApexShapes.lg)
            .background(c.subtle)
            .border(1.dp, c.line, ApexShapes.lg)
            .padding(16.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ApexIcon(ApexIcons.Cloud, contentDescription = null, tint = c.accentInk)
            Text(stringResource(StringsR.string.pairing_vault_label), color = c.ink, style = ApexTheme.typography.labelStrong)
        }
        if (created !=
            null
        ) {
            Text(stringResource(StringsR.string.pairing_vault_created, created), color = c.inkMuted, style = ApexTheme.typography.body)
        }
        vault.devicesCount?.toInt()?.let { count ->
            Text(
                pluralStringResource(StringsR.plurals.pairing_vault_devices, count, count),
                color = c.inkMuted,
                style = ApexTheme.typography.body
            )
        }
    }
}
