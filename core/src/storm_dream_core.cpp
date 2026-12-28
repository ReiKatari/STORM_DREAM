#include "storm_dream_core.h"
#include "storm_internal.hpp"
#include "storm_dynlib.hpp"
#include "storm_hw_gl.hpp"
#include "storm_vmu_core.hpp"
#include "storm_hikaru_bridge.hpp"

extern "C" {
#include "libretro.h"
#include "rc_hash.h"
#include "rc_consoles.h"
}

#include <algorithm>
#include <array>
#include <atomic>
#include <cctype>
#include <chrono>
#include <cmath>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <filesystem>
#include <mutex>
#include <string>
#include <vector>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#elif defined(__ANDROID__)
#include <android/log.h>
#endif

namespace {

struct LibretroApi {
    storm::StormDynLib lib;
    void (*init)(void) = nullptr;
    void (*deinit)(void) = nullptr;
    unsigned (*api_version)(void) = nullptr;
    void (*get_system_info)(struct retro_system_info*) = nullptr;
    void (*get_system_av_info)(struct retro_system_av_info*) = nullptr;
    void (*set_environment)(retro_environment_t) = nullptr;
    void (*set_video_refresh)(retro_video_refresh_t) = nullptr;
    void (*set_audio_sample)(retro_audio_sample_t) = nullptr;
    void (*set_audio_sample_batch)(retro_audio_sample_batch_t) = nullptr;
    void (*set_input_poll)(retro_input_poll_t) = nullptr;
    void (*set_input_state)(retro_input_state_t) = nullptr;
    void (*set_controller_port_device)(unsigned, unsigned) = nullptr;
    void (*reset)(void) = nullptr;
    void (*run)(void) = nullptr;
    size_t (*serialize_size)(void) = nullptr;
    bool (*serialize)(void*, size_t) = nullptr;
    bool (*unserialize)(const void*, size_t) = nullptr;
    void (*cheat_reset)(void) = nullptr;
    void (*cheat_set)(unsigned, bool, const char*) = nullptr;
    bool (*load_game)(const struct retro_game_info*) = nullptr;
    bool (*load_game_special)(unsigned, const struct retro_game_info*, size_t) = nullptr;
    void (*unload_game)(void) = nullptr;
    unsigned (*get_region)(void) = nullptr;
    void* (*get_memory_data)(unsigned) = nullptr;
    size_t (*get_memory_size)(unsigned) = nullptr;

    std::string loaded_dll_name;

    bool load(bool use_odin = false) {
#ifdef _WIN32
        const char* dll_name = use_odin ? "odin_libretro.dll" : "flycast_libretro.dll";
#else
        const char* dll_name = use_odin ? "libodin_libretro.so" : "libflycast_libretro.so";
#endif
        if (lib.is_loaded() && init && run && loaded_dll_name == dll_name) return true;
        if (lib.is_loaded()) unload();
        if (!lib.load_near_self(dll_name)) return false;
        loaded_dll_name = dll_name;
        bool ok = true;
        ok &= lib.symbol("retro_init", init);
        ok &= lib.symbol("retro_deinit", deinit);
        ok &= lib.symbol("retro_api_version", api_version);
        ok &= lib.symbol("retro_get_system_info", get_system_info);
        ok &= lib.symbol("retro_get_system_av_info", get_system_av_info);
        ok &= lib.symbol("retro_set_environment", set_environment);
        ok &= lib.symbol("retro_set_video_refresh", set_video_refresh);
        ok &= lib.symbol("retro_set_audio_sample", set_audio_sample);
        ok &= lib.symbol("retro_set_audio_sample_batch", set_audio_sample_batch);
        ok &= lib.symbol("retro_set_input_poll", set_input_poll);
        ok &= lib.symbol("retro_set_input_state", set_input_state);
        ok &= lib.symbol("retro_set_controller_port_device", set_controller_port_device);
        ok &= lib.symbol("retro_reset", reset);
        ok &= lib.symbol("retro_run", run);
        ok &= lib.symbol("retro_serialize_size", serialize_size);
        ok &= lib.symbol("retro_serialize", serialize);
        ok &= lib.symbol("retro_unserialize", unserialize);
        ok &= lib.symbol("retro_cheat_reset", cheat_reset);
        ok &= lib.symbol("retro_cheat_set", cheat_set);
        ok &= lib.symbol("retro_load_game", load_game);
        lib.symbol("retro_load_game_special", load_game_special);
        ok &= lib.symbol("retro_unload_game", unload_game);
        ok &= lib.symbol("retro_get_region", get_region);
        ok &= lib.symbol("retro_get_memory_data", get_memory_data);
        ok &= lib.symbol("retro_get_memory_size", get_memory_size);
        if (!ok) {
            lib.unload();
            return false;
        }
        return true;
    }

    void unload() {
        init = nullptr;
        deinit = nullptr;
        api_version = nullptr;
        get_system_info = nullptr;
        get_system_av_info = nullptr;
        set_environment = nullptr;
        set_video_refresh = nullptr;
        set_audio_sample = nullptr;
        set_audio_sample_batch = nullptr;
        set_input_poll = nullptr;
        set_input_state = nullptr;
        set_controller_port_device = nullptr;
        reset = nullptr;
        run = nullptr;
        serialize_size = nullptr;
        serialize = nullptr;
        unserialize = nullptr;
        cheat_reset = nullptr;
        cheat_set = nullptr;
        load_game = nullptr;
        load_game_special = nullptr;
        unload_game = nullptr;
        get_region = nullptr;
        get_memory_data = nullptr;
        get_memory_size = nullptr;
        loaded_dll_name.clear();
        lib.unload();
    }
};

static FILE* storm_fopen_utf8(const char* path, const char* mode) {
    if (!path || !path[0] || !mode) return nullptr;
#ifdef _WIN32
    int wlen = MultiByteToWideChar(CP_UTF8, 0, path, -1, nullptr, 0);
    int mlen = MultiByteToWideChar(CP_UTF8, 0, mode, -1, nullptr, 0);
    if (wlen > 0 && mlen > 0) {
        std::wstring wpath(static_cast<size_t>(wlen), L'\0');
        std::wstring wmode(static_cast<size_t>(mlen), L'\0');
        MultiByteToWideChar(CP_UTF8, 0, path, -1, &wpath[0], wlen);
        MultiByteToWideChar(CP_UTF8, 0, mode, -1, &wmode[0], mlen);
        FILE* f = _wfopen(wpath.c_str(), wmode.c_str());
        if (f) return f;
    }
#endif
    return std::fopen(path, mode);
}

static uint64_t get_file_size_64(const char* path) {
    if (!path || !path[0]) return 0;
    std::error_code ec;
#ifdef _WIN32
    int wlen = MultiByteToWideChar(CP_UTF8, 0, path, -1, nullptr, 0);
    if (wlen > 0) {
        std::wstring wpath(static_cast<size_t>(wlen), L'\0');
        MultiByteToWideChar(CP_UTF8, 0, path, -1, &wpath[0], wlen);
        if (!wpath.empty() && wpath.back() == L'\0') wpath.pop_back();
        uint64_t sz = std::filesystem::file_size(std::filesystem::path(wpath), ec);
        if (!ec) return sz;
    }
#endif
    uint64_t sz = std::filesystem::file_size(std::filesystem::path(path), ec);
    return ec ? 0 : sz;
}

static bool read_file_bytes(const char* path, std::vector<uint8_t>& out, size_t max_bytes = 64u * 1024u * 1024u) {
    if (!path || !path[0]) return false;
    uint64_t sz = get_file_size_64(path);
    FILE* f = storm_fopen_utf8(path, "rb");
    if (!f) return false;
    if (sz == 0) {
        out.resize(std::min<size_t>(max_bytes, 65536u));
        size_t got = std::fread(out.data(), 1, out.size(), f);
        std::fclose(f);
        out.resize(got);
        return got > 0;
    }
    size_t to_read = static_cast<size_t>(std::min<uint64_t>(sz, static_cast<uint64_t>(max_bytes)));
    out.resize(to_read);
    size_t got = std::fread(out.data(), 1, to_read, f);
    std::fclose(f);
    out.resize(got);
    return got > 0;
}

static bool write_file_bytes(const char* path, const void* data, size_t size) {
    if (!path || !path[0] || !data) return false;
    FILE* f = storm_fopen_utf8(path, "wb");
    if (!f) return false;
    size_t wrote = std::fwrite(data, 1, size, f);
    std::fclose(f);
    return wrote == size;
}

static std::string to_lower_str(const char* s) {
    if (!s) return {};
    std::string out(s);
    for (char& c : out) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return out;
}

static std::string to_lower_ext(const char* path) {
    if (!path) return {};
    std::string s(path);
    auto dot = s.rfind('.');
    if (dot == std::string::npos) return {};
    return to_lower_str(s.substr(dot).c_str());
}

static std::string dirname_of(const char* path) {
    if (!path || !path[0]) return ".";
    std::string s(path);
    auto pos = s.find_last_of("/\\");
    if (pos == std::string::npos) return ".";
    if (pos == 0) return s.substr(0, 1);
    return s.substr(0, pos);
}

static std::string basename_no_ext(const char* path) {
    if (!path || !path[0]) return "Dreamcast";
    std::string s(path);
    auto slash = s.find_last_of("/\\");
    if (slash != std::string::npos) s = s.substr(slash + 1);
    auto dot = s.rfind('.');
    if (dot != std::string::npos) s = s.substr(0, dot);
    return s.empty() ? std::string("Dreamcast") : s;
}

static std::string normalize_bios_root_dir(const char* raw_dir) {
    if (!raw_dir || !raw_dir[0]) return ".";
    std::string s(raw_dir);
    while (s.size() > 1 && (s.back() == '/' || s.back() == '\\')) {
        s.pop_back();
    }
    if (s.size() >= 3) {
        std::string tail = to_lower_str(s.substr(s.size() - 3).c_str());
        if (tail == "/dc" || tail == "\\dc") {
            s.resize(s.size() - 3);
            if (s.empty()) s = ".";
        }
    }
    return s;
}

static bool try_extract_vmu_from_zip(const uint8_t* zip_data, size_t zip_size,
                                     std::vector<uint8_t>& out_vmu, std::string& out_name) {
    if (!zip_data || zip_size < 22 || zip_data[0] != 'P' || zip_data[1] != 'K') return false;
    std::vector<storm::hikaru::ZipEntryData> entries;
    if (!storm::hikaru::readZipFromMemory(zip_data, zip_size, entries)) return false;
    for (const auto& e : entries) {
        std::string ext = to_lower_ext(e.filename.c_str());
        std::string low = to_lower_str(e.filename.c_str());
        if (ext == ".vms" || ext == ".vmu" || ext == ".dci" ||
            (ext == ".bin" && !e.data.empty() && e.data.size() <= 256u * 1024u &&
             entries.size() == 1 && low.find("dc_") == std::string::npos)) {
            out_vmu = e.data;
            out_name = e.filename;
            return !out_vmu.empty();
        }
    }
    return false;
}

static int detect_dream_platform(const uint8_t* data, size_t size, const char* name_hint) {
    std::string lower = to_lower_str(name_hint);
    std::string ext = to_lower_ext(name_hint);

    if (ext == ".vms" || ext == ".vmu" || ext == ".dci" ||
        (ext == ".bin" && size > 0 && size <= 256u * 1024u && lower.find("dc_") == std::string::npos)) {
        return STORM_PLATFORM_VMU;
    }
    if (ext == ".zip" && data && size >= 22 && data[0] == 'P' && data[1] == 'K') {
        std::vector<uint8_t> vmu_bytes;
        std::string vmu_name;
        if (try_extract_vmu_from_zip(data, size, vmu_bytes, vmu_name)) {
            return STORM_PLATFORM_VMU;
        }
    }
    if (lower.find("hikaru") != std::string::npos || lower.find("airtrix") != std::string::npos ||
        lower.find("braveff") != std::string::npos || lower.find("pharrier") != std::string::npos ||
        lower.find("sgnascar") != std::string::npos || lower.find("starwars") != std::string::npos ||
        lower.find("podrace") != std::string::npos || lower.find("nascar") != std::string::npos) {
        return STORM_PLATFORM_HIKARU;
    }
    if (lower.find("system sp") != std::string::npos || lower.find("systemsp") != std::string::npos ||
        lower.find("segasp") != std::string::npos || lower.find("dinoking") != std::string::npos ||
        lower.find("dino4") != std::string::npos || lower.find("lovebery") != std::string::npos ||
        lower.find("lovebero") != std::string::npos || lower.find("mushik") != std::string::npos ||
        lower.find("mushi2k4") != std::string::npos || lower.find("mushi2k5") != std::string::npos ||
        lower.find("tetrist") != std::string::npos || lower.find("tetgiant") != std::string::npos ||
        lower.find("brickppl") != std::string::npos || lower.find("aminosan") != std::string::npos ||
        lower.find("btlracer") != std::string::npos || lower.find("bingogal") != std::string::npos ||
        lower.find("puyofev") != std::string::npos || lower.find("issun") != std::string::npos ||
        lower.find("manpuku") != std::string::npos || lower.find("oekaki") != std::string::npos ||
        lower.find("sankokushi") != std::string::npos || lower.find("zoids") != std::string::npos) {
        return STORM_PLATFORM_SYSTEM_SP;
    }
    if (lower.find("atomiswave") != std::string::npos || lower.find("awbios") != std::string::npos ||
        lower.find("mslug6") != std::string::npos || lower.find("kofxi") != std::string::npos ||
        lower.find("kofnw") != std::string::npos || lower.find("ngbc") != std::string::npos ||
        lower.find("fotns") != std::string::npos || lower.find("hokuto") != std::string::npos ||
        lower.find("ggisuka") != std::string::npos || lower.find("dolphin") != std::string::npos ||
        lower.find("rumblef") != std::string::npos || lower.find("samsptk") != std::string::npos ||
        lower.find("demofist") != std::string::npos || lower.find("kov7sprt") != std::string::npos ||
        lower.find("ggx15") != std::string::npos || lower.find("xtrmhunt") != std::string::npos ||
        lower.find("claychal") != std::string::npos || lower.find("ftspeed") != std::string::npos ||
        lower.find("basschal") != std::string::npos || lower.find("dirtypig") != std::string::npos ||
        lower.find("rangrmsn") != std::string::npos || lower.find("salmankt") != std::string::npos ||
        lower.find("anmlbskt") != std::string::npos || lower.find("blokpong") != std::string::npos ||
        lower.find("sprtshot") != std::string::npos || lower.find("maxspeed") != std::string::npos ||
        lower.find("knightsv") != std::string::npos || lower.find("waidrive") != std::string::npos ||
        lower.find("fstsocc") != std::string::npos) {
        return STORM_PLATFORM_ATOMISWAVE;
    }
    if (lower.find("naomi 2") != std::string::npos || lower.find("naomi2") != std::string::npos ||
        lower.find("vf4") != std::string::npos || lower.find("initd") != std::string::npos ||
        lower.find("inidv3") != std::string::npos || lower.find("clubk") != std::string::npos ||
        lower.find("vstrik3") != std::string::npos || lower.find("kingrt66") != std::string::npos ||
        lower.find("soulsurf") != std::string::npos || lower.find("beachspi") != std::string::npos ||
        lower.find("wccf") != std::string::npos || lower.find("wildrid") != std::string::npos ||
        lower.find("wldrid") != std::string::npos) {
        return STORM_PLATFORM_NAOMI2;
    }
    if (ext == ".cdi" || ext == ".chd" || ext == ".gdi" || ext == ".cue" || ext == ".m3u" ||
        ext == ".elf" || ext == ".iso" || ext == ".mds" || ext == ".mdf" || ext == ".cso" ||
        ext == ".ccd" || ext == ".nrg" || ext == ".img") {
        if (lower.find("naomi") != std::string::npos && lower.find("dreamcast") == std::string::npos) {
            return STORM_PLATFORM_NAOMI;
        }
        return STORM_PLATFORM_DREAMCAST;
    }
    if (lower.find("naomi") != std::string::npos || ext == ".lst") {
        return STORM_PLATFORM_NAOMI;
    }
    if (lower.find("dreamcast") != std::string::npos) {
        return STORM_PLATFORM_DREAMCAST;
    }
    if (ext == ".dat") {
        return STORM_PLATFORM_NAOMI;
    }
    if (ext == ".zip" || ext == ".7z") {
        if (data && size >= 64 && std::memcmp(data, "NAOMI", 5) == 0) return STORM_PLATFORM_NAOMI;
        return STORM_PLATFORM_NAOMI;
    }
    return STORM_PLATFORM_DREAMCAST;
}

static void compute_md5_hex(const uint8_t* data, size_t size, char out_hex[33]) {
    static const uint32_t kS[64] = {
        7,12,17,22,7,12,17,22,7,12,17,22,7,12,17,22,
        5,9,14,20,5,9,14,20,5,9,14,20,5,9,14,20,
        4,11,16,23,4,11,16,23,4,11,16,23,4,11,16,23,
        6,10,15,21,6,10,15,21,6,10,15,21,6,10,15,21
    };
    static const uint32_t kK[64] = {
        0xd76aa478u,0xe8c7b756u,0x242070dbu,0xc1bdceeeu,0xf57c0fafu,0x4787c62au,0xa8304613u,0xfd469501u,
        0x698098d8u,0x8b44f7afu,0xffff5bb1u,0x895cd7beu,0x6b901122u,0xfd987193u,0xa679438eu,0x49b40821u,
        0xf61e2562u,0xc040b340u,0x265e5a51u,0xe9b6c7aau,0xd62f105du,0x02441453u,0xd8a1e681u,0xe7d3fbc8u,
        0x21e1cde6u,0xc33707d6u,0xf4d50d87u,0x455a14edu,0xa9e3e905u,0xfcefa3f8u,0x676f02d9u,0x8d2a4c8au,
        0xfffa3942u,0x8771f681u,0x6d9d6122u,0xfde5380cu,0xa4beea44u,0x4bdecfa9u,0xf6bb4b60u,0xbebfbc70u,
        0x289b7ec6u,0xeaa127fau,0xd4ef3085u,0x04881d05u,0xd9d4d039u,0xe6db99e5u,0x1fa27cf8u,0xc4ac5665u,
        0xf4292244u,0x432aff97u,0xab9423a7u,0xfc93a039u,0x655b59c3u,0x8f0ccc92u,0xffeff47du,0x85845dd1u,
        0x6fa87e4fu,0xfe2ce6e0u,0xa3014314u,0x4e0811a1u,0xf7537e82u,0xbd3af235u,0x2ad7d2bbu,0xeb86d391u
    };
    uint32_t a0 = 0x67452301u, b0 = 0xefcdab89u, c0 = 0x98badcfeu, d0 = 0x10325476u;
    uint64_t bit_len = static_cast<uint64_t>(size) * 8ULL;
    size_t padded = ((size + 8) / 64 + 1) * 64;
    std::vector<uint8_t> msg(padded, 0);
    if (size > 0) std::memcpy(msg.data(), data, size);
    msg[size] = 0x80;
    for (int i = 0; i < 8; ++i) {
        msg[padded - 8 + i] = static_cast<uint8_t>((bit_len >> (i * 8)) & 0xFFu);
    }
    for (size_t off = 0; off < padded; off += 64) {
        uint32_t M[16];
        for (int i = 0; i < 16; ++i) {
            const uint8_t* q = msg.data() + off + i * 4;
            M[i] = static_cast<uint32_t>(q[0]) | (static_cast<uint32_t>(q[1]) << 8) |
                   (static_cast<uint32_t>(q[2]) << 16) | (static_cast<uint32_t>(q[3]) << 24);
        }
        uint32_t A = a0, B = b0, C = c0, D = d0;
        for (uint32_t i = 0; i < 64; ++i) {
            uint32_t F = 0, g = 0;
            if (i < 16) { F = (B & C) | ((~B) & D); g = i; }
            else if (i < 32) { F = (D & B) | ((~D) & C); g = (5 * i + 1) % 16; }
            else if (i < 48) { F = B ^ C ^ D; g = (3 * i + 5) % 16; }
            else { F = C ^ (B | (~D)); g = (7 * i) % 16; }
            F = F + A + kK[i] + M[g];
            A = D; D = C; C = B;
            B = B + ((F << kS[i]) | (F >> (32 - kS[i])));
        }
        a0 += A; b0 += B; c0 += C; d0 += D;
    }
    uint32_t digest[4] = {a0, b0, c0, d0};
    for (int i = 0; i < 16; ++i) {
        uint8_t b = static_cast<uint8_t>((digest[i / 4] >> ((i % 4) * 8)) & 0xFFu);
        std::snprintf(out_hex + i * 2, 3, "%02x", b);
    }
    out_hex[32] = '\0';
}

static void fill_rom_info(const uint8_t* data, size_t size, const char* name_hint, StormDreamRomInfo* out) {
    std::memset(out, 0, sizeof(*out));
    int plat = detect_dream_platform(data, size, name_hint);
    out->platform = plat;
    out->rom_size = static_cast<uint32_t>(size);
    if (data && size > 0) {
        out->crc32 = storm::calc_crc32(data, size);
        compute_md5_hex(data, size, out->md5);
    } else {
        std::snprintf(out->md5, sizeof(out->md5), "00000000000000000000000000000000");
    }
    std::snprintf(out->active_core, sizeof(out->active_core), "%s", STORM_CORE_BRAND_NAME);

    std::string title = basename_no_ext(name_hint);
    std::snprintf(out->title, sizeof(out->title), "%s", title.c_str());

    std::string lower = to_lower_str(name_hint);
    if (lower.find("(japan)") != std::string::npos || lower.find("(j)") != std::string::npos) {
        std::snprintf(out->region, sizeof(out->region), "JPN");
    } else if (lower.find("(europe)") != std::string::npos || lower.find("(pal)") != std::string::npos ||
               lower.find("(e)") != std::string::npos) {
        std::snprintf(out->region, sizeof(out->region), "EUR");
        out->hw_flags |= STORM_HW_PAL_TIMING;
    } else {
        std::snprintf(out->region, sizeof(out->region), "USA");
    }

    out->disc_index = 0;
    out->disc_count = 1;
    out->vmu_attached = (plat == STORM_PLATFORM_DREAMCAST || plat == STORM_PLATFORM_VMU) ? 1 : 0;

    switch (plat) {
        case STORM_PLATFORM_VMU:
            std::snprintf(out->game_code, sizeof(out->game_code), "VMU");
            out->hw_flags |= STORM_HW_VMU | STORM_HW_BATTERY;
            break;
        case STORM_PLATFORM_NAOMI:
            std::snprintf(out->game_code, sizeof(out->game_code), "NAOMI");
            out->hw_flags |= STORM_HW_ARCADE_JVS;
            break;
        case STORM_PLATFORM_NAOMI2:
            std::snprintf(out->game_code, sizeof(out->game_code), "NAOMI2");
            out->hw_flags |= STORM_HW_ARCADE_JVS;
            break;
        case STORM_PLATFORM_ATOMISWAVE:
            std::snprintf(out->game_code, sizeof(out->game_code), "AWAVE");
            out->hw_flags |= STORM_HW_ARCADE_JVS;
            break;
        case STORM_PLATFORM_HIKARU:
            std::snprintf(out->game_code, sizeof(out->game_code), "HIKARU");
            out->hw_flags |= STORM_HW_ARCADE_JVS | STORM_HW_HIKARU;
            break;
        case STORM_PLATFORM_SYSTEM_SP:
            std::snprintf(out->game_code, sizeof(out->game_code), "SYSSP");
            out->hw_flags |= STORM_HW_ARCADE_JVS;
            break;
        default:
            std::snprintf(out->game_code, sizeof(out->game_code), "DC");
            out->hw_flags |= STORM_HW_VMU | STORM_HW_VGA_BOX | STORM_HW_RUMBLE_PACK;
            if (to_lower_ext(name_hint) == ".m3u") out->hw_flags |= STORM_HW_MULTI_DISC;
            break;
    }
}

struct ActiveCheat {
    std::string name;
    std::string code;
    bool enabled = true;
};

} // namespace

