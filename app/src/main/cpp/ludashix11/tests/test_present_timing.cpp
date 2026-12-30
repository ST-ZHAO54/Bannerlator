// Host test. Requires Vulkan headers only, no loader or physical device.
#include "../../ludashi_renderer/vulkan/native_present_timing.h"
#include <cassert>
#include <cmath>
#include <iostream>

static unsigned queries;
static VKAPI_ATTR VkResult VKAPI_CALL feedback(VkDevice, VkSwapchainKHR, uint32_t* n,
                                               VkPastPresentationTimingGOOGLE* history) {
    assert(*n >= 4);
    ++queries;
    *n = 4;
    history[0] = {1, 0, 10000000, 0, 0};
    history[1] = {2, 0, 26666667, 0, 0};
    history[2] = {3, 0, 0, 0, 0}; // No scanout reported.
    history[3] = {4, 0, 60000000, 0, 0};
    return VK_SUCCESS;
}

int main() {
    NativePresentTiming trace;
    uint64_t ns = 100;
    trace.queue.record(ns);
    for (unsigned i = 0; i < 100; ++i) {
        ns += i < 95 ? 16666667 : i < 99 ? 25000000 : 33333333;
        trace.queue.record(ns);
    }
    const auto stats = trace.queue.take();
    assert(stats.count == 100 && stats.over20ms == 5);
    assert(std::abs(stats.p95 - 16.666667) < 1.e-6 && stats.p99 == 25.);
    assert(std::abs(stats.max - 33.333333) < 1.e-6);
    trace.queue.record(ns + 20000000);
    const auto next = trace.queue.take();
    assert(next.count == 1 && next.p95 == 20. && next.over20ms == 0);
    assert(trace.queue.take().count == 0);

    for (uint32_t id = 1; id <= 4; ++id) {
        trace.presentID = id;
        trace.collect(feedback, VK_NULL_HANDLE, VK_NULL_HANDLE);
    }
    assert(queries == 1 && trace.missing == 1);
    const auto display = trace.display.take();
    assert(display.count == 1 && display.over20ms == 0);
    assert(std::abs(display.p99 - 16.666667) < 1.e-6);
    std::cout << "PASS: queue percentiles, window boundaries and sparse display feedback\n";
}
