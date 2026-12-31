package com.winlator.star.ui.components

import com.winlator.star.ui.deck.XmbTapToEdit
import com.winlator.star.ui.deck.xmbDoneActions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.winlator.star.ui.DeckDialogBars
import com.winlator.star.ui.DeckDialogScaled

// ─────────────────────────────────────────────────────────────────────────────
// Container glossary — a plain-language "what is all this?" compendium for the
// container editor. Newcomer-facing: short, friendly definitions of the terms a
// first-time user meets on the setup screen (wrappers, DXVK/VKD3D, Mali/Adreno,
// BCn, colours, glibc/bionic, …). Searchable. Self-contained so the shortcut
// editor (or a future setup-wizard tutorial) can reuse it verbatim.
// ─────────────────────────────────────────────────────────────────────────────

internal data class GlossaryEntry(val term: String, val definition: String)
internal data class GlossarySection(val title: String, val entries: List<GlossaryEntry>)

internal val CONTAINER_GLOSSARY: List<GlossarySection> = listOf(
    GlossarySection("图形转译（DirectX → Vulkan）", listOf(
        GlossaryEntry("DXVK",
            "把游戏的 DirectX 9/10/11 画面转译成手机 GPU 能懂的 Vulkan。默认选项，通常也是最快的选择。"),
        GlossaryEntry("VKD3D",
            "作用和 DXVK 一样，但专门针对 DirectX 12 游戏。需要较新的 Vulkan 环境，并不是所有驱动或 GPU 都能用。"),
        GlossaryEntry("WineD3D",
            "较老、较慢的转译器，把 DirectX 转成 OpenGL 而不是 Vulkan。作为兜底方案，DXVK 跑不正常的游戏再试它。"),
        GlossaryEntry("VEGAS",
            "另一套针对部分设备（主要面向 Adreno）调优的 DXVK 类转译器。某款游戏用 DXVK 出问题时可以换它试试。"),
        GlossaryEntry("DirectX (D3D9–12)",
            "Windows 游戏常用的图形接口，D3D9/10/11 较老，D3D12 最新。上面的转译器就是把它们转成手机能用的 Vulkan。"),
        GlossaryEntry("OpenGL",
            "较老的跨平台图形标准，也是备用的渲染后端；不直接用 Vulkan 时，WineD3D 和 Zink 会走它。"),
        GlossaryEntry("Zink",
            "把 OpenGL 转译成 Vulkan，让 OpenGL 游戏和工具也能在只支持 Vulkan 的手机 GPU 上运行。"),
    )),
    GlossarySection("Windows 兼容层", listOf(
        GlossaryEntry("Wine",
            "不需要装 Windows，就能在 Android 上运行 Windows 程序——它会把游戏的 Windows 系统调用实时转译成 Android/Linux 调用。"),
        GlossaryEntry("Proton",
            "Valve 针对游戏强化的 Wine 版本，带了不少提升兼容性和速度的补丁。本应用内置的就是 Proton 系列兼容层。"),
        GlossaryEntry("Container（容器）",
            "给游戏准备的独立虚拟 Windows 环境，自带 C 盘、配置和已装组件。可以理解成每套配置一个沙盒。"),
        GlossaryEntry("Wrapper（图形驱动）",
            "容器用来和 GPU 对话的 Vulkan 驱动层。不同驱动适合不同显卡，Adreno 和 Mali 设备的区别主要在这里体现。"),
    )),
    GlossarySection("在 ARM 上跑 x86 游戏", listOf(
        GlossaryEntry("FEXCore",
            "把游戏的 x86/x64（Intel/AMD）指令转译成手机的 ARM 指令。本应用的主力转译器（主打 arm64ec）。"),
        GlossaryEntry("box64",
            "经典的 x86/x64 转 ARM 转译器，可以作为 FEXCore 的替代引擎，按容器选择。"),
        GlossaryEntry("arm64ec",
            "一种混合构建格式，能让原生 ARM 代码和转译后的 x86 代码高效协同运行。这里较新的 Proton 都在用它。"),
        GlossaryEntry("FEXCore 预设",
            "通过调整对 PC 内存顺序（TSO）的模拟严格度，在兼容性和速度之间做权衡。Stability/Compatibility 最稳；Performance 速度更快但可能不兼容部分游戏；中间档和 Denuvo 预设适合按需选择。"),
    )),
    GlossarySection("GPU 与渲染方式", listOf(
        GlossaryEntry("Vulkan",
            "现代底层图形标准，手机 GPU 直接支持的接口。上面所有转译器最终都会输出 Vulkan。"),
        GlossaryEntry("Mali vs Adreno",
            "手机上最常见的两大 GPU 阵营。Adreno（骁龙）支持最好；Mali（联发科/Exynos）也能跑，但需要额外处理压缩纹理（也就是 BCn 相关设置）。"),
        GlossaryEntry("Turnip",
            "针对 Adreno GPU 的开源 Vulkan 驱动，兼容性和性能通常是这里最好的。"),
        GlossaryEntry("BCn 模拟",
            "PC 游戏常把贴图存成 BCn/DXT/S3TC 压缩格式。Adreno 能直接读，Mali 不行，需要实时转码才能正常显示；否则部分区域会出现黑贴图。"),
        GlossaryEntry("ASTC / ETC2",
            "Mali GPU 能原生读取的压缩纹理格式。BCn 模拟会把游戏贴图转成这些格式。"),
        GlossaryEntry("Adrenotools",
            "自定义 GPU 驱动加载器，用来替换手机自带驱动（例如加载 Turnip），通常在 Adreno 上能获得更好的速度和兼容性。"),
        GlossaryEntry("Vulkan 版本",
            "告诉 DirectX 转译器（DXVK/VKD3D）的 Vulkan 版本上限。会自动受限于驱动实际支持的版本，填得比驱动高不会有额外效果。"),
        GlossaryEntry("GPU 伪装（显卡名）",
            "向游戏报告一个不同的显卡型号。有些游戏看到特定显卡才会解锁高画质或允许启动。默认留作「设备」即报告真实 GPU。"),
        GlossaryEntry("最大显存（VRAM 上限）",
            "限制驱动告诉游戏可用的显存大小。遇到游戏吃爆内存闪退或卡顿时很有用，平时保持默认即可。"),
    )),
    GlossarySection("Turnip 与驱动微调", listOf(
        GlossaryEntry("GMEM（分块渲染）",
            "把画面拆成小块放进高速片上显存里画，省带宽也省电。自动模式只给需要它的 Adreno 710/720/722 开启；强制开启可用于任意 GPU。反面是 sysmem。"),
        GlossaryEntry("sysmem",
            "直接画进系统内存，不用片上高速显存（和 GMEM 相反）。兼容性最稳、是默认选项，但带宽开销更大。强开 GMEM 花屏时切回它。"),
        GlossaryEntry("每帧同步（Sync Every Frame）",
            "每画完一帧都等它完全处理好再画下一帧。能修撕裂、闪烁或错帧，但会限制 CPU 和 GPU 并行，可能掉一点帧率。"),
        GlossaryEntry("并发分块（forcecb / nocb）",
            "分块（binning）是 GPU 把图元分配到各个屏幕小块的步骤。forcecb 强行与渲染并行（可能提速）；nocb 关掉它（可能修某些游戏的画面异常）。进阶选项，按需使用。"),
        GlossaryEntry("deck_emu",
            "把 GPU 伪装成 Steam Deck，让支持的游戏解锁掌机默认画质或操作路径。仅对定制的 Banners-Turnip 驱动有效，普通 Turnip 会忽略。"),
        GlossaryEntry("KHR_present_wait",
            "让游戏等待某帧真正上屏的 Vulkan 扩展。个别驱动实现有 Bug，容易卡死或微顿——「禁用 present_wait」就是用来规避它的。"),
        GlossaryEntry("BCn 模拟 / 转码为 ASTC",
            "在 Mali 等非 Adreno GPU 上需要模拟 BCn/DXT 贴图。「类型」决定用 GPU 计算还是软件解码；缓存可复用结果减少卡顿；「转码为 ASTC」能省显存和带宽。Adreno 原生支持 BCn，无需打开。"),
    )),
    GlossarySection("画面设置", listOf(
        GlossaryEntry("颜色格式：RGBA vs BGRA",
            "红蓝通道的排列顺序。默认 BGRA 对绝大多数游戏都正确；只有画面红蓝颠倒时才切到 RGBA。"),
        GlossaryEntry("渲染缩放 / 超采样",
            "提高渲染分辨率再缩回屏幕可获得更清晰画面（更吃性能）；降低分辨率可换取更高帧率。"),
        GlossaryEntry("帧生成（Frame Generation）",
            "在两帧之间插入额外过渡帧让动作更顺滑，会带来约一帧输入延迟和偶发伪影。内置两种：Win-FG Native（开箱即用）和 LSFG Native（需自行导入 Lossless.dll），均需要 Vulkan 渲染器。"),
        GlossaryEntry("帧率限制（FPS Limiter）",
            "限制游戏最高渲染帧率，能有效降温、省电并让帧率更稳定。打开后可在游戏内菜单实时调整上限数值。"),
        GlossaryEntry("原生渲染（Native rendering）",
            "把游戏画面直接送往屏幕，跳过应用合成器——延迟更低、略微更快，但会禁用颜色交换（RGBA）和呈现模式选择。颜色错误或无法显示时关掉它。"),
        GlossaryEntry("帧生成后的 FPS 读数",
            "不同软件统计位置不同，数值对不上很正常：读游戏原生输出的只会机械乘 2×/3×/4×；本应用的 HUD 统计的是真正送进显示管线的帧数，且上限不会超过屏幕刷新率。"),
        GlossaryEntry("DXVK HUD / 浮层",
            "在屏幕显示 FPS、帧耗时、GPU 负载和驱动信息，只用于排查性能，不会影响游戏本身。"),
        GlossaryEntry("呈现模式（Present mode）",
            "决定画面怎么交给屏幕，在流畅度、延迟和省电之间权衡：FIFO 最稳最省电；Mailbox 适合插帧和排查微卡顿；Immediate 延迟最低但可能撕裂。"),
        GlossaryEntry("FIFO（呈现模式）",
            "默认垂直同步模式：每帧排队等下次刷新上屏。无撕裂、最省电，但会限制帧生成并可能在刷新点附近多等一帧。"),
        GlossaryEntry("Mailbox（呈现模式）",
            "“快速垂直同步”：屏幕永远取最新画好的那一帧，不会堵住游戏。无撕裂、延迟更低，也是帧生成的推荐选项，会略微多耗一点电。"),
        GlossaryEntry("Immediate（呈现模式）",
            "关闭垂直同步：画完立刻上屏，延迟最低，但可能看到画面撕裂。高刷手机屏上通常没必要。"),
        GlossaryEntry("SurfaceFlinger（渲染器）",
            "实验性渲染器，把画面直接交给 Android 显示系统。偶尔更快，但在部分设备上可能异常甚至重启，平时请用 Vulkan。"),
        GlossaryEntry("Fast OpenGL（OpenGL 加速）",
            "让 OpenGL 游戏像 DXVK 一样直接经由 Vulkan 上屏，避免先回读每帧像素。X11 下可提速数倍；Wayland 下始终开启。默认打开，个别游戏异常时关掉即可。"),
        GlossaryEntry("Show OpenGL FPS（显示帧率）",
            "在 OpenGL 游戏左上角显示 Mesa 的帧率数字（GALLIUM_HUD=fps），对 DXVK 游戏无效。默认关闭。"),
        GlossaryEntry("OpenGL 关闭垂直同步",
            "允许 OpenGL 游戏突破屏幕刷新率运行（vblank_mode=0）。可能会撕裂；极少数按帧率算速度的老游戏会变快，请配合帧率限制使用。"),
        GlossaryEntry("着色器卡顿与缓存",
            "首次游玩时游戏需要编译着色器，可能会短暂顿一下。DXVK 着色器缓存会把结果存下来，之后再玩就顺滑了。"),
    )),
    GlossarySection("底层机制", listOf(
        GlossaryEntry("glibc vs bionic",
            "两种不同的 C 运行库。Android 用 bionic，桌面 Linux 用 glibc。本应用的 Wine 和驱动都基于 bionic，glibc 版本无法直接加载。"),
        GlossaryEntry("环境变量",
            "按容器生效的高级开关（如 DXVK_FRAME_RATE=60）。普通玩家通常不用碰，进阶用户可用来精细调优。"),
        GlossaryEntry("同步模式（esync / ntsync / fsync / wineserver）",
            "决定游戏线程之间怎么互相等待。更快的方式能明显降低 CPU 开销和微卡顿；兼容层不支持的选项会置灰。"),
        GlossaryEntry("esync",
            "默认同步模式，用 Linux 事件文件处理大部分等待，无需每次走 wineserver，速度快且成熟（WINEESYNC=1）。"),
        GlossaryEntry("ntsync",
            "模拟 Windows 原生同步机制，最准确也够快（用户态实现，无需内核支持）。若启动失败会自动退回 esync（WINENTSYNC=1）。"),
        GlossaryEntry("fsync",
            "Steam Deck 等 Linux 桌面常用的快速同步，依赖 Android 限制应用访问的内核特性，因此在这里始终不可用。"),
        GlossaryEntry("wineserver（同步）",
            "所有等待都走 Wine 后台服务。最慢也最吃 CPU，但兼容性最好，其他模式卡死或异常时用它排查（WINEESYNC=0）。"),
        GlossaryEntry("DLL 覆盖",
            "告诉 Wine 优先用游戏自带的系统文件（native）还是 Wine 内置版本（builtin），常用于修复自带特殊 DLL 的游戏。"),
        GlossaryEntry("运行库组件",
            "游戏依赖的 Windows 组件（如 Visual C++、.NET、DirectX）。游戏提示缺 DLL 时可在组件页安装。"),
    )),
    GlossarySection("手柄与音频", listOf(
        GlossaryEntry("XInput vs DInput",
            "Windows 游戏读取手柄的两种接口。XInput 是现代 Xbox 手柄标准；DInput 是较老的接口，按游戏需求对应即可。"),
        GlossaryEntry("独占输入",
            "把手柄独占交给当前游戏，避免 Android 系统和游戏争抢输入（常用于修复按键重复或失灵）。"),
        GlossaryEntry("MIDI 音色库",
            "用于播放老游戏的 MIDI 背景音乐。只有使用 MIDI 的老游戏没声音时才需要设置。"),
        GlossaryEntry("陀螺仪瞄准",
            "利用手机姿态传感器辅助瞄准：可设置按角速度还是角度瞄准、激活按键、映射目标（右摇杆/左摇杆/鼠标）以及灵敏度。"),
        GlossaryEntry("音频驱动（ALSA / PulseAudio）",
            "决定游戏声音怎么输出到 Android。ALSA 简单省资源（默认）；PulseAudio 功能更全，没声音或破音时可切换试试。"),
    )),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContainerGlossarySheet(onDismiss: () -> Unit, initialQuery: String = "") {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cs = MaterialTheme.colorScheme
    // A per-field help icon opens the sheet pre-filtered to that term (initialQuery); the general
    // "What is all this?" button opens it unfiltered (initialQuery == "").
    var query by remember { mutableStateOf(initialQuery) }

    // Flatten + filter. A section is shown only if it has any matching entries.
    val q = query.trim()
    val sections = remember(q) {
        if (q.isEmpty()) CONTAINER_GLOSSARY
        else CONTAINER_GLOSSARY.mapNotNull { section ->
            val hits = section.entries.filter {
                it.term.contains(q, ignoreCase = true) || it.definition.contains(q, ignoreCase = true)
            }
            if (hits.isEmpty()) null else section.copy(entries = hits)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        DeckDialogBars()
        DeckDialogScaled {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(
                    "这是什么？",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "用大白话解释各项设置的作用，点开或搜索词条查看。",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                )
                XmbTapToEdit(Modifier.fillMaxWidth()) { fieldModifier, stopEditing ->
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("搜索词条") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = fieldModifier,
                        keyboardActions = xmbDoneActions(stopEditing),
                    )
                }
                Spacer(Modifier.padding(top = 8.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sections.forEach { section ->
                        item(key = "sec:${section.title}") {
                            Text(
                                section.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = cs.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                            )
                        }
                        items(section.entries, key = { "${section.title}:${it.term}" }) { entry ->
                            Surface(
                                color = cs.surfaceVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(entry.term, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        entry.definition,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (sections.isEmpty()) {
                        item {
                            Text(
                                com.winlator.star.ui.simple.T("No terms match \"%1\$s\".", q),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        }
                    }
                    item { Spacer(Modifier.padding(bottom = 16.dp)) }
                }
            }
        }
    }
}