struct StormDreamContext {
    std::recursive_mutex core_mu;
    StormDreamConfig cfg{};
    StormDreamAudioConfig audio_cfg{};
    StormDreamRomInfo rom_info{};

    bool rom_loaded = false;
    bool is_vmu_standalone = false;
    bool is_hikaru = false;
    bool is_hikaru_bridge = false;
    uint64_t hikaru_frame_counter = 0;
    LibretroApi libretro{};
    std::vector<uint8_t> rom_data;
    std::string rom_path;
    std::string temp_rom_path;
    std::string ext_dir;
    std::string ext_name;
    std::string ext_ext;
    retro_game_info_ext game_info_ext{};
    std::string system_dir = ".";
    std::string save_dir = ".";
    bool vars_dirty = true;

    // Integrated Dream extras: standalone/live VMU + Sega Hikaru bridge/JVS
    storm::vmu::StormVmuCore vmu_core;
    storm::hikaru::HikaruBootDescriptor hikaru_boot{};
    storm::hikaru::JvsInputMapper jvs_mapper;
    std::vector<int16_t> vmu_audio_scratch;
    std::array<uint32_t, 48 * 32> vmu_lcd_48x32{};
    std::array<uint32_t, 480 * 320> vmu_lcd_480x320{};

    // HW OpenGL/GLES3 render host for Flycast
    storm::StormHwGlHost hw_gl;
    retro_hw_render_callback hw_render{};
    bool has_hw_render = false;
    bool hw_context_reset_pending = false;
    retro_disk_control_callback disk_cb{};
    retro_disk_control_ext_callback disk_ext_cb{};
    bool has_disk_cb = false;
    bool has_disk_ext_cb = false;

    // Video state
    int video_w = 640;
    int video_h = 480;
    float fps = 60.0f;
    double src_sample_rate = 44100.0;
    unsigned libretro_pixfmt = RETRO_PIXEL_FORMAT_XRGB8888;
    std::vector<uint32_t> raw_rgba_buf;
    std::vector<uint32_t> pp_rgba_buf;
    std::vector<uint32_t> upscaled_rgba_buf;
    storm::VideoPostProcessor video_pp;

    // Audio & timing
    storm::AudioDsp audio_dsp;
    std::atomic<float> fast_forward{1.0f};
    int upscale_scale = 1;
    int upscale_mode = STORM_UPSCALE_NONE;
    int cpu_overclock_pct = 100;
    int frame_skip = 0;
    int optimization_profile = STORM_OPT_BALANCED;
    bool user_rewind_custom = false;

    // Input state (4 players + triggers + JVS + VMU)
    uint32_t player_keys[4] = {0, 0, 0, 0};
    int16_t stick_x[4] = {0, 0, 0, 0};
    int16_t stick_y[4] = {0, 0, 0, 0};
    uint8_t l_trig[4] = {0, 0, 0, 0};
    uint8_t r_trig[4] = {0, 0, 0, 0};
    uint8_t vmu_buttons = 0;
    int coin_frames = 0;
    bool test_pressed = false;
    bool service_pressed = false;

    std::vector<retro_memory_descriptor> mem_descs;
    storm::RewindRingBuffer rewind;
    size_t vmu_state_size = 0;
    std::vector<uint8_t> scratch_state;
    std::vector<uint8_t> runahead_state;
    std::vector<ActiveCheat> cheats;
    storm::MemSearchSession mem_search;
    storm::StormCompiler compiler;
    storm::StormRaState* ra_state = nullptr;
    bool hardcore_mode = false;
    bool sram_dirty = false;
    std::vector<uint8_t> last_sram_snapshot;
    char loaded_ra_hash[33] = {};
    storm::StormNetplayTransport netplay{};
    uint32_t netplay_frame_counter = 0;
    uint32_t netplay_remote_keys[4] = {0, 0, 0, 0};
    int16_t netplay_remote_stick_x[4] = {0, 0, 0, 0};
    int16_t netplay_remote_stick_y[4] = {0, 0, 0, 0};
    uint8_t netplay_remote_l_trig[4] = {0, 0, 0, 0};
    uint8_t netplay_remote_r_trig[4] = {0, 0, 0, 0};
    storm::StormTripleBuffer<std::vector<uint32_t>> b2_triple_buf{};
};

