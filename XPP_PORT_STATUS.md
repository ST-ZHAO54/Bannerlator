# PocketDeck X++（`ludashix11`）移植进度

> 分支：`pocketdeck-xpp`（基于 `pocketdeck-3.5` / `ec5cd657`，不影响 `pocketdeck-3.5`）  
> 上游来源：`https://github.com/StevenMXZ/Winlator-Ludashi`（分支 `5.0`）

## 阶段 1（已完成）
- 已引入并接入 CMake 构建 **`app/src/main/cpp/vulkan_pacer/`**（`VkLayer_vulkan_pacer`：`pacer_layer.cpp` + `pacer_state.h`，零外部依赖，负责 Vulkan present 帧节奏与 1 帧 GPU 队列上限控制）。
- 已将 **`app/src/main/cpp/ludashix11/`** 完整源码（191 个文件，约 2.0 MB）暂存到仓库中（暂未挂载 `add_subdirectory`，避免缺失依赖导致 CI 变红）。

## 阶段 2（待完成：打通 `libludashix11.so` 编译与依赖）
`ludashix11/CMakeLists.txt` 外部依赖清单：
1. `winlator/renderer/displayx_protocol.hpp`、`egl_upscale_shaders.hpp`、`renderer_metrics.hpp`
2. `winlator/renderer/zerofg/displayx_zerofg.hpp`（及 `zerofg_host`）
3. `effectcomposer_shaders`（生成的 `*_spv.h`：fsr/sgsr/lanczos/lsr/tonemap/postfx 等）
4. 对齐 `VulkanDriver.h` / `VulkanRendererContext.h` 接口（Ludashi 版目录布局与 Bannerlator 不同）

## 阶段 3（待完成：接入第三个显示后端选项 `X++`）
1. 为 `ludashix11/src/native_jni.cpp` 添加对应 Java/Kotlin JNI 包装类。
2. `Container.java` 新增 `DISPLAY_BACKEND_XPP`，设置界面下拉框增加 `X++`（保留 `X11` 与 `Wayland`）。
3. `XServerDisplayActivity.java` 接入 `X++` 会话生命周期、Surface、触控/手柄输入与退出清理。
4. 在 8e5 上实测 **PES 2017** 并收集帧时间对比。
