package com.winlator.star.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winlator.star.perf.PerfGpuTurbo
import com.winlator.star.perf.PerfRootApplier
import com.winlator.star.perf.PerformanceSettings
import com.winlator.star.perf.RootManager
import kotlinx.coroutines.launch

/**
 * App Settings → Performance menu. Binds the GLOBAL DEFAULTS (non-root three + root six) to the same
 * [PerformanceSettings] flows the in-game drawer reads, so a change here is reflected live in the
 * other surface (two-way sync via one store).
 *
 * Root tier: a real grant gate (scroll-to-bottom + accept disclaimer -> [RootManager.requestGrant]),
 * then the root toggles applied live through [PerfRootApplier] (snapshot-before-write; reverted on
 * exit/background/crash). The two dangerous toggles (thermal disable, fan max) stay disabled until the
 * safety harness is proven. The temperature watchdog is device-wide; turning it OFF requires its own
 * hard disclaimer.
 */
@Composable
fun PerformanceSettingsScreen(onClose: () -> Unit) {
    val sustained by PerformanceSettings.sustainedPerfMode.collectAsState()
    val priority by PerformanceSettings.perfPriorityBoost.collectAsState()
    val bigCores by PerformanceSettings.preferBigCores.collectAsState()
    val threadHints by PerformanceSettings.gameThreadHints.collectAsState()
    val rootState by PerformanceSettings.rootState.collectAsState()
    val harnessProven by PerformanceSettings.harnessProven.collectAsState()
    // "Auto deep-clean on launch" (Tier 2) global default — persisted via the same root-default store.
    val autoDeepClean by PerformanceSettings.rootDefaultFlow(PerfRootApplier.KEY_AUTO_DEEP_CLEAN).collectAsState()

    val scope = rememberCoroutineScope()
    var showRootDisclaimer by remember { mutableStateOf(false) }
    // Per-toggle "?" info dialog: (title, body). And the consolidated "Explain toggles" sheet.
    var info by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showExplainAll by remember { mutableStateOf(false) }

    val granted = rootState == RootManager.RootState.GRANTED

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "性能设置",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, "关闭", tint = MaterialTheme.colorScheme.onSurface)
                }
            }

            Text(
                "全局默认设置会应用到所有游戏，除非某个游戏在单独设置或游戏内菜单里覆盖了该选项。",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp
            )

            // ── Non-root global defaults (always editable) ──
            PerfCard(title = "全局默认（无需 Root）") {
                PerfToggle("持续性能模式 (Sustained Performance)", sustained,
                    onInfo = { info = "持续性能模式" to PerfCopy.SUSTAINED }) { PerformanceSettings.setSustainedPerfMode(it) }
                PerfToggle("线程优先级提升 (Thread Priority Boost)", priority,
                    onInfo = { info = "线程优先级提升" to PerfCopy.PRIORITY }) { PerformanceSettings.setPerfPriorityBoost(it) }
                PerfToggle("优先大核 (Prefer Big Cores)", bigCores,
                    onInfo = { info = "优先大核" to PerfCopy.BIG_CORES }) { PerformanceSettings.setPreferBigCores(it) }
                PerfToggle("游戏线程性能提示 (Game Thread Hints)", threadHints,
                    onInfo = { info = "游戏线程性能提示" to PerfCopy.THREAD_HINTS }) { PerformanceSettings.setGameThreadHints(it) }
                // GPU pin lives here (not in the root card) because it now has a non-root path on
                // Adreno. It still upgrades itself to the stronger sysfs pin when root is granted.
                RootToggle(PerfRootApplier.KEY_GPU_CLOCK_LOCK, "锁定 GPU 最高频率", granted, harnessProven,
                    onInfo = { info = "锁定 GPU 最高频率" to PerfCopy.GPU_CLOCK })
                if (!granted && !PerfGpuTurbo.isSupported) {
                    Text("免 Root 锁定 GPU 最高频率仅支持高通 Adreno GPU，其他 GPU 需要 Root。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }

            // ── Root tier ──
            PerfCard(title = "Root 性能控制") {
                Text("Root 状态：" + rootStateLabel(rootState),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)

                when (rootState) {
                    RootManager.RootState.UNAVAILABLE -> {
                        Text("未检测到 Root 管理器（Magisk / KernelSU / APatch），Root 选项保持禁用。",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    RootManager.RootState.GRANTED -> { /* toggles below are enabled */ }
                    else -> {
                        // AVAILABLE_NOT_GRANTED or DENIED -> offer (or re-offer) the grant.
                        val label = if (rootState == RootManager.RootState.DENIED) "授权 Root（重试）" else "授权 Root"
                        Button(onClick = { showRootDisclaimer = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(label, color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                RootToggle(PerfRootApplier.KEY_CPU_GOVERNOR, "CPU 调速器 → performance", granted, harnessProven,
                    onInfo = { info = "CPU 调速器 → performance" to PerfCopy.CPU_GOV })
                RootToggle(PerfRootApplier.KEY_CPU_FREQ_LOCK, "锁定 CPU 最高频率", granted, harnessProven,
                    onInfo = { info = "锁定 CPU 最高频率" to PerfCopy.CPU_FREQ })
                RootToggle(PerfRootApplier.KEY_CORES_ONLINE, "保持所有核心在线", granted, harnessProven,
                    onInfo = { info = "保持所有核心在线" to PerfCopy.CORES_ONLINE })
                RootToggle(PerfRootApplier.KEY_THERMAL_DISABLE, "禁用温控降频", granted, harnessProven,
                    onInfo = { info = "禁用温控降频" to PerfCopy.THERMAL })
                RootToggle(PerfRootApplier.KEY_FAN_MAX, "风扇全速运行", granted, harnessProven,
                    onInfo = { info = "风扇全速运行" to PerfCopy.FAN })

                if (granted && !harnessProven) {
                    Text("在当前设备上完成安全回退验证前，温控/风扇选项保持锁定。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }

                // ── Free memory (dual tier). Section "?" explains both tiers + the auto toggle. ──
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Free memory", color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    InfoButton { info = "Free memory" to PerfCopy.FREE_MEM_SECTION }
                }

                // TIER 1 — drop file caches (light; near-invisible RAM by design). Root-gated as before.
                Button(
                    onClick = { PerfRootApplier.freeMemoryNow() },
                    enabled = granted,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Drop file caches", color = MaterialTheme.colorScheme.onPrimary) }
                Text("Frees cached files. Little visible RAM; the system reclaims cache automatically.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)

                // TIER 2 — deep clean (root-only; the real RAM free via `am kill-all`).
                Button(
                    onClick = { PerfRootApplier.deepCleanMemory() },
                    enabled = granted,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Deep clean (free app memory)", color = MaterialTheme.colorScheme.onPrimary) }
                Text("Force-closes background apps to free real memory. Won't touch your game or system.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)

                // AUTO toggle — persists like the other root defaults; fires at game launch.
                PerfToggle("Auto deep-clean on launch", autoDeepClean, enabled = granted,
                    onInfo = { info = "Auto deep-clean on launch" to PerfCopy.AUTO_DEEP_CLEAN }) {
                    PerformanceSettings.setRootDefault(PerfRootApplier.KEY_AUTO_DEEP_CLEAN, it)
                }
            }

            // ── Temperature watchdog (device-wide; not root-gated). Shared control block, identical
            // and synced with the in-game surface (both bind the one TempWatchdog singleton). ──
            PerfCard(title = "Temperature watchdog") {
                Text(
                    "Auto-reverts all performance settings before the device gets too hot, anchored to " +
                        "your device's own thermal trip points. Keep this on unless you know what you're doing.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp
                )
                WatchdogSection()
            }

            Text(
                "Auto-revert on game exit, app background and crash is always on and cannot be disabled.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp
            )

            Button(onClick = { showExplainAll = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Explain toggles", color = MaterialTheme.colorScheme.onPrimary)
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    info?.let { (title, body) ->
        PerfInfoDialog(title = title, body = body, onDismiss = { info = null })
    }

    if (showExplainAll) {
        PerfInfoDialog(title = "What the toggles do", body = explainAllBody(), onDismiss = { showExplainAll = false })
    }

    if (showRootDisclaimer) {
        PerfDisclaimerDialog(
            title = "Power-user performance — read first",
            body = PerfDisclaimerCopy.ROOT_RISK,
            confirmLabel = "Grant Root",
            onDismiss = { showRootDisclaimer = false },
            onConfirm = {
                showRootDisclaimer = false
                scope.launch { RootManager.requestGrant() } // fires the su prompt; state updates live
            }
        )
    }
}

/** A PerfRootApplier-owned toggle bound to its global default; applies live via PerfRootApplier. */
@Composable
private fun RootToggle(key: String, label: String, granted: Boolean, harnessProven: Boolean, onInfo: () -> Unit) {
    val checked by PerformanceSettings.rootDefaultFlow(key).collectAsState()
    val gated = PerfRootApplier.isHarnessGated(key) && !harnessProven
    // The GPU pin is usable without root on Adreno (KGSL turbo); everything else needs the grant.
    val usableWithoutRoot = key == PerfRootApplier.KEY_GPU_CLOCK_LOCK && PerfGpuTurbo.isSupported
    val enabled = (granted || usableWithoutRoot) && !gated
    PerfToggle(label, checked, enabled = enabled, onInfo = onInfo) { on ->
        PerformanceSettings.setRootDefault(key, on)
        PerfRootApplier.apply(key, on)
    }
}

private fun rootStateLabel(state: RootManager.RootState): String = when (state) {
    RootManager.RootState.UNKNOWN -> "checking…"
    RootManager.RootState.UNAVAILABLE -> "not available on this device"
    RootManager.RootState.AVAILABLE_NOT_GRANTED -> "available (not granted)"
    RootManager.RootState.GRANTED -> "granted"
    RootManager.RootState.DENIED -> "denied"
}

@Composable
private fun PerfCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(8.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun PerfToggle(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onInfo: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        // Only the label + switch dim/gate on `enabled`; the "?" stays live so a locked toggle is
        // still explainable.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .then(if (enabled) Modifier.clickable { onCheckedChange(!checked) } else Modifier.alpha(0.4f))
        ) {
            Text(label, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        }
        if (onInfo != null) InfoButton(onInfo)
        Spacer(Modifier.width(4.dp))
        Row(modifier = if (enabled) Modifier else Modifier.alpha(0.4f)) {
            Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        }
    }
}

/** Small "?" affordance that opens a soft info dialog. Always live (even for disabled toggles). */
@Composable
private fun InfoButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(28.dp)) {
        Icon(Icons.Outlined.HelpOutline, "What's this?",
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
    }
}

private object PerfCopy {
    const val SUSTAINED = "保持频率稳定，避免忽高忽低，长时间游玩更平稳。安全，无需 Root。"
    const val PRIORITY = "提高游戏渲染线程优先级，获得更多 CPU 时间。安全，无需 Root。"
    const val BIG_CORES = "将游戏线程优先绑定到性能大核，避免落到能效核。安全，无需 Root。"
    const val THREAD_HINTS =
        "通过 Android ADPF 性能提示接口，要求系统保持游戏最忙线程的 CPU 频率，防止轻载游戏（如实况足球）在突然拉镜头时因降频微卡顿。" +
        "支持骁龙 8 Elite / 8 Elite Gen 5（SM8750/SM8750P/CQ8725S/SM8850），无需 Root；省电模式或高温下自动停止。"
    const val CPU_GOV = "Forces the CPU to run fast instead of ramping on demand. Faster, more heat and battery. (Root)"
    const val CPU_FREQ = "Pins the CPU at max clock so it never slows down. Top performance, highest heat/battery. (Root)"
    const val CORES_ONLINE = "Stops cores being put to sleep, keeping every core available. (Root)"
    const val GPU_CLOCK =
        "Pins the GPU at top speed so it stops dropping clocks to save power. Smoother and more " +
        "consistent, but hotter and heavier on battery.\n\n" +
        "No root needed on Adreno (Qualcomm) GPUs — this is the same \"Adreno turbo\" trick Switch " +
        "emulators use: it asks the GPU driver directly to stop scaling clocks down, through a device " +
        "file the app is already allowed to open.\n\n" +
        "With root granted, it switches to a stronger system-level clock pin instead. Either way your " +
        "device's own heat protection still applies, and the setting is undone when you exit the game, " +
        "background the app, or it crashes.\n\n" +
        "On non-Adreno GPUs (Mali, Xclipse, PowerVR) this toggle needs root."
    const val THERMAL = "Removes your device's built-in heat protection. ⚠️ Can overheat — the Temperature Watchdog is your only safety net with this on. (Root)"
    const val FAN = "Runs the fan at full speed for max cooling (devices with a fan). (Root)"
    const val FREE_MEM_SECTION =
        "Two ways to free memory, from lightest to strongest.\n\n" +
        "Drop file caches (Tier 1)\n" +
        "Writes to the kernel's drop-caches control to release cached files. This is light and " +
        "near-invisible by design — the system refills the cache almost immediately, so you'll rarely " +
        "see the free-RAM number move. It does NOT close any apps.\n\n" +
        "Deep clean (Tier 2)\n" +
        "The real RAM free. Force-closes background apps to reclaim memory. It uses Android's own " +
        "\"kill background\" command (am kill-all), which only touches apps the system considers safe " +
        "to kill — it will NOT close your running game, this app, or system/persistent apps. This is " +
        "the same kind of thing a phone's built-in \"RAM cleaner\" / Game Turbo does.\n\n" +
        "Auto deep-clean on launch\n" +
        "When on, a deep clean runs automatically each time you start a game or container, so it opens " +
        "with the most free RAM available.\n\n" +
        "Root is required for deep clean (and for dropping caches)."
    const val AUTO_DEEP_CLEAN =
        "Runs a deep clean automatically every time a game/container launches — force-closes safe " +
        "background apps (via am kill-all, never your game or system) to free real RAM before you start. (Root)"
}

/** Consolidated explainer body, grouped by root requirement. */
private fun explainAllBody(): String = buildString {
    append("No root needed\n\n")
    append("• Sustained Performance Mode\n${PerfCopy.SUSTAINED}\n\n")
    append("• Thread Priority Boost\n${PerfCopy.PRIORITY}\n\n")
    append("• Prefer Big Cores\n${PerfCopy.BIG_CORES}\n\n")
    append("• 游戏线程性能提示 (Game Thread Hints)\n${PerfCopy.THREAD_HINTS}\n\n")
    append("• Lock GPU to max clock\n${PerfCopy.GPU_CLOCK}\n\n")
    append("\nRequires root\n\n")
    append("• CPU governor → performance\n${PerfCopy.CPU_GOV}\n\n")
    append("• Lock CPU frequency to max\n${PerfCopy.CPU_FREQ}\n\n")
    append("• Keep all cores online\n${PerfCopy.CORES_ONLINE}\n\n")
    append("• Disable thermal throttling\n${PerfCopy.THERMAL}\n\n")
    append("• Fan to maximum\n${PerfCopy.FAN}\n\n")
    append("• Free memory\n${PerfCopy.FREE_MEM_SECTION}\n")
}
