#pragma once

#include <string_view>

namespace apex {
struct VideoFilters {
    bool upscale;
    bool hdr;
};

// Never tag ambiguous or already HDR frames as converted SDR.
inline VideoFilters videoFilters(bool vsr, bool hdr, bool hdrDisplay, bool nvidia,
                                 std::string_view decoder, std::string_view gamma,
                                 bool dolbyVision, int width, int height, int viewWidth, int viewHeight) {
    const bool sdr = gamma == "bt.1886" || gamma == "bt.709" || gamma == "srgb" ||
        gamma == "gamma2.2" || gamma == "gamma2.4";
    if (!nvidia || decoder != "d3d11va" || !sdr || dolbyVision) return {};
    const bool larger = width > 0 && height > 0 && viewWidth > width && viewHeight > height;
    return {vsr && larger, hdr && hdrDisplay};
}
}
