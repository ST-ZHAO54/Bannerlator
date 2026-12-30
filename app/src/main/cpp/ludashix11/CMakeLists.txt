cmake_minimum_required(VERSION 3.22.1)
if(CMAKE_SOURCE_DIR STREQUAL CMAKE_CURRENT_SOURCE_DIR)
    project(LudashiX11 LANGUAGES C CXX)
endif()

file(GLOB CORE_SOURCES CONFIGURE_DEPENDS core/*.cpp core/io/*.cpp core/cursor/*.cpp base/*.cpp)
set(NATIVE_SOURCES
    src/native_drawable.cpp
    src/native_screen.cpp
    src/native_extensions.cpp
    src/native_glx.cpp
    src/native_randr.cpp
    src/native_compat.cpp
    src/native_xinput.cpp
    src/native_displayx_bridge.cpp
)

if(ANDROID)
    # All Ludashi renderer sources live isolated under ../ludashi_renderer and use
    # ludashi_* target names so they never collide with Bannerlator's own winlator/,
    # vulkan_renderer, or waylandrs targets.
    set(LUDASHI_RENDERER_DIR ${CMAKE_CURRENT_SOURCE_DIR}/../ludashi_renderer)
    set(LUDASHI_VULKAN_DIR ${LUDASHI_RENDERER_DIR}/vulkan)

    include(FetchContent)
    if(DEFINED ENV{VULKAN_HEADERS} AND EXISTS "$ENV{VULKAN_HEADERS}/vulkan/vulkan.h")
        set(ZEROFG_VULKAN_HEADERS_DIR "$ENV{VULKAN_HEADERS}" CACHE PATH "" FORCE)
    elseif(CMAKE_SYSROOT AND EXISTS "${CMAKE_SYSROOT}/usr/include/vulkan/vulkan.h")
        set(ZEROFG_VULKAN_HEADERS_DIR "${CMAKE_SYSROOT}/usr/include" CACHE PATH "" FORCE)
    endif()
    set(ZEROFG_PREBUILT_SHADERS "ON" CACHE STRING "" FORCE)
    FetchContent_Declare(
        zerofg
        URL https://github.com/ZeroFGLabs/ZeroFG/archive/1e4b887c535d68d94051a9603026d04f60994e0b.tar.gz
        URL_HASH SHA256=a7431054a0e3d9333b984c805c7008fcfe2d5bf156404b5cd5d542498f990f2a
    )
    FetchContent_MakeAvailable(zerofg)
    set_target_properties(zerofg PROPERTIES POSITION_INDEPENDENT_CODE ON)

    # EffectComposer SPIR-V headers (isolated target name: ludashi_effectcomposer_shaders).
    set(LUDASHI_EFFECTCOMPOSER_SHADERS
        color_swap copy_rgba crt hdr vivid anime filmic gameclarity tonemap postfx
        upscale_sgsr upscale_fsr upscale_fsr_rcas upscale_lanczos upscale_lsr
    )
    set(LUDASHI_EFFECTCOMPOSER_SHADER_DIR ${LUDASHI_RENDERER_DIR}/effectcomposer/shaders)
    set(LUDASHI_EFFECTCOMPOSER_SHADER_HEADERS)
    foreach(SHADER ${LUDASHI_EFFECTCOMPOSER_SHADERS})
        add_custom_command(
            OUTPUT ${CMAKE_CURRENT_BINARY_DIR}/${SHADER}_spv.h
            COMMAND glslangValidator -V --vn ${SHADER}_spv -x
                    -o ${CMAKE_CURRENT_BINARY_DIR}/${SHADER}_spv.h
                    ${LUDASHI_EFFECTCOMPOSER_SHADER_DIR}/${SHADER}.comp
            DEPENDS ${LUDASHI_EFFECTCOMPOSER_SHADER_DIR}/${SHADER}.comp
            COMMENT "Compiling Ludashi ${SHADER}.comp -> ${SHADER}_spv.h"
        )
        list(APPEND LUDASHI_EFFECTCOMPOSER_SHADER_HEADERS ${CMAKE_CURRENT_BINARY_DIR}/${SHADER}_spv.h)
    endforeach()
    add_custom_target(ludashi_effectcomposer_shaders DEPENDS ${LUDASHI_EFFECTCOMPOSER_SHADER_HEADERS})

    # Isolated ZeroFG host static library (ludashi_zerofg_host).
    add_library(ludashi_zerofg_host STATIC
        ${LUDASHI_RENDERER_DIR}/zerofg/zerofg_engine.cpp
        ${LUDASHI_RENDERER_DIR}/zerofg/zerofg_present_thread.cpp
        ${LUDASHI_RENDERER_DIR}/zerofg/zerofg_displayx_pacer.cpp
        ${LUDASHI_RENDERER_DIR}/zerofg/displayx_zerofg.cpp
    )
    set_target_properties(ludashi_zerofg_host PROPERTIES
        POSITION_INDEPENDENT_CODE ON
        CXX_STANDARD 20
        CXX_STANDARD_REQUIRED ON
    )
    add_dependencies(ludashi_zerofg_host ludashi_effectcomposer_shaders)
    target_compile_options(ludashi_zerofg_host PRIVATE -O2 -Wall -Wextra -Wno-unused-parameter -fvisibility=hidden)
    target_include_directories(ludashi_zerofg_host PUBLIC
        ${LUDASHI_RENDERER_DIR}
    )
    target_include_directories(ludashi_zerofg_host PRIVATE
        ${CMAKE_CURRENT_BINARY_DIR}
    )
    target_link_libraries(ludashi_zerofg_host PUBLIC
        zerofg::zerofg
        adrenotools
        log
        android
        dl
    )

    # Ludashi window shader headers (isolated target name: ludashi_window_shaders).
    set(LUDASHI_WINDOW_SHADER_HEADERS)
    foreach(PAIR
        "window.vert:window_vert.h:window_vert_code"
        "window.frag:window_frag.h:window_frag_code"
        "window_sgsr.frag:window_sgsr_frag.h:window_sgsr_frag_code"
        "window_fsr1.frag:window_fsr1_frag.h:window_fsr1_frag_code"
        "window_lanczos.frag:window_lanczos_frag.h:window_lanczos_frag_code"
        "window_stretch.frag:window_stretch_frag.h:window_stretch_frag_code"
        "window_postfx.frag:window_postfx_frag.h:window_postfx_frag_code"
        "window_lsr.frag:window_lsr_frag.h:window_lsr_frag_code"
    )
        string(REPLACE ":" ";" PAIR_LIST "${PAIR}")
        list(GET PAIR_LIST 0 SRC_NAME)
        list(GET PAIR_LIST 1 OUT_NAME)
        list(GET PAIR_LIST 2 VAR_NAME)
        add_custom_command(
            OUTPUT ${CMAKE_CURRENT_BINARY_DIR}/${OUT_NAME}
            COMMAND glslangValidator -V --vn ${VAR_NAME} -x
                    -o ${CMAKE_CURRENT_BINARY_DIR}/${OUT_NAME}
                    ${LUDASHI_VULKAN_DIR}/${SRC_NAME}
            DEPENDS ${LUDASHI_VULKAN_DIR}/${SRC_NAME}
            COMMENT "Compiling Ludashi ${SRC_NAME} -> ${OUT_NAME}"
        )
        list(APPEND LUDASHI_WINDOW_SHADER_HEADERS ${CMAKE_CURRENT_BINARY_DIR}/${OUT_NAME})
    endforeach()
    add_custom_target(ludashi_window_shaders DEPENDS ${LUDASHI_WINDOW_SHADER_HEADERS})

    # Generate patched VulkanRendererContext_legacy.cpp inside build dir (matches Ludashi 5.0).
    set(LUDASHI_VULKAN_CONTEXT_SOURCE ${LUDASHI_VULKAN_DIR}/VulkanRendererContext.cpp)
    set(LUDASHI_VULKAN_CONTEXT_LEGACY ${CMAKE_CURRENT_BINARY_DIR}/VulkanRendererContext_legacy.cpp)
    set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS ${LUDASHI_VULKAN_CONTEXT_SOURCE})
    file(READ ${LUDASHI_VULKAN_CONTEXT_SOURCE} VULKAN_CONTEXT_TEXT)

    set(PIPELINE_OPT_INCLUDE_MARKER "#include <dlfcn.h>\n")
    string(FIND "${VULKAN_CONTEXT_TEXT}" "${PIPELINE_OPT_INCLUDE_MARKER}" PIPELINE_OPT_INCLUDE_POS)
    if(PIPELINE_OPT_INCLUDE_POS EQUAL -1)
        message(FATAL_ERROR "Ludashi VulkanRendererContext.cpp changed: pipeline-opt include marker not found")
    endif()
    string(REPLACE
        "${PIPELINE_OPT_INCLUDE_MARKER}"
        "#include <dlfcn.h>\n#include \"VulkanRendererPipelineOpt.h\"\n"
        VULKAN_CONTEXT_TEXT
        "${VULKAN_CONTEXT_TEXT}")

    set(PIPELINE_OPT_DESTROY_MARKER "    vk_.DeviceWaitIdle(device);\n    for (auto& [id, wt] : texMap) destroyWinTex(wt);")
    string(FIND "${VULKAN_CONTEXT_TEXT}" "${PIPELINE_OPT_DESTROY_MARKER}" PIPELINE_OPT_DESTROY_POS)
    if(PIPELINE_OPT_DESTROY_POS EQUAL -1)
        message(FATAL_ERROR "Ludashi VulkanRendererContext.cpp changed: pipeline-opt destroy marker not found")
    endif()
    string(REPLACE
        "${PIPELINE_OPT_DESTROY_MARKER}"
        "    vk_.DeviceWaitIdle(device);\n    VulkanRendererDestroyOpaquePipeline(this);\n    for (auto& [id, wt] : texMap) destroyWinTex(wt);"
        VULKAN_CONTEXT_TEXT
        "${VULKAN_CONTEXT_TEXT}")

    set(LANCZOS_DESTROY_MARKER "    if (fsr1Pipeline != VK_NULL_HANDLE) vk_.DestroyPipeline(device, fsr1Pipeline, nullptr);\n")
    string(FIND "${VULKAN_CONTEXT_TEXT}" "${LANCZOS_DESTROY_MARKER}" LANCZOS_DESTROY_POS)
    if(LANCZOS_DESTROY_POS EQUAL -1)
        message(FATAL_ERROR "Ludashi VulkanRendererContext.cpp changed: Lanczos destroy marker not found")
    endif()
    string(REPLACE
        "${LANCZOS_DESTROY_MARKER}"
        "    if (fsr1Pipeline != VK_NULL_HANDLE) vk_.DestroyPipeline(device, fsr1Pipeline, nullptr);\n    if (lanczosPipeline != VK_NULL_HANDLE) vk_.DestroyPipeline(device, lanczosPipeline, nullptr);\n"
        VULKAN_CONTEXT_TEXT
        "${VULKAN_CONTEXT_TEXT}")

    set(RECORD_CMD_MARKER "void VulkanRendererContext::recordCmdBuf(VkCommandBuffer cb, uint32_t imgIdx,")
    set(RENDER_LOOP_MARKER "\nvoid VulkanRendererContext::renderLoop() {")
    string(FIND "${VULKAN_CONTEXT_TEXT}" "${RECORD_CMD_MARKER}" RECORD_CMD_POS)
    string(FIND "${VULKAN_CONTEXT_TEXT}" "${RENDER_LOOP_MARKER}" RENDER_LOOP_POS)
    if(RECORD_CMD_POS EQUAL -1 OR RENDER_LOOP_POS EQUAL -1)
        message(FATAL_ERROR "Ludashi VulkanRendererContext.cpp changed: unable to isolate legacy recordCmdBuf")
    endif()
    string(REPLACE
        "${RECORD_CMD_MARKER}"
        "#if 0\n${RECORD_CMD_MARKER}"
        VULKAN_CONTEXT_TEXT
        "${VULKAN_CONTEXT_TEXT}")
    string(REPLACE
        "${RENDER_LOOP_MARKER}"
        "\n#endif\n${RENDER_LOOP_MARKER}"
        VULKAN_CONTEXT_TEXT
        "${VULKAN_CONTEXT_TEXT}")

    set(FILTER_CREATE_MARKER "    if (mode == 3 && fsr1Pipeline == VK_NULL_HANDLE) createFsr1Pipeline();\n")
    string(FIND "${VULKAN_CONTEXT_TEXT}" "${FILTER_CREATE_MARKER}" FILTER_CREATE_POS)
    if(FILTER_CREATE_POS EQUAL -1)
        message(FATAL_ERROR "Ludashi VulkanRendererContext.cpp changed: filter creation marker not found")
    endif()
    string(REPLACE
        "${FILTER_CREATE_MARKER}"
        "    if (mode == 3 && fsr1Pipeline == VK_NULL_HANDLE) createFsr1Pipeline();\n    if (mode == 4 && lanczosPipeline == VK_NULL_HANDLE) createLanczosPipeline();\n"
        VULKAN_CONTEXT_TEXT
        "${VULKAN_CONTEXT_TEXT}")

    string(REPLACE
        "auto modeName=[](int m){ return m==1?\"NEAREST\":m==2?\"SGSR\":m==3?\"FSR1\":\"LINEAR\"; };"
        "auto modeName=[](int m){ return m==1?\"NEAREST\":m==2?\"SGSR\":m==3?\"FSR\":m==4?\"LANCZOS2\":m==5?\"COLOR_BOOST\":m==6?\"LSR\":\"LINEAR\"; };"
        VULKAN_CONTEXT_TEXT
        "${VULKAN_CONTEXT_TEXT}")
    string(REPLACE
        "filterMode, filterMode==3?\"FSR1\":filterMode==2?\"SGSR\":filterMode==1?\"NEAREST\":\"LINEAR\");"
        "filterMode, filterMode==6?\"LSR\":filterMode==5?\"COLOR_BOOST\":filterMode==4?\"LANCZOS2\":filterMode==3?\"FSR\":filterMode==2?\"SGSR\":filterMode==1?\"NEAREST\":\"LINEAR\");"
        VULKAN_CONTEXT_TEXT
        "${VULKAN_CONTEXT_TEXT}")

    file(WRITE ${LUDASHI_VULKAN_CONTEXT_LEGACY} "${VULKAN_CONTEXT_TEXT}")

    # Isolated Ludashi WFG static library (ludashi_wfg): provides vkr_dis_* and vkr_wfg_*
    # without colliding with Bannerlator's own winlator/wfg target.
    add_subdirectory(${LUDASHI_RENDERER_DIR}/wfg ${CMAKE_CURRENT_BINARY_DIR}/ludashi_wfg)

    set(LUDASHI_RENDERER_SOURCES
        ${LUDASHI_VULKAN_CONTEXT_LEGACY}
        ${LUDASHI_VULKAN_DIR}/VulkanRendererLsr.cpp
        ${LUDASHI_VULKAN_DIR}/VulkanRendererFilters.cpp
        ${LUDASHI_VULKAN_DIR}/VulkanRendererWfg.cpp
        ${LUDASHI_VULKAN_DIR}/zerofg/vkr_zerofg.cpp
        ${LUDASHI_VULKAN_DIR}/VulkanRendererPipelineOpt.cpp
        ${LUDASHI_VULKAN_DIR}/vk_dispatch.c
        ${LUDASHI_VULKAN_DIR}/lsfg/lsfg_dll.c
        ${LUDASHI_VULKAN_DIR}/lsfg/lsfg_dxbc.cpp
        ${LUDASHI_VULKAN_DIR}/lsfg/lsfg_common.cpp
        ${LUDASHI_VULKAN_DIR}/lsfg/lsfg_shaders.cpp
        ${LUDASHI_VULKAN_DIR}/lsfg/lsfg_mipmaps.cpp
        ${LUDASHI_VULKAN_DIR}/lsfg/lsfg_generate.cpp
        ${LUDASHI_VULKAN_DIR}/lsfg/lsfg_alpha.cpp
        ${LUDASHI_VULKAN_DIR}/lsfg/lsfg_beta.cpp
        ${LUDASHI_VULKAN_DIR}/lsfg/lsfg_gamma.cpp
        ${LUDASHI_VULKAN_DIR}/lsfg/lsfg_delta.cpp
        ${LUDASHI_VULKAN_DIR}/lsfg/lsfg_chain.cpp
        ${LUDASHI_VULKAN_DIR}/lsfg/lsfg_pacer.cpp
        ${LUDASHI_VULKAN_DIR}/lsfg/vkr_lsfg.cpp
        ${LUDASHI_VULKAN_DIR}/view_transformation.cpp
        ${LUDASHI_VULKAN_DIR}/xform.cpp
    )

    add_library(ludashix11 SHARED
        ${CORE_SOURCES}
        ${NATIVE_SOURCES}
        ${LUDASHI_RENDERER_SOURCES}
        src/native_renderer.cpp
        src/native_egl_renderer.cpp
        src/native_displayx_renderer.cpp
        src/native_displayx_effects.cpp
        src/native_jni.cpp
    )
    target_compile_definitions(ludashix11 PRIVATE LUDASHI_NATIVE_X11=1 LSFG_DXBC_TRANSLATION=1)

    file(GLOB pipeline_inputs CONFIGURE_DEPENDS
        "${LUDASHI_VULKAN_DIR}/window*.frag"
        "${LUDASHI_VULKAN_DIR}/window.vert"
        "${LUDASHI_VULKAN_DIR}/VulkanRenderer*.cpp"
        "${LUDASHI_VULKAN_DIR}/VulkanRendererContext.h"
        "${LUDASHI_VULKAN_DIR}/native_pipeline_store.h"
    )
    set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS ${pipeline_inputs})
    set(pipeline_hashes "")
    foreach(input IN LISTS pipeline_inputs)
        file(SHA256 "${input}" digest)
        string(APPEND pipeline_hashes "${digest}")
    endforeach()
    string(SHA256 digest "${pipeline_hashes}")
    string(SUBSTRING "${digest}" 0 8 pipeline_build)
    set_property(SOURCE "${LUDASHI_VULKAN_CONTEXT_LEGACY}" APPEND PROPERTY
        COMPILE_DEFINITIONS XPP_PIPELINE_BUILD=0x${pipeline_build}u)

    add_dependencies(ludashix11 ludashi_effectcomposer_shaders ludashi_window_shaders)
    target_include_directories(ludashix11 PRIVATE
        ${LUDASHI_RENDERER_DIR}
        ${LUDASHI_VULKAN_DIR}
        ${CMAKE_CURRENT_SOURCE_DIR}/../vulkan_pacer
        ${CMAKE_CURRENT_BINARY_DIR}
    )
    target_link_libraries(ludashix11 PRIVATE
        android
        log
        vulkan
        EGL
        GLESv2
        adrenotools
        dl
        atomic
        ludashi_wfg
        dxbc
        ludashi_zerofg_host
    )
    set(LUDASHI_TARGET ludashix11)
else()
    add_executable(ludashix11_host ${CORE_SOURCES} ${NATIVE_SOURCES} tests/host_backend.cpp)
    set(LUDASHI_TARGET ludashix11_host)
    target_include_directories(ludashix11_host PRIVATE tests/stubs ${CMAKE_CURRENT_SOURCE_DIR}/../vulkan_pacer)
    target_link_libraries(ludashix11_host PRIVATE pthread)
    target_compile_definitions(ludashix11_host PRIVATE LUDASHI_HOST_TEST=1)
    add_executable(ludashix11_renderer_test tests/test_renderer.cpp src/native_renderer.cpp
        src/native_drawable.cpp)
    target_include_directories(ludashix11_renderer_test PRIVATE tests/renderer_stubs tests/stubs ${CMAKE_CURRENT_SOURCE_DIR}/../vulkan_pacer . include third_party)
    target_compile_features(ludashix11_renderer_test PRIVATE cxx_std_20)
    target_compile_options(ludashix11_renderer_test PRIVATE -include ${CMAKE_CURRENT_SOURCE_DIR}/include/common.h)
    target_link_libraries(ludashix11_renderer_test PRIVATE pthread)
endif()

set_target_properties(${LUDASHI_TARGET} PROPERTIES CXX_STANDARD 20 CXX_STANDARD_REQUIRED ON)
target_include_directories(${LUDASHI_TARGET} PRIVATE . include third_party)
target_compile_definitions(${LUDASHI_TARGET} PRIVATE FMT_HEADER_ONLY=1)
target_compile_options(${LUDASHI_TARGET} PRIVATE
    "$<$<COMPILE_LANGUAGE:CXX>:-include;${CMAKE_CURRENT_SOURCE_DIR}/include/common.h>"
    -Wall -Wextra -Wno-unused-parameter -Wno-missing-field-initializers -fvisibility=hidden
)