namespace {

static std::recursive_mutex g_libretro_mu;
static StormDreamContext* g_active_ctx = nullptr;
static StormDreamContext* g_loaded_ctx = nullptr;

static void retro_log_cb(enum retro_log_level level, const char* fmt, ...) {
#ifdef __ANDROID__
    if (!fmt) return;
    int prio = ANDROID_LOG_INFO;
    if (level == RETRO_LOG_ERROR) prio = ANDROID_LOG_ERROR;
    else if (level == RETRO_LOG_WARN) prio = ANDROID_LOG_WARN;
    else if (level == RETRO_LOG_DEBUG) return;
    va_list ap;
    va_start(ap, fmt);
    __android_log_vprint(prio, "StormDreamCore", fmt, ap);
    va_end(ap);
#else
    (void)level; (void)fmt;
#endif
}

static uintptr_t RETRO_CALLCONV storm_hw_get_fbo(void) {
    StormDreamContext* ctx = g_active_ctx;
    return ctx ? ctx->hw_gl.fbo_id() : 0;
}

static retro_proc_address_t RETRO_CALLCONV storm_hw_get_proc_address(const char* sym) {
    StormDreamContext* ctx = g_active_ctx;
    return ctx ? reinterpret_cast<retro_proc_address_t>(ctx->hw_gl.get_proc_address(sym)) : nullptr;
}

static bool get_core_variable(StormDreamContext* ctx, struct retro_variable* var) {
    if (!ctx || !var || !var->key) return false;
    const char* k = var->key;
    static thread_local char val_buf[64];

    auto set_val = [&](const char* v) -> bool {
        std::snprintf(val_buf, sizeof(val_buf), "%s", v);
        var->value = val_buf;
        return true;
    };

    const std::string lower_path = to_lower_str(ctx->rom_path.c_str());
    const std::string lower_title = to_lower_str(ctx->rom_info.title);
    const bool is_wince_or_coaster =
        lower_path.find("coaster") != std::string::npos ||
        lower_title.find("coaster") != std::string::npos ||
        lower_path.find("wince") != std::string::npos ||
        lower_title.find("wince") != std::string::npos;

    if (std::strcmp(k, "reicast_internal_resolution") == 0) {
        int s = std::clamp(ctx->cfg.resolution_scale, 1, 4);
        std::snprintf(val_buf, sizeof(val_buf), "%dx%d", 640 * s, 480 * s);
        var->value = val_buf;
        return true;
    }
    if (std::strcmp(k, "reicast_alpha_sorting") == 0) {
        return set_val(ctx->cfg.per_pixel_alpha ? "per-pixel (accurate)" : "per-triangle (normal)");
    }
    if (std::strcmp(k, "reicast_widescreen_hack") == 0) {
        return set_val(ctx->cfg.widescreen_hack ? "enabled" : "disabled");
    }
    if (std::strcmp(k, "reicast_cable_type") == 0) {
        if (is_wince_or_coaster) return set_val("TV (Composite)");
        if (ctx->cfg.cable_type == 0) return set_val("VGA");
        if (ctx->cfg.cable_type == 1) return set_val("TV (RGB)");
        return set_val("TV (Composite)");
    }
    if (std::strcmp(k, "reicast_region") == 0) {
        switch (ctx->cfg.region_mode) {
            case STORM_REGION_NTSC: return set_val("USA");
            case STORM_REGION_PAL:  return set_val("Europe");
            default:                return set_val("Default");
        }
    }
    if (std::strcmp(k, "reicast_broadcast") == 0) {
        return set_val(ctx->cfg.region_mode == STORM_REGION_PAL ? "PAL" : "NTSC");
    }
    if (std::strcmp(k, "reicast_language") == 0) {
        return set_val("English");
    }
    if (std::strcmp(k, "reicast_force_wince") == 0) {
        return set_val(is_wince_or_coaster ? "enabled" : "disabled");
    }
    if (std::strcmp(k, "reicast_threaded_rendering") == 0) {
        return set_val("enabled");
    }
    if (std::strcmp(k, "reicast_gdrom_fast_loading") == 0) {
        return set_val("disabled");
    }
    if (std::strcmp(k, "reicast_delay_frame_swapping") == 0) {
        return set_val(is_wince_or_coaster ? "disabled" : "enabled");
    }
    if (std::strcmp(k, "odin_renderer") == 0) {
        return set_val("opengl");
    }
    if (std::strcmp(k, "odin_threaded") == 0) {
        return set_val("enabled");
    }
    if (std::strcmp(k, "reicast_per_content_vmus") == 0) {
        return set_val("disabled");
    }
    if (std::strcmp(k, "reicast_linked_vmu_storage") == 0) {
        return set_val("disabled");
    }
    if (std::strcmp(k, "reicast_vmu1_screen_display") == 0) {
        return set_val("enabled");
    }
    if (std::strcmp(k, "reicast_hle_bios") == 0) {
        return set_val("disabled");
    }
    if (std::strcmp(k, "reicast_auto_skip_frame") == 0) {
        const bool naomi2 = (ctx->rom_info.platform == STORM_PLATFORM_NAOMI2);
        return set_val((naomi2 || ctx->frame_skip > 0) ? "some" : "disabled");
    }
    if (std::strcmp(k, "reicast_frame_skipping") == 0) {
        if (ctx->frame_skip > 0) {
            std::snprintf(val_buf, sizeof(val_buf), "%d", std::clamp(ctx->frame_skip, 1, 6));
            var->value = val_buf;
            return true;
        }
        return set_val("disabled");
    }
    if (std::strcmp(k, "reicast_sh4clock") == 0) {
        return set_val("100");
    }
    if (std::strcmp(k, "reicast_anisotropic_filtering") == 0) {
        return set_val("2");
    }
    if (std::strcmp(k, "reicast_enable_dsp") == 0) {
        return set_val("enabled");
    }
    if (std::strcmp(k, "reicast_boot_to_bios") == 0) {
        return set_val(ctx->rom_path.empty() ? "enabled" : "disabled");
    }
    if (std::strcmp(k, "reicast_allow_service_buttons") == 0) {
        return set_val("enabled");
    }
    if (std::strcmp(k, "reicast_force_freeplay") == 0) {
        return set_val("enabled");
    }
    if (std::strcmp(k, "reicast_analog_stick_deadzone") == 0) {
        return set_val("15%");
    }
    if (std::strcmp(k, "reicast_trigger_deadzone") == 0) {
        return set_val("15%");
    }
    if (std::strcmp(k, "reicast_digital_triggers") == 0) {
        return set_val("disabled");
    }
    if (std::strcmp(k, "reicast_device_port1_slot1") == 0 || std::strcmp(k, "reicast_device_port2_slot1") == 0) {
        return set_val("VMU");
    }
    if (std::strcmp(k, "reicast_device_port1_slot2") == 0 || std::strcmp(k, "reicast_device_port2_slot2") == 0) {
        return set_val("Purupuru");
    }
    return false;
}

static bool RETRO_CALLCONV storm_environ_cb(unsigned cmd, void* data) {
    StormDreamContext* ctx = g_active_ctx;
    switch (cmd) {
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
            if (!data) return false;
            auto fmt = *static_cast<const enum retro_pixel_format*>(data);
            if (fmt == RETRO_PIXEL_FORMAT_XRGB8888 || fmt == RETRO_PIXEL_FORMAT_RGB565 || fmt == RETRO_PIXEL_FORMAT_0RGB1555) {
                if (ctx) ctx->libretro_pixfmt = fmt;
                return true;
            }
            return false;
        }
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
            if (!data) return false;
            *static_cast<const char**>(data) = ctx ? ctx->system_dir.c_str() : ".";
            return true;
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
            if (!data) return false;
            *static_cast<const char**>(data) = ctx ? ctx->save_dir.c_str() : ".";
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE:
            if (!data) return false;
            return get_core_variable(ctx, static_cast<struct retro_variable*>(data));
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE: {
            if (!data) return false;
            bool dirty = ctx ? ctx->vars_dirty : false;
            if (ctx) ctx->vars_dirty = false;
            *static_cast<bool*>(data) = dirty;
            return true;
        }
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
            return true;
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            if (data) *static_cast<bool*>(data) = true;
            return true;
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
            if (data) {
                static_cast<struct retro_log_callback*>(data)->log = retro_log_cb;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_PREFERRED_HW_RENDER:
            if (!data) return false;
#ifdef __ANDROID__
            *static_cast<unsigned*>(data) = RETRO_HW_CONTEXT_OPENGLES3;
#else
            *static_cast<unsigned*>(data) = RETRO_HW_CONTEXT_OPENGL_CORE;
#endif
            return true;
        case RETRO_ENVIRONMENT_SET_HW_RENDER: {
            if (!data || !ctx) return false;
            auto* cb = static_cast<struct retro_hw_render_callback*>(data);
            if (!ctx->hw_gl.init(cb->context_type, cb->version_major, cb->version_minor, cb->depth, cb->stencil)) {
                return false;
            }
            ctx->hw_gl.clear_current();
            cb->get_current_framebuffer = storm_hw_get_fbo;
            cb->get_proc_address = storm_hw_get_proc_address;
            ctx->hw_render = *cb;
            ctx->has_hw_render = true;
            return true;
        }
        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
        case RETRO_ENVIRONMENT_SET_GEOMETRY: {
            if (!data || !ctx) return false;
            const auto* av = static_cast<const struct retro_system_av_info*>(data);
            if (av->geometry.base_width > 0 && av->geometry.base_height > 0) {
                ctx->video_w = static_cast<int>(av->geometry.base_width);
                ctx->video_h = static_cast<int>(av->geometry.base_height);
            }
            if (cmd == RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO) {
                if (av->timing.fps > 1.0) ctx->fps = static_cast<float>(av->timing.fps);
                if (av->timing.sample_rate > 1000.0) ctx->src_sample_rate = av->timing.sample_rate;
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_MEMORY_MAPS: {
            if (!data || !ctx) return false;
            const auto* map = static_cast<const struct retro_memory_map*>(data);
            if (map->descriptors && map->num_descriptors > 0) {
                ctx->mem_descs.assign(map->descriptors, map->descriptors + map->num_descriptors);
            }
            return true;
        }
        case RETRO_ENVIRONMENT_GET_GAME_INFO_EXT:
            if (!data || !ctx) return false;
            *static_cast<const struct retro_game_info_ext**>(data) = &ctx->game_info_ext;
            return true;
        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_INTERFACE:
            if (data && ctx) {
                ctx->disk_cb = *static_cast<const struct retro_disk_control_callback*>(data);
                ctx->has_disk_cb = true;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_EXT_INTERFACE:
            if (data && ctx) {
                ctx->disk_ext_cb = *static_cast<const struct retro_disk_control_ext_callback*>(data);
                ctx->has_disk_ext_cb = true;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_CONTENT_INFO_OVERRIDE:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY:
        case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
            return true;
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
            if (data) *static_cast<unsigned*>(data) = 2;
            return true;
        default:
            return false;
    }
}

static void RETRO_CALLCONV storm_video_refresh_cb(const void* data, unsigned width, unsigned height, size_t pitch) {
    StormDreamContext* ctx = g_active_ctx;
    if (!ctx || !data || width == 0 || height == 0) return;
    ctx->video_w = static_cast<int>(width);
    ctx->video_h = static_cast<int>(height);

    if (data == RETRO_HW_FRAME_BUFFER_VALID) {
        if (ctx->has_hw_render && ctx->hw_gl.is_ready()) {
            ctx->hw_gl.read_framebuffer_rgba(width, height, ctx->raw_rgba_buf, ctx->hw_render.bottom_left_origin);
        }
        return;
    }

    const size_t total = static_cast<size_t>(width) * static_cast<size_t>(height);
    ctx->raw_rgba_buf.resize(total);
    uint32_t* dst = ctx->raw_rgba_buf.data();

    if (ctx->libretro_pixfmt == RETRO_PIXEL_FORMAT_XRGB8888) {
        const auto* src = static_cast<const uint8_t*>(data);
        for (unsigned y = 0; y < height; ++y) {
            const auto* srow = reinterpret_cast<const uint32_t*>(src + static_cast<size_t>(y) * pitch);
            uint32_t* drow = dst + static_cast<size_t>(y) * width;
            for (unsigned x = 0; x < width; ++x) {
                uint32_t p = srow[x];
                drow[x] = 0xFF000000u | ((p & 0xFFu) << 16) | (p & 0x0000FF00u) | ((p >> 16) & 0xFFu);
            }
        }
    } else if (ctx->libretro_pixfmt == RETRO_PIXEL_FORMAT_RGB565) {
        const auto* src = static_cast<const uint8_t*>(data);
        for (unsigned y = 0; y < height; ++y) {
            const auto* srow = reinterpret_cast<const uint16_t*>(src + static_cast<size_t>(y) * pitch);
            uint32_t* drow = dst + static_cast<size_t>(y) * width;
            for (unsigned x = 0; x < width; ++x) {
                uint16_t p = srow[x];
                uint32_t r = ((p >> 11) & 0x1Fu) * 255u / 31u;
                uint32_t g = ((p >> 5) & 0x3Fu) * 255u / 63u;
                uint32_t b = (p & 0x1Fu) * 255u / 31u;
                drow[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        }
    } else {
        const auto* src = static_cast<const uint8_t*>(data);
        for (unsigned y = 0; y < height; ++y) {
            const auto* srow = reinterpret_cast<const uint16_t*>(src + static_cast<size_t>(y) * pitch);
            uint32_t* drow = dst + static_cast<size_t>(y) * width;
            for (unsigned x = 0; x < width; ++x) {
                uint16_t p = srow[x];
                uint32_t r = ((p >> 10) & 0x1Fu) * 255u / 31u;
                uint32_t g = ((p >> 5) & 0x1Fu) * 255u / 31u;
                uint32_t b = (p & 0x1Fu) * 255u / 31u;
                drow[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        }
    }
}

static size_t RETRO_CALLCONV storm_audio_sample_batch_cb(const int16_t* data, size_t frames) {
    StormDreamContext* ctx = g_active_ctx;
    if (ctx && data && frames > 0) {
        ctx->audio_dsp.push_source_frames(data, static_cast<int>(frames), ctx->src_sample_rate, ctx->audio_cfg);
    }
    return frames;
}

static void RETRO_CALLCONV storm_audio_sample_cb(int16_t left, int16_t right) {
    int16_t buf[2] = {left, right};
    storm_audio_sample_batch_cb(buf, 1);
}

static void RETRO_CALLCONV storm_input_poll_cb(void) {
}

static uint16_t map_storm_keys_to_retro_mask(const StormDreamContext* ctx, unsigned port) {
    if (!ctx || port >= 4) return 0;
    uint32_t k = ctx->player_keys[port];
    uint16_t mask = 0;
    if (k & STORM_KEY_A)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_B);
    if (k & STORM_KEY_B)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_A);
    if (k & STORM_KEY_X)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_Y);
    if (k & STORM_KEY_Y)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_X);
    if (k & STORM_KEY_C)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_R);
    if (k & STORM_KEY_Z)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L);
    if (k & STORM_KEY_L)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L2);
    if (k & STORM_KEY_R)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_R2);
    if (k & STORM_KEY_START) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_START);
    if ((k & STORM_KEY_UP)    || ctx->stick_y[port] < -9000) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_UP);
    if ((k & STORM_KEY_DOWN)  || ctx->stick_y[port] >  9000) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_DOWN);
    if ((k & STORM_KEY_LEFT)  || ctx->stick_x[port] < -9000) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_LEFT);
    if ((k & STORM_KEY_RIGHT) || ctx->stick_x[port] >  9000) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_RIGHT);
    if (port == 0) {
        if ((k & STORM_KEY_COIN) || ctx->coin_frames > 0) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_SELECT);
        if (ctx->is_hikaru) {
            if ((k & STORM_KEY_SERVICE) || ctx->service_pressed) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L3);
            if ((k & STORM_KEY_TEST) || ctx->test_pressed)       mask |= (1u << RETRO_DEVICE_ID_JOYPAD_R3);
        } else {
            if ((k & STORM_KEY_TEST) || ctx->test_pressed)       mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L3);
            if ((k & STORM_KEY_SERVICE) || ctx->service_pressed) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_R3);
        }
    }
    return mask;
}

static int16_t RETRO_CALLCONV storm_input_state_cb(unsigned port, unsigned device, unsigned index, unsigned id) {
    StormDreamContext* ctx = g_active_ctx;
    if (!ctx || port >= 4) return 0;
    if (device == RETRO_DEVICE_JOYPAD) {
        uint16_t m = map_storm_keys_to_retro_mask(ctx, port);
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return static_cast<int16_t>(m);
        if (id < 16) return (m & (1u << id)) ? 1 : 0;
        return 0;
    }
    if (device == RETRO_DEVICE_ANALOG) {
        if (index == RETRO_DEVICE_INDEX_ANALOG_LEFT) {
            if (id == RETRO_DEVICE_ID_ANALOG_X) {
                if (ctx->stick_x[port] != 0) return ctx->stick_x[port];
                if (ctx->player_keys[port] & STORM_KEY_LEFT)  return -32767;
                if (ctx->player_keys[port] & STORM_KEY_RIGHT) return  32767;
                return 0;
            }
            if (id == RETRO_DEVICE_ID_ANALOG_Y) {
                if (ctx->stick_y[port] != 0) return ctx->stick_y[port];
                if (ctx->player_keys[port] & STORM_KEY_UP)   return -32767;
                if (ctx->player_keys[port] & STORM_KEY_DOWN) return  32767;
                return 0;
            }
        } else if (index == RETRO_DEVICE_INDEX_ANALOG_BUTTON) {
            if (id == RETRO_DEVICE_ID_JOYPAD_L2) {
                if (ctx->l_trig[port] > 0) return static_cast<int16_t>(ctx->l_trig[port]) * 128;
                return (ctx->player_keys[port] & STORM_KEY_L) ? 32767 : 0;
            }
            if (id == RETRO_DEVICE_ID_JOYPAD_R2) {
                if (ctx->r_trig[port] > 0) return static_cast<int16_t>(ctx->r_trig[port]) * 128;
                return (ctx->player_keys[port] & STORM_KEY_R) ? 32767 : 0;
            }
        }
        return 0;
    }
    return 0;
}

