package com.winlator.star.store

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.winlator.star.R
import com.winlator.star.ui.DeckDialogBars
import com.winlator.star.ui.DeckDialogScaled
import com.winlator.star.ui.screens.OutlinedAlertDialog

/**
 * Confirm sheet for a storage move — says exactly where the game is going, what it costs, and what
 * the user is trading away, then hands off to [MoveGameStorage.execute].
 *
 * The two warnings are the ones that actually bite:
 *  • **Speed** — the card is FUSE-backed, so a game that streams assets can stall on it. This is the
 *    same trade the "Install to SD card" download toggle warns about, and the reason "Copy game to
 *    Drive C" exists. Only shown for the internal → card direction.
 *  • **EA titles** — an EA/Denuvo game can treat a new install path as a new machine and demand a
 *    re-activation, which spends a limited activation allowance. Shown whenever [EaSupport] fingerprints
 *    the folder, in either direction.
 */
@Composable
internal fun MoveStorageDialog(
    plan: MoveGameStorage.Plan,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val toSd = plan.to.place == MoveGameStorage.Place.SD
    val toLibrary = plan.to.place == MoveGameStorage.Place.LIBRARY
    OutlinedAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    toSd -> com.winlator.star.ui.simple.T("Move to SD card")
                    toLibrary -> com.winlator.star.ui.simple.T("Move to %1\$s", plan.to.label)
                    else -> com.winlator.star.ui.simple.T("Move to internal storage")
                }
            )
        },
        text = {
            Column {
                Text(
                    text = "${plan.gameName}\n${plan.fromLabel}  →  ${plan.to.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = com.winlator.star.ui.simple.T("Size: %1\$s   ·   ", SteamSdInstall.fmtBytes(plan.sizeBytes)) +
                        com.winlator.star.ui.simple.T("Free there: %1\$s", SteamSdInstall.fmtBytes(plan.to.freeBytes)),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (!plan.fitsOnTarget) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = com.winlator.star.ui.simple.T("⛔ There isn't enough free space for this game."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(10.dp))
                // What the user is really asking: "will my game still work afterwards?" Say it up
                // front rather than making them find out.
                Text(
                    text = com.winlator.star.ui.simple.T("Your saves, cloud saves and achievements are kept — they don't live in ") +
                        (if (plan.shortcuts.size == 1) "快捷方式" else com.winlator.star.ui.simple.T("s (%1\$s) are", plan.shortcuts.size)) +
                        com.winlator.star.ui.simple.T(" updated to the new location, so launching works exactly as before."),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (plan.shortcuts.isEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = com.winlator.star.ui.simple.T("This game isn't in a container yet, so there's no shortcut to update."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (toSd || toLibrary) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (toSd) {
                            "⚠️ SD 卡读写速度慢于内部存储。如果游戏出现卡顿，可将其移回，或在快捷方式中使用「将游戏复制到 C 盘」以从内部存储运行。"
                        } else {
                            "⚠️ SD 卡和共享文件夹读写速度慢于内部存储。如果游戏出现卡顿，可将其移回，或在快捷方式中使用「将游戏复制到 C 盘」以从内部存储运行。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (plan.isEaTitle) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "⚠️ 这是一款 EA 游戏。EA 激活机制可能会将新的安装路径识别为新电脑，并要求您重新登录和激活，这会消耗一次有限的激活次数。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "只有在校验完新副本后才会删除原文件，因此即使移动失败，原游戏也会完好保留。",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = plan.fitsOnTarget) {
                Text(if (toSd) com.winlator.star.ui.simple.T("Move to SD card") else if (toLibrary) com.winlator.star.ui.simple.T("Move here") else com.winlator.star.ui.simple.T("Move to internal"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(com.winlator.star.ui.simple.T("Cancel")) } },
    )
}

/**
 * "Move to…" chooser, shown when more than one place is on offer (extra library folders exist): each
 * row names a location with its folder and free space; tapping one plans the move there and opens the
 * usual [MoveStorageDialog] confirm with the size/space check.
 */
@Composable
internal fun MoveTargetDialog(
    gameName: String,
    targets: List<SteamLibraryLocations.Location>,
    onPick: (SteamLibraryLocations.Location) -> Unit,
    onDismiss: () -> Unit,
) {
    OutlinedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.steam_lib_move_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(R.string.steam_lib_move_hint, gameName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                targets.forEach { loc ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onPick(loc) }
                            .padding(vertical = 8.dp),
                    ) {
                        Text(
                            text = loc.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = locationDescription(loc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.steam_lib_free, SteamSdInstall.fmtBytes(loc.freeBytes)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.steam_lib_cancel))
            }
        },
    )
}

/**
 * Blocking progress for a running move. Not dismissable — the only way out is Cancel, and that is
 * only offered while the copy is still running: once the shortcuts and the database pointer are
 * being rewritten the move is committing, and stopping there is what would leave them disagreeing.
 */
@Composable
internal fun MoveProgressDialog(
    gameName: String,
    progress: MoveGameStorage.Progress,
    onCancel: () -> Unit,
) {
    val copying = progress.phase == MoveGameStorage.Phase.COPYING
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        DeckDialogBars()
        DeckDialogScaled {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Text(
                        text = com.winlator.star.ui.simple.T("Moving %1\$s", gameName),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(14.dp))
                    if (copying) {
                        LinearProgressIndicator(
                            progress = { progress.pct / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = when (progress.phase) {
                            MoveGameStorage.Phase.COPYING ->
                                "${progress.pct}%  ·  ${SteamSdInstall.fmtBytes(progress.copiedBytes)} / " +
                                    SteamSdInstall.fmtBytes(progress.totalBytes)
                            MoveGameStorage.Phase.VERIFYING -> com.winlator.star.ui.simple.T("Checking the copy…")
                            MoveGameStorage.Phase.REPOINTING -> com.winlator.star.ui.simple.T("Updating shortcuts…")
                            MoveGameStorage.Phase.CLEANING -> com.winlator.star.ui.simple.T("Freeing the old copy…")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (copying && progress.currentFile.isNotBlank()) {
                        Text(
                            text = progress.currentFile,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onCancel, enabled = copying) { Text(com.winlator.star.ui.simple.T("Cancel")) }
                    }
                }
            }
        }
    }
}
