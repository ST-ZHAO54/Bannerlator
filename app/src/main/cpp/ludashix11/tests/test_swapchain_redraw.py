#!/usr/bin/env python3
"""Drive the real X++ renderer adapter through the production swapchain rebuild exit.

Use the existing host Vulkan double, substituting only the rebuild result. A
native Draw consumes a single scene wake. There is no renderLoop to retry it.
"""
import os
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
source = (root.parent / "ludashi_renderer/vulkan/VulkanRendererContext.cpp").read_text()
start = source.index("if (fbResized.load())", source.index("void VulkanRendererContext::renderFrame("))
end = source.index("if (swapchain==VK_NULL_HANDLE", start)
# Skip the actual device drain and resource allocations, keep the branch
# after createSwapchain/createFramebuffers/createCmdBufs finishes or throws.
failure = source.index("swapchain recreate failed", start, end)
result = source[source.index("}", failure, end) + 1:end]
stub = (root / "tests/renderer_stubs/VulkanRendererContext.h").read_text()
stub = stub.replace("void onSurfaceResized(int, int) {}", """
    std::atomic<bool> fbResized{}, swapchainRetryPending{}, needsRender{};
    bool failRebuild{};
    int rebuilds{};
    void onSurfaceResized(int, int) { fbResized = true; }""")
branch = """
#define LUDASHI_NATIVE_X11 1
        if (fbResized.load()) {
            ++rebuilds;
            const bool ok = !failRebuild;
            if (!ok) swapchainRetryPending = true;
""" + result + """
#undef LUDASHI_NATIVE_X11
"""
needle = "if (acquireFails) return;"
assert stub.count(needle) == 1
stub = stub.replace(needle, branch + needle)
harness = r"""
#include "native_screen.h"
#include "VulkanRendererContext.h"
#include <cassert>
#include <iostream>

int main() {
    auto renderer = ludashi::x11::CreateNativeRenderer(1280, 720);
    renderer->Surface(new ANativeWindow);
    auto& vk = *VulkanRendererContext::instance;
    ludashi::x11::NativeFrame frame;
    int latches = 0;
    auto draw = [&] { return renderer->Draw(frame, [&](auto&) { ++latches; }); };

    // No producer update after Surface. The first wake must draw immediately.
    assert(vk.fbResized && draw());
    assert(vk.rebuilds == 1 && !vk.fbResized && latches == 1);
    assert(vk.slotSerial[0] == 1 && vk.currentFrame == 1);
    // A completed but unretired first slot must survive a second rebuild.
    vk.fences[0].Signal();
    vk.fbResized = true;
    assert(draw() && vk.rebuilds == 2 && latches == 2);
    assert(vk.slotSerial[0] == 1 && vk.slotSerial[1] == 2 && vk.currentFrame == 0);
    assert(!renderer->ReadyToDraw() && !draw());
    assert(renderer->PollCompleted(2) == 1 && renderer->ReadyToDraw());
    vk.fences[1].Signal();
    assert(renderer->Drain() == 1);
    // A failed rebuild must not latch, submit, register or rotate.
    vk.fbResized = vk.failRebuild = true;
    assert(!draw() && vk.fbResized && vk.swapchainRetryPending);
    assert(vk.rebuilds == 3 && vk.currentFrame == 0 && latches == 2);
    assert(renderer->Drain() == 0 && vk.slotSerial[0] == 1);
    vk.failRebuild = false;
    assert(draw() && !vk.swapchainRetryPending && vk.slotSerial[0] == 3);
    vk.fences[0].Signal();
    assert(renderer->Drain() == 1);
    // Simulate SUBOPTIMAL on every previous present, then a normal frame.
    for (int i = 0; i < 61; ++i) {
        vk.fbResized = i < 60;
        auto slot = vk.currentFrame;
        assert(draw() && vk.slotSerial[slot] == uint64_t(i + 4));
        vk.fences[slot].Signal();
        assert(renderer->Drain() == 1);
    }
    assert(vk.rebuilds == 64 && latches == 64);
    std::cout << "PASS: rebuild consumes no extra scene wake, failed rebuild retires no slot\n";
}
"""
with tempfile.TemporaryDirectory(prefix="xpp-redraw-") as directory:
    folder = Path(directory)
    (folder / "VulkanRendererContext.h").write_text(stub)
    (folder / "test.cpp").write_text(harness)
    binary = folder / "test"
    subprocess.run([os.environ.get("CXX", "g++"), "-std=c++20", "-pthread",
                    "-include", "include/common.h", "-I", str(folder), "-Itests/stubs",
                    "-I../vulkan_pacer", "-I.", "-Iinclude", "-Ithird_party",
                    "src/native_renderer.cpp", "src/native_drawable.cpp",
                    str(folder / "test.cpp"), "-o", str(binary)], cwd=root, check=True)
    subprocess.run([str(binary)], check=True, timeout=10)