static void sync_vmu_palette(StormDreamContext* ctx) {
    switch (ctx->cfg.vmu_palette) {
        case STORM_VMU_PALETTE_BACKLIT_CYAN:
            ctx->vmu_core.setLcdPalette(storm::vmu::LcdPalette::BacklitCyan);
            break;
        case STORM_VMU_PALETTE_MONOCHROME:
            ctx->vmu_core.setLcdPalette(storm::vmu::LcdPalette::Monochrome);
            break;
        default:
            ctx->vmu_core.setLcdPalette(storm::vmu::LcdPalette::ClassicGreen);
            break;
    }
}

static void sync_jvs_state(StormDreamContext* ctx) {
    storm::hikaru::HikaruInputState st{};
    st.testButton = ctx->test_pressed || ((ctx->player_keys[0] & STORM_KEY_TEST) != 0);
    st.serviceButton = ctx->service_pressed || ((ctx->player_keys[0] & STORM_KEY_SERVICE) != 0);
    st.coin1 = ((ctx->player_keys[0] & STORM_KEY_COIN) != 0) || ctx->coin_frames > 0;
    for (int p = 0; p < 2; ++p) {
        uint32_t k = ctx->player_keys[p];
        st.players[p].up = (k & STORM_KEY_UP) != 0;
        st.players[p].down = (k & STORM_KEY_DOWN) != 0;
        st.players[p].left = (k & STORM_KEY_LEFT) != 0;
        st.players[p].right = (k & STORM_KEY_RIGHT) != 0;
        st.players[p].start = (k & STORM_KEY_START) != 0;
        st.players[p].buttons[0] = (k & STORM_KEY_A) != 0;
        st.players[p].buttons[1] = (k & STORM_KEY_B) != 0;
        st.players[p].buttons[2] = (k & STORM_KEY_X) != 0;
        st.players[p].buttons[3] = (k & STORM_KEY_Y) != 0;
        st.players[p].buttons[4] = (k & STORM_KEY_C) != 0;
        st.players[p].buttons[5] = (k & STORM_KEY_Z) != 0;
        st.analog[static_cast<size_t>(p * 2 + 0)] = static_cast<uint16_t>(std::clamp(static_cast<int>(ctx->stick_x[p]) + 32768, 0, 65535));
        st.analog[static_cast<size_t>(p * 2 + 1)] = static_cast<uint16_t>(std::clamp(static_cast<int>(ctx->stick_y[p]) + 32768, 0, 65535));
    }
    ctx->jvs_mapper.updateInput(st);
}

struct NetplaySavedInputs {
    bool applied = false;
    uint32_t keys[2] = {0, 0};
    int16_t sx[2] = {0, 0};
    int16_t sy[2] = {0, 0};
    uint8_t lt[2] = {0, 0};
    uint8_t rt[2] = {0, 0};
};

static NetplaySavedInputs netplay_begin_frame_sync(StormDreamContext* ctx) {
    NetplaySavedInputs saved{};
    if (!ctx || !ctx->netplay.is_active()) return saved;
    const int mode = ctx->netplay.active_mode();
    if (mode < storm::STORM_MP_LAN_HOST) return saved;

    const int local_slot = std::clamp(ctx->netplay.active_player_slot(), 0, 1);
    for (int p = 0; p < 2; ++p) {
        saved.keys[p] = ctx->player_keys[p];
        saved.sx[p] = ctx->stick_x[p];
        saved.sy[p] = ctx->stick_y[p];
        saved.lt[p] = ctx->l_trig[p];
        saved.rt[p] = ctx->r_trig[p];
    }

    const uint32_t local_mask = saved.keys[0];
    const uint16_t local_sx = static_cast<uint16_t>(saved.sx[0]);
    const uint16_t local_sy = static_cast<uint16_t>(saved.sy[0]);
    storm::StormMpPacket out_pkt{};
    out_pkt.frame = ctx->netplay_frame_counter++;
    out_pkt.channel = 0;
    out_pkt.player_slot = static_cast<uint8_t>(local_slot);
    out_pkt.payload = {
        static_cast<uint8_t>(local_mask & 0xFFu),
        static_cast<uint8_t>((local_mask >> 8) & 0xFFu),
        static_cast<uint8_t>((local_mask >> 16) & 0xFFu),
        static_cast<uint8_t>((local_mask >> 24) & 0xFFu),
        static_cast<uint8_t>(local_sx & 0xFFu),
        static_cast<uint8_t>((local_sx >> 8) & 0xFFu),
        static_cast<uint8_t>(local_sy & 0xFFu),
        static_cast<uint8_t>((local_sy >> 8) & 0xFFu),
        saved.lt[0],
        saved.rt[0],
    };
    ctx->netplay.send_packet(out_pkt);

    storm::StormMpPacket in_pkt{};
    while (ctx->netplay.poll_packet(in_pkt)) {
        if (in_pkt.channel == 0 && in_pkt.payload.size() >= 4 && in_pkt.player_slot < 4 && in_pkt.player_slot != local_slot) {
            const uint8_t s = in_pkt.player_slot;
            ctx->netplay_remote_keys[s] = static_cast<uint32_t>(in_pkt.payload[0]) |
                                          (static_cast<uint32_t>(in_pkt.payload[1]) << 8) |
                                          (static_cast<uint32_t>(in_pkt.payload[2]) << 16) |
                                          (static_cast<uint32_t>(in_pkt.payload[3]) << 24);
            if (in_pkt.payload.size() >= 10) {
                ctx->netplay_remote_stick_x[s] = static_cast<int16_t>(
                    static_cast<uint16_t>(in_pkt.payload[4]) | (static_cast<uint16_t>(in_pkt.payload[5]) << 8));
                ctx->netplay_remote_stick_y[s] = static_cast<int16_t>(
                    static_cast<uint16_t>(in_pkt.payload[6]) | (static_cast<uint16_t>(in_pkt.payload[7]) << 8));
                ctx->netplay_remote_l_trig[s] = in_pkt.payload[8];
                ctx->netplay_remote_r_trig[s] = in_pkt.payload[9];
            }
        }
    }

    if (local_slot == 1) {
        ctx->player_keys[1] = saved.keys[0] | saved.keys[1];
        ctx->stick_x[1] = saved.sx[0];
        ctx->stick_y[1] = saved.sy[0];
        ctx->l_trig[1] = saved.lt[0];
        ctx->r_trig[1] = saved.rt[0];

        ctx->player_keys[0] = ctx->netplay_remote_keys[0];
        ctx->stick_x[0] = ctx->netplay_remote_stick_x[0];
        ctx->stick_y[0] = ctx->netplay_remote_stick_y[0];
        ctx->l_trig[0] = ctx->netplay_remote_l_trig[0];
        ctx->r_trig[0] = ctx->netplay_remote_r_trig[0];
    } else {
        ctx->player_keys[1] = saved.keys[1] | ctx->netplay_remote_keys[1];
        if (saved.sx[1] == 0 && saved.sy[1] == 0) {
            ctx->stick_x[1] = ctx->netplay_remote_stick_x[1];
            ctx->stick_y[1] = ctx->netplay_remote_stick_y[1];
        }
        if (saved.lt[1] == 0) ctx->l_trig[1] = ctx->netplay_remote_l_trig[1];
        if (saved.rt[1] == 0) ctx->r_trig[1] = ctx->netplay_remote_r_trig[1];
    }
    saved.applied = true;
    return saved;
}

static void netplay_end_frame_sync(StormDreamContext* ctx, const NetplaySavedInputs& saved) {
    if (!ctx || !saved.applied) return;
    for (int p = 0; p < 2; ++p) {
        ctx->player_keys[p] = saved.keys[p];
        ctx->stick_x[p] = saved.sx[p];
        ctx->stick_y[p] = saved.sy[p];
        ctx->l_trig[p] = saved.lt[p];
        ctx->r_trig[p] = saved.rt[p];
    }
}

static void unload_backend_locked(StormDreamContext* ctx) {
    if (!ctx) return;
    if (ctx->rom_loaded && !ctx->is_vmu_standalone && !ctx->is_hikaru_bridge && ctx->libretro.lib.is_loaded()) {
        g_active_ctx = ctx;
        if (ctx->has_hw_render && ctx->hw_gl.is_ready()) {
            ctx->hw_gl.make_current();
            if (ctx->hw_render.context_destroy && !ctx->hw_context_reset_pending) {
                ctx->hw_render.context_destroy();
            }
            ctx->hw_gl.clear_current();
        }
        ctx->libretro.unload_game();
        ctx->libretro.deinit();
        ctx->libretro.unload();
        if (g_loaded_ctx == ctx) g_loaded_ctx = nullptr;
    } else if (ctx->libretro.lib.is_loaded()) {
        ctx->libretro.unload();
        if (g_loaded_ctx == ctx) g_loaded_ctx = nullptr;
    }
    ctx->hw_gl.destroy();
    ctx->has_hw_render = false;
    ctx->hw_context_reset_pending = false;
    const bool was_vmu_loaded = ctx->is_vmu_standalone && ctx->rom_loaded;
    ctx->rom_loaded = false;
    if (was_vmu_loaded) {
        std::string vmu_card = (!ctx->save_dir.empty() && ctx->save_dir != ".")
            ? (ctx->save_dir + "/vmu_save_A1.bin")
            : (ctx->system_dir + "/dc/vmu_save_A1.bin");
        std::vector<uint8_t> flash_out(storm::vmu::StormVmuCore::kFlashSize);
        ctx->vmu_core.exportVmuFlash(flash_out.data());
        if (FILE* fp = std::fopen(vmu_card.c_str(), "wb")) {
            std::fwrite(flash_out.data(), 1, flash_out.size(), fp);
            std::fclose(fp);
        }
    }
    ctx->is_vmu_standalone = false;
    ctx->is_hikaru = false;
    ctx->is_hikaru_bridge = false;
    ctx->hikaru_frame_counter = 0;
    ctx->mem_descs.clear();
    ctx->compiler.fastmem().invalidate();
    ctx->rewind.reset();
    ctx->video_pp.reset();
    ctx->audio_dsp.reset();
    ctx->runahead_state.clear();
    ctx->last_sram_snapshot.clear();
    ctx->sram_dirty = false;
    ctx->loaded_ra_hash[0] = '\0';
}

static int init_vmu_standalone_locked(StormDreamContext* ctx, const char* vname) {
    ctx->is_vmu_standalone = true;
    ctx->is_hikaru = false;
    ctx->vmu_core.reset(false);
    sync_vmu_palette(ctx);
    if (ctx->cfg.vmu_bios_path[0]) {
        ctx->vmu_core.loadBiosFile(ctx->cfg.vmu_bios_path);
    } else if (ctx->cfg.bios_dc_dir[0]) {
        std::string root = normalize_bios_root_dir(ctx->cfg.bios_dc_dir);
        ctx->vmu_core.loadBiosFile((root + "/vmu_bios.bin").c_str());
    }
    // Link standalone VMU flash with shared Dreamcast Port A Slot 1 card (vmu_save_A1.bin)
    {
        std::string vmu_card = (!ctx->save_dir.empty() && ctx->save_dir != ".")
            ? (ctx->save_dir + "/vmu_save_A1.bin")
            : (ctx->system_dir + "/dc/vmu_save_A1.bin");
        std::vector<uint8_t> shared_card;
        if (read_file_bytes(vmu_card.c_str(), shared_card, storm::vmu::StormVmuCore::kFlashSize) &&
            shared_card.size() == storm::vmu::StormVmuCore::kFlashSize) {
            ctx->vmu_core.importVmuFlash(shared_card.data());
        }
    }
    if (!ctx->rom_data.empty()) {
        std::string ext = to_lower_ext(vname);
        if (!ctx->vmu_core.loadImage(ctx->rom_data.data(), ctx->rom_data.size(), ext, true)) {
            return -2;
        }
    }
    ctx->video_w = storm::vmu::StormVmuCore::kLcdWidth * 10;
    ctx->video_h = storm::vmu::StormVmuCore::kLcdHeight * 10;
    ctx->fps = 60.0f;
    ctx->src_sample_rate = static_cast<double>(storm::vmu::StormVmuCore::kSampleRate);
    ctx->rom_loaded = true;

    ctx->compiler.configure(true, storm_dream_resolve_compiler_mode(ctx->cfg.compiler_mode));
    ctx->compiler.fastmem().bind(storm::FASTMEM_SLOT_0, ctx->vmu_core.flashDataMutable(), storm::vmu::StormVmuCore::kFlashSize);
    ctx->rewind.configure(ctx->cfg.rewind_enabled != 0 && !ctx->hardcore_mode,
                          ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);
    if (!ctx->rom_data.empty()) {
        compute_md5_hex(ctx->rom_data.data(), ctx->rom_data.size(), ctx->loaded_ra_hash);
    }
    ctx->vmu_core.renderLcd480x320(ctx->vmu_lcd_480x320.data());
    ctx->raw_rgba_buf.assign(ctx->vmu_lcd_480x320.begin(), ctx->vmu_lcd_480x320.end());
    for (uint32_t& px : ctx->raw_rgba_buf) {
        uint32_t r = (px >> 16) & 0xFFu;
        uint32_t g = (px >> 8) & 0xFFu;
        uint32_t b = px & 0xFFu;
        px = 0xFF000000u | (b << 16) | (g << 8) | r;
    }
    return 0;
}

static int init_hikaru_bridge_locked(StormDreamContext* ctx, const char* path_or_name) {
    if (ctx->cfg.bios_dc_dir[0]) {
        ctx->system_dir = normalize_bios_root_dir(ctx->cfg.bios_dc_dir);
    } else if (path_or_name && path_or_name[0] &&
               (std::strchr(path_or_name, '/') != nullptr || std::strchr(path_or_name, '\\') != nullptr)) {
        ctx->system_dir = dirname_of(path_or_name);
    }
    std::string hikaru_zip = ctx->system_dir + "/dc/hikaru.zip";
    std::string game_id = basename_no_ext(path_or_name);
    ctx->hikaru_boot = storm::hikaru::HikaruBootDescriptor{};
    ctx->hikaru_boot.gameId = game_id;
    bool built = false;
    if (path_or_name && path_or_name[0]) {
        built = storm::hikaru::StormHikaruBridge::buildBootDescriptorFromFiles(
            hikaru_zip, path_or_name, game_id, ctx->hikaru_boot);
    }
    if (!built && !ctx->rom_data.empty()) {
        std::vector<uint8_t> bios_bytes;
        if (read_file_bytes(hikaru_zip.c_str(), bios_bytes, 32u * 1024u * 1024u)) {
            built = storm::hikaru::StormHikaruBridge::buildBootDescriptor(
                bios_bytes.data(), bios_bytes.size(),
                ctx->rom_data.data(), ctx->rom_data.size(),
                game_id, ctx->hikaru_boot);
        }
    }
    if (!built) {
        storm::hikaru::StormHikaruBridge::validateBiosZipFile(hikaru_zip, ctx->hikaru_boot);
        ctx->hikaru_boot.gameId = game_id;
    }

    ctx->is_hikaru = true;
    ctx->is_hikaru_bridge = true;
    ctx->is_vmu_standalone = false;
    ctx->hikaru_frame_counter = 0;
    ctx->jvs_mapper.reset();
    sync_jvs_state(ctx);

    ctx->video_w = 640;
    ctx->video_h = 480;
    ctx->fps = 60.0f;
    ctx->src_sample_rate = 44100.0;
    ctx->raw_rgba_buf.resize(640u * 480u);
    storm::hikaru::renderHikaruTelemetryFrame(ctx->hikaru_boot, ctx->jvs_mapper, 0, ctx->raw_rgba_buf.data());
    ctx->rom_loaded = true;

    ctx->compiler.configure(true, storm_dream_resolve_compiler_mode(ctx->cfg.compiler_mode));
    ctx->rewind.configure(ctx->cfg.rewind_enabled != 0 && !ctx->hardcore_mode,
                          ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);
    if (!ctx->rom_data.empty()) {
        compute_md5_hex(ctx->rom_data.data(), ctx->rom_data.size(), ctx->loaded_ra_hash);
    }
    return 0;
}

