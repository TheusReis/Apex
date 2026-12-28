// A separate paused mpv instance supplies small frames without seeking the playing video.
// Uses the bridge's dynamically loaded libmpv. All decoder calls run on one worker.
namespace seek_preview {
struct Bytes { void *data; size_t length; };
struct Node;
struct List { int count; Node *values; char **keys; };
struct Node {
    union { int64_t integer; char *text; Bytes *bytes; List *list; } value;
    int format;
};

struct Frame {
    int width = 0;
    int height = 0;
    std::string pixels;
};

inline std::string encode(const unsigned char *data, size_t length) {
    constexpr char alphabet[] = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    std::string result;
    result.reserve((length + 2) / 3 * 4);
    for (size_t i = 0; i < length; i += 3) {
        unsigned n = unsigned(data[i]) << 16;
        if (i + 1 < length) n |= unsigned(data[i + 1]) << 8;
        if (i + 2 < length) n |= data[i + 2];
        result += alphabet[n >> 18];
        result += alphabet[(n >> 12) & 63];
        result += i + 1 < length ? alphabet[(n >> 6) & 63] : '=';
        result += i + 2 < length ? alphabet[n & 63] : '=';
    }
    return result;
}

class Decoder {
    MpvApi &api = mpvApi();
    mpv_handle *ctx = nullptr;
    using Command = int (*)(mpv_handle *, const char **, Node *);
    using FreeNode = void (*)(Node *);
    Command command = reinterpret_cast<Command>(GetProcAddress(api.library, "mpv_command_ret"));
    FreeNode freeNode = reinterpret_cast<FreeNode>(GetProcAddress(api.library, "mpv_free_node_contents"));

    Frame capture() {
        Node result{};
        const char *args[] = {"screenshot-raw", "video", nullptr};
        if (command(ctx, args, &result) < 0) return {};
        std::unique_ptr<Node, FreeNode> cleanup(&result, freeNode);
        if (result.format != 8 || !result.value.list) return {}; // MPV_FORMAT_NODE_MAP
        const auto &map = *result.value.list;
        int64_t w = 0, h = 0, stride = 0;
        const Bytes *bytes = nullptr;
        std::string format;
        for (int i = 0; i < map.count; ++i) {
            const auto &item = map.values[i];
            const std::string key(map.keys[i]);
            if (item.format == MPV_FORMAT_INT64) {
                if (key == "w") w = item.value.integer;
                if (key == "h") h = item.value.integer;
                if (key == "stride") stride = item.value.integer;
            } else if (key == "format" && item.format == MPV_FORMAT_STRING) format = item.value.text;
            else if (key == "data" && item.format == 9) bytes = item.value.bytes;
        }
        if (!bytes || !bytes->data || w <= 0 || w > 640 || h <= 0 || h > 640 ||
            stride < w * 4 || stride > 8192 || bytes->length < size_t(h * stride) ||
            (format != "bgr0" && format != "bgra" && format != "rgba" && format != "rgb0")) return {};
        std::vector<unsigned char> rgb(size_t(w * h * 3));
        const bool bgr = format.front() == 'b';
        for (int y = 0; y < h; ++y) {
            auto src = static_cast<const unsigned char *>(bytes->data) + y * stride;
            auto dst = rgb.data() + y * w * 3;
            for (int x = 0; x < w; ++x, src += 4, dst += 3) {
                dst[0] = src[bgr ? 2 : 0];
                dst[1] = src[1];
                dst[2] = src[bgr ? 0 : 2];
            }
        }
        return {int(w), int(h), encode(rgb.data(), rgb.size())};
    }

public:
    Decoder() = default;
    Decoder(const Decoder &) = delete;
    ~Decoder() { if (ctx) api.terminateDestroy(ctx); }

    Frame read(const std::string &url, const std::string &headers, int64_t ms, const std::atomic_bool &stop, bool quick = false) {
        using namespace std::chrono;
        if (!command || !freeNode) return {};
        const auto seconds = std::to_string(ms / 1000.0);
        if (!ctx) {
            ctx = api.create();
            if (!ctx) return {};
            auto option = [&](const char *name, const char *value) { return api.setOptionString(ctx, name, value); };
            option("config", "no");
            option("load-scripts", "no");
            option("ytdl", "no");
            option("terminal", "no");
            option("audio", "no");
            option("sub", "no");
            option("sub-auto", "no");
            option("audio-file-auto", "no");
            option("pause", "yes");
            option("keep-open", "yes");
            option("hwdec", "no");
            option("vd-lavc-threads", "2");
            option("cache", "no");
            option("demuxer-readahead-secs", "0");
            option("demuxer-max-bytes", "2MiB");
            option("network-timeout", "4");
            option("hr-seek", quick ? "no" : "yes");
            option("vd-lavc-skiploopfilter", "all");
            if (!headers.empty()) option("http-header-fields", headers.c_str());
            if (option("vo", "null") < 0 || option("vf", "scale=256:-2:flags=fast_bilinear") < 0 ||
                option("start", seconds.c_str()) < 0 || api.initialize(ctx) < 0) return {};
            const char *load[] = {"loadfile", url.c_str(), nullptr};
            if (api.command(ctx, load) < 0) return {};
        } else {
            const char *seek[] = {"seek", seconds.c_str(), quick ? "absolute+keyframes" : "absolute+exact", nullptr};
            if (api.command(ctx, seek) < 0) return {};
        }
        const auto deadline = steady_clock::now() + secondsTimeout;
        while (!stop.load() && steady_clock::now() < deadline) {
            auto *event = api.waitEvent(ctx, 0.05);
            if (!event) continue;
            if (event->event_id == MPV_EVENT_SHUTDOWN || event->event_id == MPV_EVENT_END_FILE) return {};
            if (int(event->event_id) == 21) {
                double position = 0;
                if (api.getProperty(ctx, "time-pos", MPV_FORMAT_DOUBLE, &position) < 0 ||
                    (!quick && std::abs(position * 1000 - ms) > 1500)) continue;
                return capture();
            }
        }
        return {};
    }
private:
    static constexpr std::chrono::seconds secondsTimeout{5};
};
} // namespace seek_preview
