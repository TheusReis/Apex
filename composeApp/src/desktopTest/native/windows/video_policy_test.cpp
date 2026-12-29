// Compile with C++17. No GPU, player or monitor is required.
#include "../../../desktopMain/native/windows/video_policy.h"
#include <cassert>
#include <cstdio>

int main() {
    int cases = 0;
    for (int mask = 0; mask < 128; ++mask) {
        const bool vsr = mask & 1, hdr = mask & 2, display = mask & 4, gpu = mask & 8;
        const bool hardware = mask & 16, dv = mask & 32, upscale = mask & 64;
        for (const char *gamma : {"bt.1886", "srgb", "pq", "hlg", "unknown", "", "linear"}) {
            const auto result = apex::videoFilters(vsr, hdr, display, gpu, hardware ? "d3d11va" : "no",
                gamma, dv, 1920, 1080, upscale ? 3840 : 1920, upscale ? 2160 : 1080);
            const bool eligible = hardware && gpu && !dv &&
                (std::string_view(gamma) == "bt.1886" || std::string_view(gamma) == "srgb");
            assert(result.hdr == (eligible && hdr && display));
            assert(result.upscale == (eligible && vsr && upscale));
            ++cases;
        }
    }
    assert(!apex::videoFilters(true, true, true, true, "d3d11va", "srgb", false, 0, 0, 1920, 1080).upscale);
    assert(!apex::videoFilters(true, true, true, true, "d3d11va-copy", "srgb", false, 640, 360, 1920, 1080).hdr);
    std::printf("%d simulated cases passed\n", cases + 2);
}
