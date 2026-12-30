# PocketDeck X++（`ludashix11`）移植进度

> 分支：`pocketdeck-xpp`（基于 `pocketdeck-3.5` / `ec5cd657`，不影响 `pocketdeck-3.5`）  
> 上游来源：`https://github.com/StevenMXZ/Winlator-Ludashi`（分支 `5.0`）

## 阶段 1（已完成并 CI 绿过）
- 引入并编译 **`app/src/main/cpp/vulkan_pacer/`**（`libVkLayer_vulkan_pacer.so`，负责 Vulkan present 帧节奏与 1 帧 GPU 队列上限控制）。
- CI Run `52681000879` 已绿通过。

## 阶段 2（进行中：依赖已全部就位，待接入 CMake 并编译 `libludashix11.so`）
- 已将 Ludashi 渲染器目录隔离复制到 **`app/src/main/cpp/ludashi_renderer/`**（1.7 MB：含 `displayx*`、`effectcomposer`、`zerofg`、`vulkan`），避免与 Bannerlator 自身 `winlator/` 冲突。
- 已修改 `app/src/main/cpp/ludashix11/` 中全部 6 处相对路径引用，指向 `../../ludashi_renderer/`。
- 已将 `ludashix11/src/native_jni.cpp` 中的 JNI 包名宏从 `com_winlator_cmod_widget_NativeX11View_` 改为 **`com_winlator_star_widget_NativeX11View_`**。
- 下一步：
  1. 在 `app/src/main/cpp/ludashix11/CMakeLists.txt` 中为 `libludashix11.so` 配置 `effectcomposer_shaders`（`glslangValidator`）、`zerofg_host`（FetchContent `zerofg`）及隔离后的 `ludashi_renderer/` 源码列表。
  2. 推送并在 GitHub Actions 中编绿 `libludashix11.so`（同时保证 `libVkLayer_vulkan_pacer.so` 继续绿过）。

## 阶段 3（待完成：接入第三个显示后端选项 `X++`）
- 仅需适配 3 个 Java 胶水文件（共 618 行）：`NativeX11Component.java`、`NativeX11View.java`、`NativeX11InputProxy.java`。
- `Container.java` 新增 `DISPLAY_BACKEND_XPP`，设置界面增加 `X++` 下拉项（保留 `X11` 与 `Wayland`）。
- `XServerDisplayActivity.java` 接入 `X++` 生命周期、Surface 与输入回调。