static int init_flycast_locked(StormDreamContext* ctx, const char* path_for_flycast) {
    const bool use_odin = (ctx->rom_info.platform == STORM_PLATFORM_HIKARU);
    if (use_odin) {
        // Stage hikaru.zip into <system_dir>/odin/hikaru.zip for Odin libretro core
        std::string sys_root = ctx->cfg.bios_dc_dir[0] ? normalize_bios_root_dir(ctx->cfg.bios_dc_dir) : ctx->system_dir;
        if (!sys_root.empty()) {
            std::string odin_dir = sys_root + "/odin";
            std::string src_hk = sys_root + "/dc/hikaru.zip";
            if (!std::filesystem::exists(src_hk)) {
                std::string alt_hk = sys_root + "/hikaru.zip";
                if (std::filesystem::exists(alt_hk)) src_hk = alt_hk;
            }
            std::error_code ec;
            std::filesystem::create_directories(odin_dir, ec);
            std::vector<uint8_t> hk_bytes;
            if (read_file_bytes(src_hk.c_str(), hk_bytes, 32u * 1024u * 1024u)) {
                // Odin looks for hikaru.zip, mie.zip (315-6146.bin), and jvs13551.zip (315-6215.bin) in system/odin/
                const char* odin_bios_sets[] = { "hikaru.zip", "mie.zip", "jvs13551.zip" };
                for (const char* set_name : odin_bios_sets) {
                    std::string dst = odin_dir + "/" + set_name;
                    if (!std::filesystem::exists(dst, ec)) {
                        write_file_bytes(dst.c_str(), hk_bytes.data(), hk_bytes.size());
                    }
                }
            }
        }
    }
    if (!ctx->libretro.load(use_odin)) {
        if (use_odin) return init_hikaru_bridge_locked(ctx, path_for_flycast);
        return -2;
    }

    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (g_loaded_ctx && g_loaded_ctx != ctx) {
        unload_backend_locked(g_loaded_ctx);
    }

    int mode = storm_dream_resolve_compiler_mode(ctx->cfg.compiler_mode);
    ctx->compiler.configure(true, mode);

    if (ctx->cfg.bios_dc_dir[0]) {
        ctx->system_dir = normalize_bios_root_dir(ctx->cfg.bios_dc_dir);
    } else if (path_for_flycast && path_for_flycast[0] &&
               (std::strchr(path_for_flycast, '/') != nullptr || std::strchr(path_for_flycast, '\\') != nullptr)) {
        ctx->system_dir = dirname_of(path_for_flycast);
    }

    ctx->is_hikaru = (ctx->rom_info.platform == STORM_PLATFORM_HIKARU);
    if (ctx->is_hikaru) {
        ctx->jvs_mapper.reset();
        std::string hikaru_zip = ctx->system_dir + "/dc/hikaru.zip";
        storm::hikaru::StormHikaruBridge::validateBiosZipFile(hikaru_zip, ctx->hikaru_boot);
    }

    g_active_ctx = ctx;
    ctx->vars_dirty = true;
    ctx->libretro_pixfmt = RETRO_PIXEL_FORMAT_XRGB8888;
    ctx->has_hw_render = false;
    ctx->hw_context_reset_pending = false;

    ctx->libretro.set_environment(storm_environ_cb);
    ctx->libretro.set_video_refresh(storm_video_refresh_cb);
    ctx->libretro.set_audio_sample(storm_audio_sample_cb);
    ctx->libretro.set_audio_sample_batch(storm_audio_sample_batch_cb);
    ctx->libretro.set_input_poll(storm_input_poll_cb);
    ctx->libretro.set_input_state(storm_input_state_cb);
    ctx->libretro.init();

    bool ok = false;
    if (path_for_flycast && path_for_flycast[0]) {
        ctx->ext_dir = dirname_of(path_for_flycast);
        ctx->ext_name = basename_no_ext(path_for_flycast);
        ctx->ext_ext = to_lower_ext(path_for_flycast);
        if (!ctx->ext_ext.empty() && ctx->ext_ext[0] == '.') ctx->ext_ext.erase(0, 1);

        std::memset(&ctx->game_info_ext, 0, sizeof(ctx->game_info_ext));
        ctx->game_info_ext.full_path = path_for_flycast;
        ctx->game_info_ext.dir = ctx->ext_dir.c_str();
        ctx->game_info_ext.name = ctx->ext_name.c_str();
        ctx->game_info_ext.ext = ctx->ext_ext.c_str();

        struct retro_game_info ginfo{};
        ginfo.path = path_for_flycast;
        ginfo.data = nullptr;
        ginfo.size = 0;
        ok = ctx->libretro.load_game(&ginfo);
    } else {
        ok = ctx->libretro.load_game(nullptr);
    }

    if (!ok) {
        ctx->libretro.deinit();
        ctx->libretro.unload();
        ctx->hw_gl.destroy();
        ctx->has_hw_render = false;
        ctx->hw_context_reset_pending = false;
        if (use_odin) return init_hikaru_bridge_locked(ctx, path_for_flycast);
        return -3;
    }

    // Defer hw_render.context_reset() to the first storm_dream_run_frame() on StormDreamEmuThread
    if (ctx->has_hw_render && ctx->hw_gl.is_ready()) {
        ctx->hw_context_reset_pending = true;
        ctx->hw_gl.clear_current();
    }

    struct retro_system_av_info av{};
    ctx->libretro.get_system_av_info(&av);
    if (av.geometry.base_width > 0 && av.geometry.base_height > 0) {
        ctx->video_w = static_cast<int>(av.geometry.base_width);
        ctx->video_h = static_cast<int>(av.geometry.base_height);
    }
    if (av.timing.fps > 1.0) ctx->fps = static_cast<float>(av.timing.fps);
    if (av.timing.sample_rate > 1000.0) ctx->src_sample_rate = av.timing.sample_rate;

    for (unsigned p = 0; p < 4; ++p) {
        ctx->libretro.set_controller_port_device(p, RETRO_DEVICE_JOYPAD);
    }

    ctx->rom_loaded = true;
    g_loaded_ctx = ctx;

    void* ram = ctx->libretro.get_memory_data(RETRO_MEMORY_SYSTEM_RAM);
    size_t ram_sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    if (ram && ram_sz > 0) ctx->compiler.fastmem().bind(storm::FASTMEM_SLOT_0, ram, ram_sz);

    ctx->rewind.configure(ctx->cfg.rewind_enabled != 0 && !ctx->hardcore_mode,
                          ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);
    if (!ctx->rom_data.empty()) {
        rc_hash_generate_from_buffer(ctx->loaded_ra_hash, RC_CONSOLE_DREAMCAST, ctx->rom_data.data(), ctx->rom_data.size());
    }
    return 0;
}

} // namespace

extern "C" {

STORM_DREAM_API const char* storm_dream_version(void) {
    return STORM_DREAM_VERSION_STRING;
}

STORM_DREAM_API StormDreamContext* storm_dream_create(void) {
    auto* ctx = new StormDreamContext();
    storm_dream_get_default_config(&ctx->cfg);
    ctx->audio_cfg.highpass_mode = ctx->cfg.audio_highpass_mode;
    ctx->audio_cfg.interp_mode = ctx->cfg.audio_interp_mode;
    for (int i = 0; i < 6; ++i) ctx->audio_cfg.channel_volumes[i] = ctx->cfg.channel_volumes[i];
    ctx->audio_cfg.master_volume = ctx->cfg.master_volume;
    ctx->audio_cfg.dynamic_rate_control = ctx->cfg.dynamic_rate_control;
    ctx->audio_cfg.drc_max_skew = ctx->cfg.drc_max_skew;
    ctx->audio_cfg.target_sample_rate = 48000;
    ctx->ra_state = storm::ra_create();
    ctx->compiler.configure(true, storm_dream_resolve_compiler_mode(ctx->cfg.compiler_mode));
    return ctx;
}

STORM_DREAM_API void storm_dream_destroy(StormDreamContext* ctx) {
    if (!ctx) return;
    {
        std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
        std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
        ctx->netplay.stop();
        unload_backend_locked(ctx);
        if (ctx->ra_state) {
            storm::ra_destroy(ctx->ra_state);
            ctx->ra_state = nullptr;
        }
    }
    delete ctx;
}

STORM_DREAM_API void storm_dream_reset(StormDreamContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (!ctx->rom_loaded) return;
    if (ctx->is_vmu_standalone) {
        ctx->vmu_core.reset(true);
    } else if (ctx->is_hikaru_bridge) {
        ctx->jvs_mapper.reset();
        ctx->hikaru_frame_counter = 0;
        sync_jvs_state(ctx);
        storm::hikaru::renderHikaruTelemetryFrame(ctx->hikaru_boot, ctx->jvs_mapper, 0, ctx->raw_rgba_buf.data());
    } else if (ctx->libretro.lib.is_loaded()) {
        std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
        g_active_ctx = ctx;
        if (ctx->has_hw_render && ctx->hw_gl.is_ready()) {
            ctx->hw_gl.make_current();
            if (ctx->hw_context_reset_pending && ctx->hw_render.context_reset) {
                ctx->hw_render.context_reset();
                ctx->hw_context_reset_pending = false;
            }
        }
        ctx->libretro.reset();
    }
    ctx->rewind.reset();
    ctx->audio_dsp.reset();
    ctx->video_pp.reset();
}

STORM_DREAM_API void storm_dream_get_default_config(StormDreamConfig* out_cfg) {
    if (!out_cfg) return;
    std::memset(out_cfg, 0, sizeof(*out_cfg));
    out_cfg->compiler_mode = STORM_COMPILER_BALANCED;
    out_cfg->region_mode = STORM_REGION_AUTO;
    out_cfg->resolution_scale = 2;
    out_cfg->widescreen_hack = 0;
    out_cfg->per_pixel_alpha = 0;
    out_cfg->cable_type = 2; /* TV (Composite) */
    out_cfg->vmu_palette = STORM_VMU_PALETTE_CLASSIC_GREEN;
    out_cfg->enable_vmu_audio = 1;
    out_cfg->fsr_mode = 2; // FSR 3.1
    out_cfg->fsr_quality = STORM_FSR_SUPER_QUALITY; // 80% default
    out_cfg->color_correction_mode = STORM_COLOR_CORRECTION_DISABLED;
    out_cfg->video_filter = STORM_VIDEO_FILTER_FSR3;
    out_cfg->audio_highpass_mode = STORM_AUDIO_HIGHPASS_ACCURATE;
    out_cfg->audio_interp_mode = STORM_AUDIO_INTERP_HERMITE;
    for (int i = 0; i < 6; ++i) out_cfg->channel_volumes[i] = 1.0f;
    out_cfg->master_volume = 1.0f;
    out_cfg->run_ahead_frames = 0;
    out_cfg->rewind_enabled = 0;
    out_cfg->rewind_buffer_mb = 32;
    out_cfg->rewind_interval = 4;
    out_cfg->dynamic_rate_control = 1;
    out_cfg->drc_max_skew = 0.005f;
    out_cfg->optimization_profile = STORM_OPT_BALANCED;
}

STORM_DREAM_API int storm_dream_set_config(StormDreamContext* ctx, const StormDreamConfig* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->cfg = *cfg;
    ctx->vars_dirty = true;
    sync_vmu_palette(ctx);
    ctx->audio_cfg.highpass_mode = cfg->audio_highpass_mode;
    ctx->audio_cfg.interp_mode = cfg->audio_interp_mode;
    for (int i = 0; i < 6; ++i) ctx->audio_cfg.channel_volumes[i] = cfg->channel_volumes[i];
    ctx->audio_cfg.master_volume = cfg->master_volume;
    ctx->audio_cfg.dynamic_rate_control = cfg->dynamic_rate_control;
    ctx->audio_cfg.drc_max_skew = cfg->drc_max_skew;
    ctx->compiler.configure(true, storm_dream_resolve_compiler_mode(cfg->compiler_mode));
    if (!ctx->user_rewind_custom) {
        ctx->rewind.configure(cfg->rewind_enabled != 0 && !ctx->hardcore_mode, cfg->rewind_buffer_mb, cfg->rewind_interval);
    }
    return 0;
}

STORM_DREAM_API int storm_dream_set_audio_config(StormDreamContext* ctx, const StormDreamAudioConfig* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->audio_cfg = *cfg;
    if (ctx->audio_cfg.target_sample_rate <= 0) ctx->audio_cfg.target_sample_rate = 48000;
    return 0;
}

STORM_DREAM_API int storm_dream_load_rom_file(StormDreamContext* ctx, const char* rom_path) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    unload_backend_locked(ctx);

    if (!rom_path || !rom_path[0]) {
        // Boot to Dreamcast BIOS
        ctx->rom_path.clear();
        ctx->rom_data.clear();
        fill_rom_info(nullptr, 0, "Dreamcast_BIOS.cdi", &ctx->rom_info);
        return init_flycast_locked(ctx, nullptr);
    }

    ctx->rom_path = rom_path;
    std::vector<uint8_t> head;
    read_file_bytes(rom_path, head, 4u * 1024u * 1024u);
    if (to_lower_ext(rom_path) == ".zip") {
        if (head.size() < 22 || !(head[0] == 'P' && head[1] == 'K')) {
            return -3;
        }
        std::vector<uint8_t> vmu_bytes;
        std::string vmu_name;
        if (try_extract_vmu_from_zip(head.data(), head.size(), vmu_bytes, vmu_name)) {
            fill_rom_info(vmu_bytes.data(), vmu_bytes.size(), vmu_name.c_str(), &ctx->rom_info);
            ctx->rom_info.platform = STORM_PLATFORM_VMU;
            ctx->rom_data = std::move(vmu_bytes);
            return init_vmu_standalone_locked(ctx, vmu_name.c_str());
        }
    }
    fill_rom_info(head.data(), head.size(), rom_path, &ctx->rom_info);
    if (ctx->rom_info.platform == STORM_PLATFORM_VMU) {
        ctx->rom_data = std::move(head);
        return init_vmu_standalone_locked(ctx, rom_path);
    }
    ctx->rom_data = std::move(head);
    return init_flycast_locked(ctx, rom_path);
}

