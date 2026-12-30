# PocketDeck X++（`ludashix11`）移植进度

> 分支：`pocketdeck-xpp`（基于 `pocketdeck-3.5` / `ec5cd657`，不影响 `pocketdeck-3.5`）  
> 上游来源：`https://github.com/StevenMXZ/Winlator-Ludashi`（分支 `5.0`）

## 阶段 1（已完成并 CI 绿过）
- 引入并编译 **`app/src/main/cpp/vulkan_pacer/`**（`libVkLayer_vulkan_pacer.so`，负责 Vulkan present 帧节奏与 1 帧 GPU 队列上限控制）。
- CI Run `52681000879`：`conclusion = success`。

## 阶段 2a（已完成并 CI 绿过）
- 提交 `c371470f`：将 Ludashi 5.0 的 `winlator/renderer/` 隔离复制到 **`app/src/main/cpp/ludashi_renderer/`**（1.7 MB），修改 `ludashix11/` 中全部 6 处相对路径引用指向 `../../ludashi_renderer/`，并将 `native_jni.cpp` 中 JNI 宏改为 `com_winlator_star_widget_NativeX11View_`。
- CI Run `52683964483`：`conclusion = success`。

## 阶段 2b（已完成并 CI 绿过）
- `.github/workflows/_build.yml`：在 `Build with Gradle` 前补充无条件安装 `glslang-tools`（保证 `glslangValidator` 可用），仍保持仅编 `standard` 单版本。
- `app/src/main/cpp/ludashix11/CMakeLists.txt`：完整重写为独立隔离目标，不覆盖 Bannerlator 现有 `vulkan_renderer` / `wfg`：
  - `FetchContent` 拉取 `zerofg`（带 SHA256 校验）
  - `ludashi_effectcomposer_shaders`（编译 15 个 `effectcomposer/shaders/*.comp` → `*_spv.h`）
  - `ludashi_window_shaders`（编译 8 个 `window*.vert/frag` → `window_*_h`）
  - `ludashi_zerofg_host`（静态库）
  - `ludashi_wfg`（静态库，从 `ludashi_renderer/wfg/` 编译 Ludashi 原版 `vkr_dis.c`、`vk_dispatch.c`、`../vulkan/wfg/vkr_wfg.cpp`）
  - 生成隔离的 `VulkanRendererContext_legacy.cpp` 并编译 `ludashix11`（`libludashix11.so`），复用 Bannerlator 现有的 `dxbc` 静态库
- `app/src/main/cpp/CMakeLists.txt`：挂载 `add_subdirectory(ludashix11)`。
- **CI Run `52686122825`**：推进到 `[274/299]`（`glslangValidator`、`zerofg`、`effectcomposer`、`lsfg_dxbc.cpp`、`native_displayx_bridge.cpp` 全部通过）；唯一报错为复用了 Bannerlator `winlator/wfg/vkr_dis.h` 导致 `ludashi_renderer/vulkan/wfg/vkr_wfg.cpp` 找不到 `vkr_dis_bind_dispatch` / `vkr_dis_create_with_cache` / `vkr_dis_set_direct_output`。
- **修复 1（`82ad2a99`）**：引入隔离的 `app/src/main/cpp/ludashi_renderer/wfg/`（重命名目标为 `ludashi_wfg`），移除 `ludashix11/CMakeLists.txt` 中残留的 `../winlator/wfg` include 与 `wfg` 链接；确认 `wfg_vkd_*` 与 `vkd_*` 符号无冲突。
- **CI Run `52688009197`**：推进到 `[323/324]`，仅在最终链接 `libludashix11.so` 时报唯一未定义符号 `vkGetAndroidHardwareBufferPropertiesANDROID`（`native_displayx_effects.cpp:536`）。
- **修复 2（`c944d47e`）**：在 `native_displayx_effects.cpp` 中改为通过 `vkGetDeviceProcAddr(device, "vkGetAndroidHardwareBufferPropertiesANDROID")` 动态获取函数指针并判空调用（兼容 `minSdk 26` 且避免设备重建时复用旧指针）。
- **CI Run `52690400956`**：`conclusion = success`，已产出 `Bannerlator-main-standard` APK artifact（约 604 MB），`libludashix11.so` 与 `libVkLayer_vulkan_pacer.so` 均已编译链接通过。

## 阶段 3（已完成：接入第三个显示后端选项 `X++`，待 CI 验证）
- 新增 3 个 Java 胶水文件（包名适配为 `com.winlator.star`，移除 Ludashi 私有类依赖）：
  - `app/src/main/java/com/winlator/star/xenvironment/components/NativeX11Component.java`
  - `app/src/main/java/com/winlator/star/widget/NativeX11InputProxy.java`（含空指针回退到 `super.injectPointerMove*`）
  - `app/src/main/java/com/winlator/star/widget/NativeX11View.java`（含 `System.loadLibrary("ludashix11")`，全部 30 个 `native` 方法签名与 `native_jni.cpp` 100% 对齐，已通过脚本校验）
