#pragma once
#include <algorithm>
#include <array>
#include <cstdint>
#include <vulkan/vulkan.h>

// X++ render worker only. Keep exact intervals for the reporting window.
// A normal 16.67 ms interval would land in FrameGapTracker's 20 ms bucket.
struct NativeFrameIntervals {
    uint64_t previous{};
    std::array<uint64_t, 512> gaps{};
    uint32_t count{}, over20ms{};

    void record(uint64_t ns) {
        if (!ns || ns <= previous || ns >= INT64_MAX) return;
        if (previous && count < gaps.size()) {
            const auto gap = ns - previous;
            gaps[count++] = gap;
            if (gap > 20000000) ++over20ms;
        }
        previous = ns;
    }

    struct Stats {
        uint32_t count, over20ms;
        double p95, p99, max;
    };
    Stats take() {
        if (!count) return {};
        std::sort(gaps.begin(), gaps.begin() + count);
        auto ms = [&](uint32_t percentile) {
            return gaps[(percentile * count + 99) / 100 - 1] / 1.e6;
        };
        Stats stats{count, over20ms, ms(95), ms(99), ms(100)};
        count = over20ms = 0; // Preserve the interval across two reports.
        return stats;
    }
};

struct NativePresentTiming {
    NativeFrameIntervals queue, display;
    uint32_t presentID{}, lastFeedback{}, missing{};

    // Poll asynchronously in small batches. Android may retain very little
    // history. Never bridge a hole in driver feedback with a fake long frame.
    void collect(PFN_vkGetPastPresentationTimingGOOGLE query, VkDevice device, VkSwapchainKHR chain) {
        if ((presentID % 4) != 0) return;
        VkPastPresentationTimingGOOGLE history[16];
        uint32_t n = 16;
        const auto result = query(device, chain, &n, history);
        if (result != VK_SUCCESS && result != VK_INCOMPLETE) return;
        for (uint32_t i = 0; i < n; ++i) {
            const auto& item = history[i];
            if (!item.actualPresentTime || item.actualPresentTime >= INT64_MAX ||
                item.actualPresentTime <= display.previous) continue;
            if (lastFeedback && lastFeedback + 1 != item.presentID) {
                ++missing;
                display.previous = 0;
            }
            lastFeedback = item.presentID;
            display.record(item.actualPresentTime);
        }
    }
};