STORM_DREAM_API int storm_dream_load_rom_buffer(StormDreamContext* ctx, const void* data, size_t size, const char* virtual_name) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    unload_backend_locked(ctx);

    const char* vname = (virtual_name && virtual_name[0]) ? virtual_name : "game.cdi";
    const auto* bytes = static_cast<const uint8_t*>(data);
    if (bytes && size > 0) ctx->rom_data.assign(bytes, bytes + size);
    else ctx->rom_data.clear();

    if (to_lower_ext(vname) == ".zip") {
        std::vector<uint8_t> vmu_bytes;
        std::string vmu_name;
        if (try_extract_vmu_from_zip(ctx->rom_data.data(), ctx->rom_data.size(), vmu_bytes, vmu_name)) {
            fill_rom_info(vmu_bytes.data(), vmu_bytes.size(), vmu_name.c_str(), &ctx->rom_info);
            ctx->rom_info.platform = STORM_PLATFORM_VMU;
            ctx->rom_data = std::move(vmu_bytes);
            ctx->rom_path = vmu_name;
            return init_vmu_standalone_locked(ctx, vmu_name.c_str());
        }
    }

    fill_rom_info(ctx->rom_data.data(), ctx->rom_data.size(), vname, &ctx->rom_info);
    if (ctx->rom_info.platform == STORM_PLATFORM_VMU) {
        ctx->rom_path = vname;
        return init_vmu_standalone_locked(ctx, vname);
    }
    if (ctx->rom_info.platform == STORM_PLATFORM_HIKARU) {
        ctx->rom_path = vname;
        return init_hikaru_bridge_locked(ctx, vname);
    }
    if (!ctx->rom_data.empty()) {
        std::string tmp_dir = ctx->save_dir.empty() ? "." : ctx->save_dir;
        ctx->temp_rom_path = tmp_dir + "/storm_dream_buf_" + basename_no_ext(vname) + to_lower_ext(vname);
        if (write_file_bytes(ctx->temp_rom_path.c_str(), ctx->rom_data.data(), ctx->rom_data.size())) {
            ctx->rom_path = ctx->temp_rom_path;
            return init_flycast_locked(ctx, ctx->rom_path.c_str());
        }
    }
    ctx->rom_path.clear();
    return init_flycast_locked(ctx, nullptr);
}

STORM_DREAM_API void storm_dream_unload_rom(StormDreamContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    unload_backend_locked(ctx);
}

STORM_DREAM_API int storm_dream_inspect_rom_file(const char* rom_path, StormDreamRomInfo* out_info) {
    if (!rom_path || !out_info) return -1;
    uint64_t real_size = get_file_size_64(rom_path);
    std::vector<uint8_t> head;
    if (!read_file_bytes(rom_path, head, 1024u * 1024u)) return -1;
    fill_rom_info(head.data(), head.size(), rom_path, out_info);
    if (real_size > 0) {
        out_info->rom_size = static_cast<uint32_t>(std::min<uint64_t>(real_size, static_cast<uint64_t>(UINT32_MAX)));
    }
    return 0;
}

STORM_DREAM_API int storm_dream_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, StormDreamRomInfo* out_info) {
    if (!data || size == 0 || !out_info) return -1;
    fill_rom_info(static_cast<const uint8_t*>(data), size, virtual_name ? virtual_name : "game.cdi", out_info);
    return 0;
}

STORM_DREAM_API int storm_dream_get_rom_info(const StormDreamContext* ctx, StormDreamRomInfo* out_info) {
    if (!ctx || !out_info || !ctx->rom_loaded) return -1;
    *out_info = ctx->rom_info;
    return 0;
}

STORM_DREAM_API int storm_dream_apply_patch_file(StormDreamContext* ctx, const char* patch_path) {
    if (!ctx || !patch_path || ctx->rom_data.empty()) return -1;
    std::vector<uint8_t> patch;
    if (!read_file_bytes(patch_path, patch)) return -1;
    std::vector<uint8_t> out_rom;
    if (!storm::apply_soft_patch(ctx->rom_data.data(), ctx->rom_data.size(), patch.data(), patch.size(), out_rom)) return -1;
    return storm_dream_load_rom_buffer(ctx, out_rom.data(), out_rom.size(), ctx->rom_path.c_str());
}

STORM_DREAM_API int storm_dream_apply_patch_buffer(const void* rom_data, size_t rom_size,
                                                 const void* patch_data, size_t patch_size,
                                                 uint8_t** out_patched, size_t* out_size) {
    if (!rom_data || !patch_data || !out_patched || !out_size) return -1;
    std::vector<uint8_t> out_rom;
    if (!storm::apply_soft_patch(static_cast<const uint8_t*>(rom_data), rom_size,
                                 static_cast<const uint8_t*>(patch_data), patch_size, out_rom)) {
        return -1;
    }
    uint8_t* p = static_cast<uint8_t*>(std::malloc(out_rom.size()));
    if (!p) return -1;
    std::memcpy(p, out_rom.data(), out_rom.size());
    *out_patched = p;
    *out_size = out_rom.size();
    return 0;
}

STORM_DREAM_API void storm_dream_free_buffer(void* ptr) {
    std::free(ptr);
}

STORM_DREAM_API void storm_dream_set_keys(StormDreamContext* ctx, uint32_t mask) {
    if (!ctx) return;
    ctx->player_keys[0] = mask;
    if (ctx->is_vmu_standalone) {
        uint8_t vm = 0;
        if (mask & STORM_KEY_UP)        vm |= storm::vmu::BtnUp;
        if (mask & STORM_KEY_DOWN)      vm |= storm::vmu::BtnDown;
        if (mask & STORM_KEY_LEFT)      vm |= storm::vmu::BtnLeft;
        if (mask & STORM_KEY_RIGHT)     vm |= storm::vmu::BtnRight;
        if (mask & STORM_KEY_A)         vm |= storm::vmu::BtnA;
        if (mask & STORM_KEY_B)         vm |= storm::vmu::BtnB;
        if (mask & STORM_KEY_VMU_MODE)  vm |= storm::vmu::BtnMode;
        if (mask & STORM_KEY_VMU_SLEEP) vm |= storm::vmu::BtnSleep;
        ctx->vmu_buttons = vm;
        ctx->vmu_core.setButtons(vm);
    }
    if (mask & STORM_KEY_POWER) storm_dream_reset(ctx);
}

STORM_DREAM_API void storm_dream_set_player_keys(StormDreamContext* ctx, int player_0_to_3, uint32_t mask) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return;
    ctx->player_keys[player_0_to_3] = mask;
}

STORM_DREAM_API void storm_dream_set_player_analog(StormDreamContext* ctx, int player_0_to_3,
                                                   int16_t stick_x, int16_t stick_y,
                                                   uint8_t l_trig, uint8_t r_trig) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return;
    ctx->stick_x[player_0_to_3] = stick_x;
    ctx->stick_y[player_0_to_3] = stick_y;
    ctx->l_trig[player_0_to_3] = l_trig;
    ctx->r_trig[player_0_to_3] = r_trig;
}

STORM_DREAM_API int storm_dream_get_vmu_lcd(const StormDreamContext* ctx, uint32_t* out_pixels, int scaled_10x) {
    if (!ctx || !out_pixels) return -1;
    if (scaled_10x) {
        ctx->vmu_core.renderLcd480x320(out_pixels);
    } else {
        ctx->vmu_core.renderLcd48x32(out_pixels);
    }
    return ctx->vmu_core.isLcdEnabled() ? 1 : 0;
}

STORM_DREAM_API void storm_dream_vmu_set_buttons(StormDreamContext* ctx, uint32_t vmu_btn_mask) {
    if (!ctx) return;
    uint8_t vm = static_cast<uint8_t>(vmu_btn_mask & 0xFFu);
    if (vmu_btn_mask & STORM_KEY_UP)        vm |= storm::vmu::BtnUp;
    if (vmu_btn_mask & STORM_KEY_DOWN)      vm |= storm::vmu::BtnDown;
    if (vmu_btn_mask & STORM_KEY_LEFT)      vm |= storm::vmu::BtnLeft;
    if (vmu_btn_mask & STORM_KEY_RIGHT)     vm |= storm::vmu::BtnRight;
    if (vmu_btn_mask & STORM_KEY_A)         vm |= storm::vmu::BtnA;
    if (vmu_btn_mask & STORM_KEY_B)         vm |= storm::vmu::BtnB;
    if (vmu_btn_mask & STORM_KEY_VMU_MODE)  vm |= storm::vmu::BtnMode;
    if (vmu_btn_mask & STORM_KEY_VMU_SLEEP) vm |= storm::vmu::BtnSleep;
    ctx->vmu_buttons = vm;
    ctx->vmu_core.setButtons(vm);
}

STORM_DREAM_API int storm_dream_vmu_sync_file(StormDreamContext* ctx, const char* vmu_path, int save_to_disk) {
    if (!ctx || !vmu_path || !vmu_path[0]) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (save_to_disk) {
        uint8_t buf[storm::vmu::StormVmuCore::kFlashSize];
        ctx->vmu_core.exportVmuFlash(buf);
        return write_file_bytes(vmu_path, buf, sizeof(buf)) ? 0 : -1;
    }
    std::vector<uint8_t> buf;
    if (!read_file_bytes(vmu_path, buf, storm::vmu::StormVmuCore::kFlashSize)) return -1;
    if (buf.size() < storm::vmu::StormVmuCore::kFlashSize) return -1;
    return ctx->vmu_core.importVmuFlash(buf.data()) ? 0 : -1;
}

STORM_DREAM_API int storm_dream_disc_swap(StormDreamContext* ctx, int disc_index) {
    if (!ctx || !ctx->rom_loaded || ctx->is_vmu_standalone) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (ctx->has_disk_cb && ctx->disk_cb.get_num_images && ctx->disk_cb.set_image_index) {
        unsigned n = ctx->disk_cb.get_num_images();
        if (n == 0) return -1;
        unsigned target = (disc_index >= 0)
            ? (static_cast<unsigned>(disc_index) % n)
            : ((ctx->disk_cb.get_image_index() + 1) % n);
        ctx->disk_cb.set_eject_state(true);
        bool ok = ctx->disk_cb.set_image_index(target);
        ctx->disk_cb.set_eject_state(false);
        ctx->rom_info.disc_index = static_cast<int>(target);
        ctx->rom_info.disc_count = static_cast<int>(n);
        return ok ? 0 : -1;
    }
    return -1;
}

STORM_DREAM_API int storm_dream_disc_get_info(const StormDreamContext* ctx, int* out_disc_idx, int* out_disc_count) {
    if (!ctx) return -1;
    if (out_disc_idx) *out_disc_idx = ctx->rom_info.disc_index;
    if (out_disc_count) *out_disc_count = ctx->rom_info.disc_count;
    return 0;
}

STORM_DREAM_API void storm_dream_insert_coin(StormDreamContext* ctx, int /*slot*/) {
    if (!ctx) return;
    ctx->coin_frames = 8;
}

STORM_DREAM_API void storm_dream_set_jvs_service(StormDreamContext* ctx, int test_pressed, int service_pressed) {
    if (!ctx) return;
    ctx->test_pressed = (test_pressed != 0);
    ctx->service_pressed = (service_pressed != 0);
}

STORM_DREAM_API int storm_dream_hikaru_validate_bios(const char* hikaru_zip_path) {
    if (!hikaru_zip_path || !hikaru_zip_path[0]) return -1;
    storm::hikaru::HikaruBootDescriptor desc{};
    return storm::hikaru::StormHikaruBridge::validateBiosZipFile(hikaru_zip_path, desc) ? 0 : -1;
}

STORM_DREAM_API int storm_dream_run_frame(StormDreamContext* ctx) {
    if (!ctx || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    auto t0 = std::chrono::steady_clock::now();

    if (ctx->is_vmu_standalone) {
        ctx->vmu_core.runFrame(10000u);
        ctx->vmu_core.renderLcd480x320(ctx->vmu_lcd_480x320.data());
        const size_t total = ctx->vmu_lcd_480x320.size();
        ctx->raw_rgba_buf.resize(total);
        for (size_t i = 0; i < total; ++i) {
            uint32_t px = ctx->vmu_lcd_480x320[i];
            uint32_t r = (px >> 16) & 0xFFu;
            uint32_t g = (px >> 8) & 0xFFu;
            uint32_t b = px & 0xFFu;
            ctx->raw_rgba_buf[i] = 0xFF000000u | (b << 16) | (g << 8) | r;
        }
        if (ctx->cfg.enable_vmu_audio) {
            constexpr size_t kFrames = 735;
            ctx->vmu_audio_scratch.resize(kFrames * 2);
            ctx->vmu_core.generateAudioSamples(ctx->vmu_audio_scratch.data(), kFrames);
            ctx->audio_dsp.push_source_frames(ctx->vmu_audio_scratch.data(), static_cast<int>(kFrames),
                                              44100.0, ctx->audio_cfg);
        }
        if (!ctx->hardcore_mode && ctx->rewind.enabled() && ctx->rewind.should_capture_frame()) {
            auto st = ctx->vmu_core.saveState();
            if (!st.empty()) {
                ctx->vmu_state_size = st.size();
                uint64_t blocks = 0;
                ctx->rewind.push_state(st.data(), st.size(), ctx->compiler.simd_active(), &blocks);
                ctx->compiler.record_rewind_blocks(blocks);
            }
        }
        auto t1 = std::chrono::steady_clock::now();
        ctx->compiler.record_frame_time_us(std::chrono::duration<double, std::micro>(t1 - t0).count());
        return 0;
    }

    if (ctx->is_hikaru_bridge) {
        ++ctx->hikaru_frame_counter;
        const NetplaySavedInputs np_saved = netplay_begin_frame_sync(ctx);
        sync_jvs_state(ctx);
        ctx->raw_rgba_buf.resize(640u * 480u);
        storm::hikaru::renderHikaruTelemetryFrame(
            ctx->hikaru_boot, ctx->jvs_mapper, ctx->hikaru_frame_counter, ctx->raw_rgba_buf.data());
        netplay_end_frame_sync(ctx, np_saved);
        if (ctx->coin_frames > 0) --ctx->coin_frames;

        constexpr size_t kFrames = 735;
        ctx->vmu_audio_scratch.assign(kFrames * 2, 0);
        if (ctx->coin_frames > 0) {
            for (size_t i = 0; i < kFrames; ++i) {
                int16_t s = ((i / 24u) % 2u == 0u) ? 900 : -900;
                ctx->vmu_audio_scratch[i * 2 + 0] = s;
                ctx->vmu_audio_scratch[i * 2 + 1] = s;
            }
        }
        ctx->audio_dsp.push_source_frames(ctx->vmu_audio_scratch.data(), static_cast<int>(kFrames),
                                          44100.0, ctx->audio_cfg);

        if (!ctx->hardcore_mode && ctx->rewind.enabled() && ctx->rewind.should_capture_frame()) {
            uint64_t fc = ctx->hikaru_frame_counter;
            uint64_t blocks = 0;
            ctx->rewind.push_state(reinterpret_cast<const uint8_t*>(&fc), sizeof(fc), ctx->compiler.simd_active(), &blocks);
            ctx->compiler.record_rewind_blocks(blocks);
        }
        auto t1 = std::chrono::steady_clock::now();
        ctx->compiler.record_frame_time_us(std::chrono::duration<double, std::micro>(t1 - t0).count());
        return 0;
    }

    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->libretro.lib.is_loaded()) return -1;
    g_active_ctx = ctx;

    const NetplaySavedInputs np_saved = netplay_begin_frame_sync(ctx);

    if (ctx->is_hikaru) {
        sync_jvs_state(ctx);
    }

    if (ctx->has_hw_render && ctx->hw_gl.is_ready()) {
        ctx->hw_gl.make_current();
        ctx->hw_gl.ensure_fbo_scaled(static_cast<uint32_t>(std::max(640, ctx->video_w)),
                                     static_cast<uint32_t>(std::max(480, ctx->video_h)),
                                     ctx->cfg.resolution_scale);
        if (ctx->hw_context_reset_pending && ctx->hw_render.context_reset) {
            ctx->hw_render.context_reset();
            ctx->hw_context_reset_pending = false;
        }
    }

    ctx->libretro.run();
    netplay_end_frame_sync(ctx, np_saved);

    if (ctx->coin_frames > 0) --ctx->coin_frames;

    if (!ctx->hardcore_mode && ctx->rewind.enabled() && ctx->rewind.should_capture_frame()) {
        size_t sz = ctx->libretro.serialize_size();
        if (sz > 0) {
            ctx->scratch_state.resize(sz);
            if (ctx->libretro.serialize(ctx->scratch_state.data(), sz)) {
                uint64_t blocks = 0;
                ctx->rewind.push_state(ctx->scratch_state.data(), sz, ctx->compiler.simd_active(), &blocks);
                ctx->compiler.record_rewind_blocks(blocks);
            }
        }
    }

    if (ctx->ra_state) {
        storm::ra_do_frame(ctx->ra_state, ctx);
    }

    auto t1 = std::chrono::steady_clock::now();
    ctx->compiler.record_frame_time_us(std::chrono::duration<double, std::micro>(t1 - t0).count());
    return 0;
}

