package com.winlator.star.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.winlator.star.ui.XServerDialogState

@Composable
fun CastDialog(state: XServerDialogState) {
    val devices by state.castDevices.collectAsState()
    val scanning by state.castScanning.collectAsState()
    val status by state.castStatus.collectAsState()
    val targetName by state.castTargetName.collectAsState()
    val detail by state.castStatusDetail.collectAsState()

    var showHelp by remember { mutableStateOf(false) }
    // Which device row is expanded (tapped). Selecting a device only shows its info + a Connect button;
    // it does NOT auto-connect — the user connects explicitly.
    var selected by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { state.dismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.92f).padding(8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Title row: name + "?" help toggle + Refresh (Refresh hidden on the help screen).
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(if (showHelp) com.winlator.star.ui.simple.T("Casting — options & tips") else com.winlator.star.ui.simple.T("Cast to a TV (wireless)"),
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (!showHelp) {
                        if (scanning) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        // Round "?" help button.
                        Box(Modifier.size(28.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { showHelp = true }, contentAlignment = Alignment.Center) {
                            Text("?", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.size(4.dp))
                        TextButton(onClick = { state.onCastRefresh?.run() }) { Text("刷新") }
                    }
                }

                if (showHelp) {
                    CastHelp()
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showHelp = false }) { Text("返回") }
                    }
                    return@Column
                }

                Text(
                    text = "局域网 Wi-Fi 内的 Google TV / Chromecast 设备，电视端无需安装应用。点按「?」查看投屏原理与优缺点。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                if (devices.isEmpty()) {
                    Text(
                        text = if (scanning) "正在搜索…" else "未找到设备。请确认电视与手机连接同一 Wi-Fi 后点击刷新。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        devices.forEach { d ->
                            // "Active" = this device is the one we're connecting to / connected to.
                            val isActive = d.name == targetName && status != XServerDialogState.CastStatus.IDLE
                            val expanded = d.name == selected || isActive
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { selected = d.name },
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (expanded) MaterialTheme.colorScheme.primaryContainer
                                                     else MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(d.name, fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
                                    Text(d.type, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)

                                    if (expanded) {
                                        if (d.host.isNotBlank())
                                            Text(d.host, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                                        Spacer(Modifier.height(6.dp))

                                        if (isActive) {
                                            // Connected / connecting: show live status + Disconnect.
                                            val label = when (status) {
                                                XServerDialogState.CastStatus.CONNECTING -> com.winlator.star.ui.simple.T("Connecting…")
                                                XServerDialogState.CastStatus.CONNECTED  -> com.winlator.star.ui.simple.T("Connected")
                                                XServerDialogState.CastStatus.FAILED     -> com.winlator.star.ui.simple.T("Failed to connect")
                                                else -> ""
                                            }
                                            val color = when (status) {
                                                XServerDialogState.CastStatus.CONNECTED -> MaterialTheme.colorScheme.primary
                                                XServerDialogState.CastStatus.FAILED    -> MaterialTheme.colorScheme.error
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (status == XServerDialogState.CastStatus.CONNECTING)
                                                    CircularProgressIndicator(Modifier.size(14.dp).padding(end = 6.dp), strokeWidth = 2.dp)
                                                Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            }
                                            if (detail.isNotBlank())
                                                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                            TextButton(onClick = { state.onCastDisconnect?.run() },
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                                                Text(com.winlator.star.ui.simple.T("Disconnect"))
                                            }
                                        } else {
                                            // Selected but not connected: explicit Connect button.
                                            TextButton(onClick = { state.onCastConnect?.accept(d) },
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                                                Text(com.winlator.star.ui.simple.T("Connect"))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { state.dismiss() }) { Text("关闭") }
                }
            }
        }
    }
}

// The "?" help: explains the ways to get the game onto a TV and the pros/cons of each.
@Composable
private fun CastHelp() {
    Column(modifier = Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
        HelpBlock(
            title = com.winlator.star.ui.simple.T("Cast — no app on the TV (this screen) · EXPERIMENTAL"),
            body = com.winlator.star.ui.simple.T("Pick a Google TV or Chromecast from the list — nothing to install on the TV."),
            pros = listOf(com.winlator.star.ui.simple.T("Nothing to set up on the TV"), com.winlator.star.ui.simple.T("Uses devices you already have")),
            cons = listOf(
                com.winlator.star.ui.simple.T("A few seconds of lag (video is buffered) — good for slower games, not fast ones"),
                com.winlator.star.ui.simple.T("Video only for now — the game's sound stays on this device"),
                com.winlator.star.ui.simple.T("Google TV / Chromecast only — Roku isn't listed here")
            )
        )
        HelpBlock(
            title = com.winlator.star.ui.simple.T("Cast — with a receiver app (coming later)"),
            body = com.winlator.star.ui.simple.T("Install our small app on the Google TV once, then cast from this same list."),
            pros = listOf(com.winlator.star.ui.simple.T("Crisp, low-lag — good for any game"), com.winlator.star.ui.simple.T("Phone stays free (blank phone, game on TV)")),
            cons = listOf(com.winlator.star.ui.simple.T("Needs a one-time install on the Google TV"), com.winlator.star.ui.simple.T("Won't work on Roku (closed device)"))
        )
        HelpBlock(
            title = com.winlator.star.ui.simple.T("Wired cable — lowest lag today"),
            body = com.winlator.star.ui.simple.T("A USB-C→HDMI cable moves the game to the TV with almost no lag."),
            pros = listOf(com.winlator.star.ui.simple.T("Best quality and responsiveness"), com.winlator.star.ui.simple.T("No Wi-Fi needed")),
            cons = listOf(com.winlator.star.ui.simple.T("Needs a cable and an HDMI port"))
        )
        HelpBlock(
            title = com.winlator.star.ui.simple.T("Roku TVs"),
            body = "Roku 无法运行本应用也无法接收直连流。请在 Roku 开启屏幕镜像后，使用 Android 系统设置中的无线投屏/屏幕镜像。",
            pros = listOf(com.winlator.star.ui.simple.T("No app needed")),
            cons = listOf(com.winlator.star.ui.simple.T("Uses Android's system screen, not this in-app list"), com.winlator.star.ui.simple.T("Depends on your phone's Miracast"))
        )
    }
}

@Composable
private fun HelpBlock(title: String, body: String, pros: List<String>, cons: List<String>) {
    Column(modifier = Modifier.padding(bottom = 12.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(body, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
        pros.forEach { Text("✓  $it", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary) }
        cons.forEach { Text("✗  $it", fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
    }
}