- `app/src/main/java/com/winlator/star/container/Container.java`：新增 `DISPLAY_BACKEND_XPP = "xpp"` 与 `isXppBackend()`，保持默认值仍为 `DISPLAY_BACKEND_X11`。
- UI 选项（保留原有 `X11` 与 `Wayland`，新增简体中文说明）：
  - `ContainerDetailViewModel.kt`：新增 `isXppBackend` 并正确持久化 `DISPLAY_BACKEND_XPP`。
  - `ContainerDetailScreen.kt`：容器设置下拉增加 `X++`（第 3 项）。
  - `ShortcutsScreen.kt`：游戏快捷方式覆盖下拉增加 `强制 X++`（第 4 项）。
  - `SettingsRegistry.kt`：Deck 设置分段控件增加 `X++`。
- `app/src/main/java/com/winlator/star/XServerDisplayActivity.java`：接入 `xppMode` 与 `NativeX11View` 生命周期（创建、Surface、前后台 pause/resume、销毁、窗口映射回调 `assignYserverTaskAffinity`、失败自动回退到 Java X11），并为 `xServerView.getRenderer()` 补充 NPE 保护；不改变原有 Java X11 与 Wayland 执行路径。
- **CI Run `52693584603`（`e6a58138`）**：全部 C++ 原生库、全部 Kotlin 代码及新增 Java 胶水/容器类 0 错误通过；仅 `XServerDisplayActivity.java` 4 处（`14444`/`14456`/`14503`/`14506`）因 `renderer` 局部变量被包入 `if (!xppMode)` 作用域而报找不到符号。
- **修复**：在 `setupUI()` 下方重新通过 `final HostRenderer renderer = xServerView != null ? xServerView.getRenderer() : null;` 安全获取并判空（`xppMode` 下同步全屏模式至 `nativeX11View`）。
- **CI Run `52696042817`（`3d179c26`）**：已产出 APK，实机（一加 SM8850）点击进入游戏闪退。
- **静态排查结论与修复**：
  - 【确定性启动闪退根因】`TouchpadView.java` 第 164/167 行 `updateXform()` 无条件调用 `xServer.getRenderer().getFullscreenMode()` 与 `getScreenAlignment()`；`xppMode` 下未调用 `xServer.setRenderer(...)`，导致首次布局 `onSizeChanged()` / `toggleFullscreen()` 必抛 `NullPointerException`。已改为判空（`xppMode` 下读取 `NativeX11View.isFullscreen()` 映射 `FULLSCREEN_STRETCH` / `FULLSCREEN_FIT`）。
  - 【防御性修复】`XServerDisplayActivity.java` 第 2910 行 `state.onToggleFullscreen` 无条件调用 `xServerView.getRenderer().getFullscreenMode()`，已补齐判空（回退读取 `XServerDrawerState`）。
  - 【已核验无问题】`ludashix11/src/native_jni.cpp` 无 `cmod` 残留（`ludashi_renderer/renderer_jni.*`、`vulkan_jni.cpp` 未参与 `libludashix11.so` 编译）；`minifyEnabled false`（无 R8 混淆问题）。
- **CI Run `52699730728`（`ce2beeb1`）实机复测**：已能正常进入 PES 2017 并显示画面，但回放出现慢动作（帧率锁死半刷 30fps / 性能偏低）。
- **回放慢速根因排查与修复**：
  1. **`presentMode` 硬编码为 FIFO（`2`）**：`XServerDisplayActivity.java` 构造 `NativeX11View` 时硬编码传入 `2`（`VK_PRESENT_MODE_FIFO_KHR`），而 Ludashi 5.0 默认为 `1`（`VK_PRESENT_MODE_MAILBOX_KHR`）；PES 2017 回放后处理较重，FIFO 下略超 16.6ms 即跌至半刷 30fps 慢动作。现改为按 `resolvedRendererPresentMode()` 映射（仅显式 `fifo` 用 `2`，默认 `1` = MAILBOX）。
  2. **性能优化模块被误包入 `if (!xppMode)`**：`TempWatchdog`、`PerfPriority`、`GalaxyPerfManager`、`GameModeSignal.enterGameplay`（一加/ColorOS 游戏模式信号）、`GameThreadHints.start`（SM8850 ADPF 提频）及初始 `applyFpsLimit` 此前在 X++ 下全部未执行。现已移出分支，X++ 与 X11/Wayland 共享全部性能提示。
  3. **刷新率投票与动态限帧未接通 X++**：`routeVrrVote` 与 `applyFpsLimit` 补齐对 `nativeX11View` 的 `applySurfaceFrameRate` 与 `setFpsLimit` 调用。
  4. 已核验 `NativeX11View` 默认关闭 `postFX` / `frameGen` / `VulkanPacer`，无特效误开或双重限帧。