STORM_DREAM_API void storm_dream_set_fast_forward(StormDreamContext* ctx, float mult) {
    if (!ctx) return;
    float clamped = (!std::isfinite(mult) || mult <= 0.0f) ? 16.0f : std::clamp(mult, 0.25f, 16.0f);
    ctx->fast_forward.store(clamped, std::memory_order_release);
    ctx->audio_dsp.set_fast_forward_mult(clamped);
}

STORM_DREAM_API int storm_dream_get_video_info(const StormDreamContext* ctx, int* out_w, int* out_h, float* out_fps) {
    if (!ctx) return -1;
    if (out_w) *out_w = ctx->video_w;
    if (out_h) *out_h = ctx->video_h;
    if (out_fps) *out_fps = ctx->fps;
    return 0;
}

STORM_DREAM_API int storm_dream_copy_frame(StormDreamContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !dst || ctx->raw_rgba_buf.empty() || ctx->video_w <= 0 || ctx->video_h <= 0) return -1;
    int stride = (dst_stride_px > 0) ? dst_stride_px : ctx->video_w;
    ctx->video_pp.process_frame(
        ctx->raw_rgba_buf.data(), ctx->video_w, ctx->video_h,
        ctx->cfg.color_correction_mode, 0, ctx->cfg.video_filter, false,
        dst, stride, pixel_format, ctx->compiler.simd_active());
    if (ctx->compiler.simd_active()) ctx->compiler.record_simd_frame();
    return 0;
}

STORM_DREAM_API int storm_dream_get_raw_frame_rgba(const StormDreamContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h) {
    if (!ctx || !out_ptr || ctx->raw_rgba_buf.empty()) return -1;
    *out_ptr = ctx->raw_rgba_buf.data();
    if (out_w) *out_w = ctx->video_w;
    if (out_h) *out_h = ctx->video_h;
    return 0;
}

STORM_DREAM_API int storm_dream_read_audio(StormDreamContext* ctx, int16_t* dst_interleaved, int max_frames) {
    if (!ctx || !dst_interleaved || max_frames <= 0) return 0;
    return ctx->audio_dsp.read_frames(dst_interleaved, max_frames);
}

STORM_DREAM_API void storm_dream_set_audio_buffer_level(StormDreamContext* ctx, float fill_ratio) {
    if (ctx) ctx->audio_dsp.set_external_fill_ratio(fill_ratio);
}

STORM_DREAM_API void storm_dream_set_rewind_active(StormDreamContext* ctx, int active) {
    if (ctx) ctx->audio_dsp.set_rewind_active(active != 0);
}

STORM_DREAM_API void storm_dream_flush_rewind_audio(StormDreamContext* ctx) {
    if (ctx) ctx->audio_dsp.flush_rewind_audio();
}

STORM_DREAM_API void storm_dream_set_audio_latency_ms(StormDreamContext* ctx, int latency_ms) {
    if (ctx) ctx->audio_dsp.set_audio_latency_ms(latency_ms);
}

STORM_DREAM_API void storm_dream_set_audio_stereo_panorama(StormDreamContext* ctx, int level_0_to_12) {
    if (ctx) ctx->audio_dsp.set_stereo_panorama(level_0_to_12);
}

STORM_DREAM_API int storm_dream_save_state_file(StormDreamContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (ctx->is_vmu_standalone) {
        auto st = ctx->vmu_core.saveState();
        return (!st.empty() && write_file_bytes(path, st.data(), st.size())) ? 0 : -1;
    }
    if (ctx->is_hikaru_bridge) {
        return write_file_bytes(path, &ctx->hikaru_frame_counter, sizeof(ctx->hikaru_frame_counter)) ? 0 : -1;
    }
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    size_t sz = ctx->libretro.serialize_size();
    if (sz == 0) return -1;
    std::vector<uint8_t> buf(sz);
    g_active_ctx = ctx;
    if (!ctx->libretro.serialize(buf.data(), sz)) return -1;
    return write_file_bytes(path, buf.data(), buf.size()) ? 0 : -1;
}

STORM_DREAM_API int storm_dream_load_state_file(StormDreamContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::vector<uint8_t> buf;
    if (!read_file_bytes(path, buf)) return -1;
    if (ctx->is_vmu_standalone) {
        return ctx->vmu_core.loadState(buf) ? 0 : -1;
    }
    if (ctx->is_hikaru_bridge) {
        if (buf.size() < sizeof(ctx->hikaru_frame_counter)) return -1;
        std::memcpy(&ctx->hikaru_frame_counter, buf.data(), sizeof(ctx->hikaru_frame_counter));
        storm::hikaru::renderHikaruTelemetryFrame(
            ctx->hikaru_boot, ctx->jvs_mapper, ctx->hikaru_frame_counter, ctx->raw_rgba_buf.data());
        return 0;
    }
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    g_active_ctx = ctx;
    return ctx->libretro.unserialize(buf.data(), buf.size()) ? 0 : -1;
}

STORM_DREAM_API int storm_dream_save_state_buffer(StormDreamContext* ctx, void* dst, size_t capacity, size_t* out_size) {
    if (!ctx || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (ctx->is_vmu_standalone) {
        auto st = ctx->vmu_core.saveState();
        if (out_size) *out_size = st.size();
        if (st.empty() || !dst || capacity < st.size()) return -1;
        std::memcpy(dst, st.data(), st.size());
        return 0;
    }
    if (ctx->is_hikaru_bridge) {
        const size_t sz = sizeof(ctx->hikaru_frame_counter);
        if (out_size) *out_size = sz;
        if (!dst || capacity < sz) return -1;
        std::memcpy(dst, &ctx->hikaru_frame_counter, sz);
        return 0;
    }
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    size_t sz = ctx->libretro.serialize_size();
    if (out_size) *out_size = sz;
    if (sz == 0 || !dst || capacity < sz) return -1;
    g_active_ctx = ctx;
    return ctx->libretro.serialize(dst, sz) ? 0 : -1;
}

STORM_DREAM_API int storm_dream_load_state_buffer(StormDreamContext* ctx, const void* src, size_t size) {
    if (!ctx || !src || size == 0 || !ctx->rom_loaded) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (ctx->is_vmu_standalone) {
        const auto* b = static_cast<const uint8_t*>(src);
        std::vector<uint8_t> st(b, b + size);
        return ctx->vmu_core.loadState(st) ? 0 : -1;
    }
    if (ctx->is_hikaru_bridge) {
        if (size < sizeof(ctx->hikaru_frame_counter)) return -1;
        std::memcpy(&ctx->hikaru_frame_counter, src, sizeof(ctx->hikaru_frame_counter));
        storm::hikaru::renderHikaruTelemetryFrame(
            ctx->hikaru_boot, ctx->jvs_mapper, ctx->hikaru_frame_counter, ctx->raw_rgba_buf.data());
        return 0;
    }
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    g_active_ctx = ctx;
    return ctx->libretro.unserialize(src, size) ? 0 : -1;
}

STORM_DREAM_API int storm_dream_save_sram_file(StormDreamContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    if (ctx->is_vmu_standalone) return storm_dream_vmu_sync_file(ctx, path, 1);
    if (ctx->is_hikaru_bridge) return 0;
    void* sram = ctx->libretro.get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (!sram || sz == 0) return 0;
    if (!write_file_bytes(path, sram, sz)) return -1;
    ctx->sram_dirty = false;
    return 0;
}

STORM_DREAM_API int storm_dream_load_sram_file(StormDreamContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    if (ctx->is_vmu_standalone) return storm_dream_vmu_sync_file(ctx, path, 0);
    if (ctx->is_hikaru_bridge) return 0;
    void* sram = ctx->libretro.get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (!sram || sz == 0) return 0;
    std::vector<uint8_t> buf;
    if (!read_file_bytes(path, buf)) return -1;
    std::memcpy(sram, buf.data(), std::min(sz, buf.size()));
    ctx->sram_dirty = false;
    return 0;
}

STORM_DREAM_API int storm_dream_is_sram_dirty(const StormDreamContext* ctx) {
    return (ctx && ctx->sram_dirty) ? 1 : 0;
}

STORM_DREAM_API int storm_dream_rewind_step(StormDreamContext* ctx) {
    if (!ctx || !ctx->rom_loaded) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::vector<uint8_t> st;
    if (!ctx->rewind.pop_state(st, ctx->compiler.simd_active())) return -1;
    if (ctx->is_vmu_standalone) {
        if (ctx->vmu_state_size > 0 && st.size() > ctx->vmu_state_size) {
            st.resize(ctx->vmu_state_size);
        }
        return ctx->vmu_core.loadState(st) ? 0 : -1;
    }
    if (ctx->is_hikaru_bridge) {
        if (st.size() >= sizeof(ctx->hikaru_frame_counter)) {
            std::memcpy(&ctx->hikaru_frame_counter, st.data(), sizeof(ctx->hikaru_frame_counter));
            storm::hikaru::renderHikaruTelemetryFrame(
                ctx->hikaru_boot, ctx->jvs_mapper, ctx->hikaru_frame_counter, ctx->raw_rgba_buf.data());
        }
        return 0;
    }
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    g_active_ctx = ctx;
    if (!ctx->libretro.unserialize(st.data(), st.size())) return -1;
    if (ctx->has_hw_render) ctx->hw_gl.make_current();
    ctx->libretro.run();
    return 0;
}

STORM_DREAM_API int storm_dream_rewind_available_frames(const StormDreamContext* ctx) {
    return ctx ? ctx->rewind.available_frames() : 0;
}

STORM_DREAM_API void storm_dream_cheats_clear(StormDreamContext* ctx) {
    if (!ctx) return;
    ctx->cheats.clear();
    if (!ctx->is_vmu_standalone && ctx->libretro.lib.is_loaded()) ctx->libretro.cheat_reset();
}

STORM_DREAM_API int storm_dream_cheat_add(StormDreamContext* ctx, const char* name, const char* code, int enabled) {
    if (!ctx || !code) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    ActiveCheat ch;
    ch.name = name ? name : "Cheat";
    ch.code = code;
    ch.enabled = (enabled != 0);
    ctx->cheats.push_back(std::move(ch));
    if (!ctx->is_vmu_standalone && ctx->rom_loaded && ctx->libretro.lib.is_loaded()) {
        ctx->libretro.cheat_reset();
        unsigned idx = 0;
        for (const auto& c : ctx->cheats) {
            if (!c.enabled) continue;
            size_t pos = 0;
            while (pos <= c.code.size()) {
                const size_t nl = c.code.find('\n', pos);
                std::string line = (nl == std::string::npos) ? c.code.substr(pos) : c.code.substr(pos, nl - pos);
                while (!line.empty() && (line.back() == '\r' || line.back() == ' ' || line.back() == '\t')) line.pop_back();
                size_t lead = 0;
                while (lead < line.size() && (line[lead] == ' ' || line[lead] == '\t')) ++lead;
                if (lead > 0) line.erase(0, lead);
                if (!line.empty()) ctx->libretro.cheat_set(idx++, true, line.c_str());
                if (nl == std::string::npos) break;
                pos = nl + 1;
            }
        }
    }
    return 0;
}

STORM_DREAM_API int storm_dream_read_memory(const StormDreamContext* ctx, int region, uint32_t addr, uint8_t* dst, size_t len) {
    if (!ctx || !ctx->rom_loaded || !dst || len == 0) return -1;
    if (ctx->is_vmu_standalone) {
        if (region == STORM_MEM_SAVE_RAM) {
            if (addr >= storm::vmu::StormVmuCore::kFlashSize) return -1;
            size_t n = std::min<size_t>(len, storm::vmu::StormVmuCore::kFlashSize - addr);
            std::memcpy(dst, ctx->vmu_core.flashData() + addr, n);
            return static_cast<int>(n);
        }
        for (size_t i = 0; i < len; ++i) {
            dst[i] = ctx->vmu_core.readRam(static_cast<uint16_t>((addr + i) & 0x1FFu));
        }
        return static_cast<int>(len);
    }
    if (ctx->is_hikaru_bridge) {
        if (region == STORM_MEM_CART_ROM && !ctx->hikaru_boot.mainProgramRom.empty()) {
            if (addr >= ctx->hikaru_boot.mainProgramRom.size()) return -1;
            size_t n = std::min(len, ctx->hikaru_boot.mainProgramRom.size() - addr);
            std::memcpy(dst, ctx->hikaru_boot.mainProgramRom.data() + addr, n);
            return static_cast<int>(n);
        }
        return -1;
    }
    if (region == STORM_MEM_CART_ROM) {
        if (addr >= ctx->rom_data.size()) return -1;
        size_t n = std::min(len, ctx->rom_data.size() - addr);
        std::memcpy(dst, ctx->rom_data.data() + addr, n);
        return static_cast<int>(n);
    }
    unsigned lib_id = (region == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    const uint8_t* ptr = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    if (!ptr || addr >= sz) return -1;
    size_t n = std::min(len, sz - addr);
    std::memcpy(dst, ptr + addr, n);
    return static_cast<int>(n);
}

STORM_DREAM_API int storm_dream_write_memory(StormDreamContext* ctx, int region, uint32_t addr, const uint8_t* src, size_t len) {
    if (!ctx || !ctx->rom_loaded || !src || len == 0) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    if (ctx->is_vmu_standalone) {
        if (region == STORM_MEM_SAVE_RAM) {
            if (addr >= storm::vmu::StormVmuCore::kFlashSize) return -1;
            size_t n = std::min<size_t>(len, storm::vmu::StormVmuCore::kFlashSize - addr);
            std::memcpy(const_cast<StormDreamContext*>(ctx)->vmu_core.flashDataMutable() + addr, src, n);
            return static_cast<int>(n);
        }
        for (size_t i = 0; i < len; ++i) {
            ctx->vmu_core.writeRam(static_cast<uint16_t>((addr + i) & 0x1FFu), src[i]);
        }
        return static_cast<int>(len);
    }
    if (ctx->is_hikaru_bridge) return -1;
    unsigned lib_id = (region == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    uint8_t* ptr = static_cast<uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    if (!ptr || addr >= sz) return -1;
    size_t n = std::min(len, sz - addr);
    std::memcpy(ptr + addr, src, n);
    return static_cast<int>(n);
}

STORM_DREAM_API int storm_dream_compute_ra_hash(const char* rom_path, int platform, char out_md5_33[33]) {
    if (!rom_path || !out_md5_33) return -1;
    std::vector<uint8_t> head;
    if (!read_file_bytes(rom_path, head, 16u * 1024u * 1024u)) return -1;
    return storm_dream_compute_ra_hash_buffer(head.data(), head.size(), platform, out_md5_33);
}

STORM_DREAM_API int storm_dream_compute_ra_hash_buffer(const void* data, size_t size, int /*platform*/, char out_md5_33[33]) {
    if (!data || size == 0 || !out_md5_33) return -1;
    std::memset(out_md5_33, 0, 33);
    compute_md5_hex(static_cast<const uint8_t*>(data), size, out_md5_33);
    return 0;
}

STORM_DREAM_API int storm_dream_get_loaded_ra_hash(const StormDreamContext* ctx, char out_md5_33[33]) {
    if (!ctx || !out_md5_33 || !ctx->loaded_ra_hash[0]) return -1;
    std::memcpy(out_md5_33, ctx->loaded_ra_hash, 33);
    return 0;
}

STORM_DREAM_API void storm_dream_set_upscale(StormDreamContext* ctx, int scale, int mode) {
    if (!ctx) return;
    ctx->upscale_scale = std::clamp(scale, 1, 4);
    ctx->upscale_mode = mode;
}

STORM_DREAM_API int storm_dream_get_upscaled_size(const StormDreamContext* ctx, int* out_w, int* out_h) {
    if (!ctx) return -1;
    int s = std::clamp(ctx->upscale_scale, 1, 4);
    if (out_w) *out_w = ctx->video_w * s;
    if (out_h) *out_h = ctx->video_h * s;
    return 0;
}

STORM_DREAM_API int storm_dream_copy_upscaled_frame(StormDreamContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !dst || ctx->raw_rgba_buf.empty() || ctx->video_w <= 0 || ctx->video_h <= 0) return -1;
    int s = std::clamp(ctx->upscale_scale, 1, 4);
    int out_w = ctx->video_w * s;
    int stride = (dst_stride_px > 0) ? dst_stride_px : out_w;
    ctx->pp_rgba_buf.resize(static_cast<size_t>(ctx->video_w) * static_cast<size_t>(ctx->video_h));
    ctx->video_pp.process_frame(ctx->raw_rgba_buf.data(), ctx->video_w, ctx->video_h,
                                ctx->cfg.color_correction_mode, 0, ctx->cfg.video_filter, false,
                                ctx->pp_rgba_buf.data(), ctx->video_w, STORM_PIXEL_FORMAT_RGBA8888,
                                ctx->compiler.simd_active());
    storm::upscale_rgba_frame_to(ctx->pp_rgba_buf.data(), ctx->video_w, ctx->video_h,
                                 s, ctx->upscale_mode, dst, stride, pixel_format,
                                 ctx->compiler.simd_active(), ctx->upscaled_rgba_buf);
    return 0;
}

STORM_DREAM_API void storm_dream_set_performance(StormDreamContext* ctx, int cpu_overclock_pct, int frame_skip) {
    if (!ctx) return;
    ctx->cpu_overclock_pct = ctx->hardcore_mode ? 100 : std::clamp(cpu_overclock_pct, 50, 300);
    ctx->frame_skip = std::clamp(frame_skip, 0, 8);
}

STORM_DREAM_API int storm_dream_mem_search_reset(StormDreamContext* ctx, int region, int value_size) {
    if (!ctx || !ctx->rom_loaded) return -1;
    if (ctx->is_vmu_standalone) {
        ctx->mem_search.reset(region, value_size, ctx->vmu_core.flashData(), storm::vmu::StormVmuCore::kFlashSize);
        return ctx->mem_search.count();
    }
    if (ctx->is_hikaru_bridge) return -1;
    unsigned lib_id = (region == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    const uint8_t* mem = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    if (!mem || sz == 0) return -1;
    ctx->mem_search.reset(region, value_size, mem, sz);
    return ctx->mem_search.count();
}

STORM_DREAM_API int storm_dream_mem_search_filter(StormDreamContext* ctx, int op, uint32_t target_value) {
    if (!ctx || !ctx->rom_loaded) return -1;
    if (ctx->is_vmu_standalone) {
        return ctx->mem_search.filter(op, target_value, ctx->vmu_core.flashData(), storm::vmu::StormVmuCore::kFlashSize);
    }
    if (ctx->is_hikaru_bridge) return -1;
    unsigned lib_id = (ctx->mem_search.region() == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    const uint8_t* mem = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    if (!mem || sz == 0) return -1;
    return ctx->mem_search.filter(op, target_value, mem, sz);
}

STORM_DREAM_API int storm_dream_mem_search_get_results(const StormDreamContext* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count) {
    if (!ctx || !ctx->rom_loaded) return 0;
    if (ctx->is_vmu_standalone) {
        return ctx->mem_search.get_results(out_addrs, out_vals, max_count, ctx->vmu_core.flashData(), storm::vmu::StormVmuCore::kFlashSize);
    }
    if (ctx->is_hikaru_bridge) return 0;
    unsigned lib_id = (ctx->mem_search.region() == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    const uint8_t* mem = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    return ctx->mem_search.get_results(out_addrs, out_vals, max_count, mem, sz);
}

STORM_DREAM_API void storm_dream_set_optimization_profile(StormDreamContext* ctx, int profile) {
    if (ctx) ctx->optimization_profile = std::clamp(profile, 0, 3);
}

STORM_DREAM_API int storm_dream_set_compiler_config(StormDreamContext* ctx, int enabled, int mode) {
    if (!ctx) return -1;
    int resolved = storm_dream_resolve_compiler_mode(mode);
    ctx->cfg.compiler_mode = resolved;
    ctx->compiler.configure(enabled != 0, resolved);
    return resolved;
}

STORM_DREAM_API int storm_dream_get_compiler_stats(const StormDreamContext* ctx, StormDreamCompilerStats* out_stats) {
    if (!ctx || !out_stats) return -1;
    ctx->compiler.fill_stats(out_stats, false);
    return 0;
}

STORM_DREAM_API int storm_dream_resolve_compiler_mode(int requested_mode) {
    if (requested_mode == STORM_COMPILER_AUTO) return STORM_COMPILER_BALANCED;
    return std::clamp<int>(requested_mode, STORM_COMPILER_LOW_LATENCY, STORM_COMPILER_ACCURACY);
}

STORM_DREAM_API int storm_dream_set_hardcore_mode(StormDreamContext* ctx, int enabled) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->hardcore_mode = (enabled != 0);
    if (ctx->hardcore_mode) {
        ctx->rewind.configure(false, 0, 1);
        ctx->cpu_overclock_pct = 100;
        if (ctx->rom_loaded) storm_dream_ra_reset(ctx);
    } else {
        ctx->rewind.configure(ctx->cfg.rewind_enabled != 0, ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);
    }
    return 0;
}

STORM_DREAM_API int storm_dream_get_hardcore_mode(const StormDreamContext* ctx) {
    return (ctx && ctx->hardcore_mode) ? 1 : 0;
}

STORM_DREAM_API int storm_dream_netplay_start_local(StormDreamContext* ctx, const char* game_title) {
    if (!ctx) return -1;
    return ctx->netplay.start_local_loopback("STORM DREAM", game_title ? game_title : "") ? 0 : -1;
}

STORM_DREAM_API int storm_dream_netplay_start_lan_host(StormDreamContext* ctx, const char* game_title, const char* room_name, uint16_t tcp_port) {
    if (!ctx) return -1;
    const uint16_t port = (tcp_port == 0) ? 54327 : tcp_port;
    return ctx->netplay.start_lan_host("STORM DREAM", game_title ? game_title : "", room_name ? room_name : "", port) ? 0 : -1;
}

STORM_DREAM_API int storm_dream_netplay_start_lan_client(StormDreamContext* ctx, const char* host_ip, uint16_t tcp_port) {
    if (!ctx) return -1;
    const uint16_t port = (tcp_port == 0) ? 54327 : tcp_port;
    return ctx->netplay.start_lan_client(host_ip ? host_ip : "127.0.0.1", port) ? 0 : -1;
}

STORM_DREAM_API int storm_dream_netplay_start_internet(StormDreamContext* ctx, int mode, const char* room_code, int player_slot,
                                                     const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data) {
    if (!ctx) return -1;
    storm::StormNetplayTransport::RelaySendFn fn = nullptr;
    if (relay_cb) {
        fn = [relay_cb, user_data](const std::string& code, const storm::StormMpPacket& pkt) -> bool {
            const uint8_t* ptr = pkt.payload.empty() ? nullptr : pkt.payload.data();
            const uint16_t len = static_cast<uint16_t>(std::min<size_t>(pkt.payload.size(), 60000u));
            return relay_cb(code.c_str(), pkt.frame, pkt.channel, pkt.player_slot, pkt.flags, ptr, len, user_data) != 0;
        };
    }
    return ctx->netplay.start_internet_room(mode, room_code ? room_code : "", player_slot,
                                            "STORM DREAM", game_title ? game_title : "", std::move(fn)) ? 0 : -1;
}

STORM_DREAM_API int storm_dream_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms) {
    if (!out_rooms || max_rooms <= 0) return 0;
    auto rooms = storm::StormNetplayTransport::discover_lan_rooms(timeout_ms);
    const int n = static_cast<int>(std::min<size_t>(rooms.size(), static_cast<size_t>(max_rooms)));
    for (int i = 0; i < n; ++i) {
        std::memset(&out_rooms[i], 0, sizeof(StormNetplayLanRoom));
        std::snprintf(out_rooms[i].host_ip, sizeof(out_rooms[i].host_ip), "%s", rooms[i].host_ip.c_str());
        out_rooms[i].port = rooms[i].port;
        std::snprintf(out_rooms[i].room_name, sizeof(out_rooms[i].room_name), "%s", rooms[i].room_name.c_str());
        std::snprintf(out_rooms[i].emulator, sizeof(out_rooms[i].emulator), "%s", rooms[i].emulator.c_str());
        std::snprintf(out_rooms[i].game_title, sizeof(out_rooms[i].game_title), "%s", rooms[i].game_title.c_str());
        out_rooms[i].player_count = rooms[i].player_count;
    }
    return n;
}

STORM_DREAM_API int storm_dream_netplay_push_relay_packet(StormDreamContext* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                                        uint8_t flags, const uint8_t* payload, uint16_t payload_len) {
    if (!ctx) return -1;
    storm::StormMpPacket pkt{};
    pkt.frame = frame;
    pkt.channel = channel;
    pkt.player_slot = player_slot;
    pkt.flags = flags;
    if (payload && payload_len > 0) pkt.payload.assign(payload, payload + payload_len);
    ctx->netplay.push_incoming_relay_packet(pkt);
    return 0;
}

STORM_DREAM_API int storm_dream_netplay_get_status(const StormDreamContext* ctx, StormNetplayStatus* out_status) {
    if (!ctx || !out_status) return -1;
    storm::StormMpStatus st = ctx->netplay.get_status();
    std::memset(out_status, 0, sizeof(StormNetplayStatus));
    out_status->mode = st.mode;
    out_status->active = st.active ? 1 : 0;
    out_status->connected = st.connected ? 1 : 0;
    out_status->player_slot = st.player_slot;
    out_status->player_count = st.player_count;
    out_status->ping_ms = st.ping_ms;
    out_status->tx_packets = st.tx_packets;
    out_status->rx_packets = st.rx_packets;
    std::snprintf(out_status->room_code, sizeof(out_status->room_code), "%s", st.room_code.c_str());
    std::snprintf(out_status->status_text, sizeof(out_status->status_text), "%s", st.status_text.c_str());
    return 0;
}

STORM_DREAM_API void storm_dream_netplay_stop(StormDreamContext* ctx) {
    if (!ctx) return;
    ctx->netplay.stop();
    ctx->netplay_frame_counter = 0;
    std::memset(ctx->netplay_remote_keys, 0, sizeof(ctx->netplay_remote_keys));
    std::memset(ctx->netplay_remote_stick_x, 0, sizeof(ctx->netplay_remote_stick_x));
    std::memset(ctx->netplay_remote_stick_y, 0, sizeof(ctx->netplay_remote_stick_y));
    std::memset(ctx->netplay_remote_l_trig, 0, sizeof(ctx->netplay_remote_l_trig));
    std::memset(ctx->netplay_remote_r_trig, 0, sizeof(ctx->netplay_remote_r_trig));
}

STORM_DREAM_API int storm_dream_netplay_send_input(StormDreamContext* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask) {
    if (!ctx) return -1;
    return ctx->netplay.send_input_state(frame, player_slot, pad_mask) ? 0 : -1;
}

STORM_DREAM_API int storm_dream_netplay_poll_input(StormDreamContext* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask) {
    if (!ctx) return 0;
    uint32_t f = 0;
    uint8_t s = 0;
    uint32_t m = 0;
    if (!ctx->netplay.poll_remote_input(f, s, m)) return 0;
    if (out_frame) *out_frame = f;
    if (out_player_slot) *out_player_slot = s;
    if (out_pad_mask) *out_pad_mask = m;
    return 1;
}

STORM_DREAM_API int storm_dream_netplay_set_relay_info(StormDreamContext* ctx, int player_count, int ping_ms) {
    if (!ctx) return -1;
    ctx->netplay.set_relay_player_count(player_count, ping_ms);
    return 0;
}

STORM_DREAM_API const char* storm_dream_b2_detect_simd(int* out_hw_simd) {
    bool hw = false;
    const char* name = storm::StormCompiler::detect_simd_backend(&hw);
    if (out_hw_simd) *out_hw_simd = hw ? 1 : 0;
    return name;
}

STORM_DREAM_API void storm_dream_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd) {
    storm::StormCompiler::swizzle_rgba_to_bgra(src, dst, count, use_simd != 0);
}

STORM_DREAM_API void storm_dream_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd) {
    std::vector<uint32_t> scratch;
    storm::upscale_rgba_frame_to(src, sw, sh, scale, STORM_UPSCALE_NONE, dst, dst_stride_px,
                                 STORM_PIXEL_FORMAT_RGBA8888, use_simd != 0, scratch);
}

} // extern "C"

namespace storm {

StormRaState* ra_state_from_ctx(const StormDreamContext* ctx) {
    return ctx ? ctx->ra_state : nullptr;
}

std::recursive_mutex& core_mutex_from_ctx(const StormDreamContext* ctx) {
    return const_cast<StormDreamContext*>(ctx)->core_mu;
}

bool is_hardcore_from_ctx(const StormDreamContext* ctx) {
    return ctx ? ctx->hardcore_mode : false;
}

uint32_t ra_peek_core_memory(const StormDreamContext* ctx, uint32_t address, uint8_t* buffer, uint32_t num_bytes) {
    if (!ctx || !ctx->rom_loaded || !buffer || num_bytes == 0) return 0;
    std::memset(buffer, 0, num_bytes);
    if (ctx->is_vmu_standalone) {
        const uint8_t* fl = ctx->vmu_core.flashData();
        uint32_t off = address % storm::vmu::StormVmuCore::kFlashSize;
        uint32_t n = std::min<uint32_t>(num_bytes, static_cast<uint32_t>(storm::vmu::StormVmuCore::kFlashSize - off));
        std::memcpy(buffer, fl + off, n);
        return n;
    }
    if (ctx->is_hikaru_bridge || !ctx->libretro.lib.is_loaded()) return 0;
    const uint8_t* ram = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(RETRO_MEMORY_SYSTEM_RAM));
    const size_t ram_sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    if (!ram || ram_sz == 0) return 0;
    uint32_t off = address & 0x00FFFFFFu;
    if (off >= ram_sz) return 0;
    uint32_t n = std::min<uint32_t>(num_bytes, static_cast<uint32_t>(ram_sz - off));
    std::memcpy(buffer, ram + off, n);
    return n;
}

} // namespace storm
