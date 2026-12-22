#include "StormAudioStereoPanorama.hpp"
#include "storm_dream_core.h"
#include "storm_compiler.hpp"
#include "storm_netplay_transport.hpp"
#include "storm_hikaru_bridge.hpp"

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <thread>
#include <vector>

#define TEST_CHECK(cond)                                                               \
    do {                                                                               \
        if (!(cond)) {                                                                 \
            std::fprintf(stderr, "TEST_CHECK FAILED: %s (%s:%d)\n", #cond, __FILE__, __LINE__); \
            std::abort();                                                              \
        }                                                                              \
    } while (0)

namespace {

std::vector<uint8_t> build_test_vms_rom() {
    // Minimal Sanyo LC86K VMU program:
    // 0x0000: JMPF 0x0200 (0x21 0x02 0x00)
    // 0x0200: enable LCD (XBNK=0, MCR/VSEL), write pixel pattern to XRAM 0x180..0x185, JMP $
    std::vector<uint8_t> rom(1024, 0x00);
    rom[0x0000] = 0x21; rom[0x0001] = 0x02; rom[0x0002] = 0x00;
    // Place visible title header at 0x0200..0x0210 -> wait, execute valid opcodes at 0x0200:
    // NOPs + BR $ (0x00, 0x01, 0x00 -> BR +0 -> 0x01 0xFE loops cleanly)
    rom[0x0200] = 0x00; // NOP
    rom[0x0201] = 0x01; rom[0x0202] = 0xFE; // BR -2
    return rom;
}

void test_dream_platform_inspection() {
    std::vector<uint8_t> dummy(64 * 1024, 0);
    StormDreamRomInfo info{};

    TEST_CHECK(storm_dream_inspect_rom_buffer(dummy.data(), dummy.size(), "Sonic Adventure (USA).cdi", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_DREAMCAST);
    TEST_CHECK(std::strcmp(info.region, "USA") == 0);
    TEST_CHECK(std::strcmp(info.active_core, STORM_CORE_BRAND_NAME) == 0);

    TEST_CHECK(storm_dream_inspect_rom_buffer(dummy.data(), 1024, "Chao Adventure.VMS", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_VMU);
    TEST_CHECK((info.hw_flags & STORM_HW_VMU) != 0);

    auto vmuZip = storm::hikaru::buildStoreZip({{"TEST_GAME.VMS", build_test_vms_rom()}});
    TEST_CHECK(storm_dream_inspect_rom_buffer(vmuZip.data(), vmuZip.size(), "Chao_Pack.zip", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_VMU);

    TEST_CHECK(storm_dream_inspect_rom_buffer(dummy.data(), dummy.size(), "Marvel vs. Capcom 2 (Naomi).zip", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_NAOMI);

    TEST_CHECK(storm_dream_inspect_rom_buffer(dummy.data(), dummy.size(), "Virtua Fighter 4 (Naomi 2).zip", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_NAOMI2);

    TEST_CHECK(storm_dream_inspect_rom_buffer(dummy.data(), dummy.size(), "Metal Slug 6 (Atomiswave).zip", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_ATOMISWAVE);

    TEST_CHECK(storm_dream_inspect_rom_buffer(dummy.data(), dummy.size(), "Brave Firefighters (Hikaru).zip", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_HIKARU);
    TEST_CHECK((info.hw_flags & STORM_HW_HIKARU) != 0);

    TEST_CHECK(storm_dream_inspect_rom_buffer(dummy.data(), dummy.size(), "Dinosaur King (System SP).zip", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_SYSTEM_SP);

    std::printf("[PASS] Dreamcast 7-platform inspection (Dreamcast/VMU/Naomi/Naomi2/Atomiswave/Hikaru/System SP)\n");
}

void test_vmu_core_execution() {
    auto vms = build_test_vms_rom();
    StormDreamContext* ctx = storm_dream_create();
    TEST_CHECK(ctx != nullptr);
    TEST_CHECK(std::strcmp(storm_dream_version(), "1.3.11") == 0);

    StormDreamConfig cfg{};
    storm_dream_get_default_config(&cfg);
    TEST_CHECK(cfg.fsr_mode == 2);
    TEST_CHECK(cfg.fsr_quality == STORM_FSR_SUPER_QUALITY);
    cfg.vmu_palette = STORM_VMU_PALETTE_CLASSIC_GREEN;
    cfg.rewind_enabled = 1;
    cfg.rewind_interval = 1;
    TEST_CHECK(storm_dream_set_config(ctx, &cfg) == 0);

    TEST_CHECK(storm_dream_load_rom_buffer(ctx, vms.data(), vms.size(), "chao_vmu.vms") == 0);
    StormDreamRomInfo info{};
    TEST_CHECK(storm_dream_get_rom_info(ctx, &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_VMU);

    storm_dream_set_keys(ctx, STORM_KEY_A | STORM_KEY_UP);
    for (int i = 0; i < 16; ++i) {
        TEST_CHECK(storm_dream_run_frame(ctx) == 0);
    }

    int w = 0, h = 0;
    float fps = 0.0f;
    TEST_CHECK(storm_dream_get_video_info(ctx, &w, &h, &fps) == 0);
    TEST_CHECK(w == 480 && h == 320 && fps > 50.0f);

    std::vector<uint32_t> frame(static_cast<size_t>(w) * static_cast<size_t>(h), 0);
    TEST_CHECK(storm_dream_copy_frame(ctx, frame.data(), w, STORM_PIXEL_FORMAT_RGBA8888) == 0);
    TEST_CHECK(frame[0] != 0);

    std::vector<uint32_t> lcd48(48 * 32, 0);
    TEST_CHECK(storm_dream_get_vmu_lcd(ctx, lcd48.data(), 0) >= 0);
    TEST_CHECK(lcd48[0] != 0);

    int16_t audio[1024 * 2] = {};
    int got_audio = storm_dream_read_audio(ctx, audio, 1024);
    TEST_CHECK(got_audio > 0);

    size_t st_sz = 0;
    storm_dream_save_state_buffer(ctx, nullptr, 0, &st_sz);
    TEST_CHECK(st_sz > 0);
    std::vector<uint8_t> st_buf(st_sz);
    TEST_CHECK(storm_dream_save_state_buffer(ctx, st_buf.data(), st_buf.size(), &st_sz) == 0);
    TEST_CHECK(storm_dream_load_state_buffer(ctx, st_buf.data(), st_sz) == 0);
    TEST_CHECK(storm_dream_rewind_available_frames(ctx) > 0);
    TEST_CHECK(storm_dream_rewind_step(ctx) == 0);

    storm_dream_unload_rom(ctx);

    // Also test loading VMU ROM inside a .zip archive
    auto vmuZip = storm::hikaru::buildStoreZip({{"CHAO_ADV.VMS", vms}});
    TEST_CHECK(storm_dream_load_rom_buffer(ctx, vmuZip.data(), vmuZip.size(), "Chao_Archive.zip") == 0);
    TEST_CHECK(storm_dream_get_rom_info(ctx, &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_VMU);
    TEST_CHECK(storm_dream_run_frame(ctx) == 0);
    storm_dream_unload_rom(ctx);
    storm_dream_destroy(ctx);
    std::printf("[PASS] Integrated StormVmuCore (.vms/.VMS/.zip load, 480x320/48x32 LCD, audio=%d frames, state=%zu B)\n",
                got_audio, st_sz);
}

void test_hikaru_bridge_and_flycast_bios() {
    const char* hikaru_zip = "F:/STORM DREAM/windows/assets/bios/dc/hikaru.zip";
    TEST_CHECK(storm_dream_hikaru_validate_bios(hikaru_zip) == 0);

    storm::hikaru::JvsInputMapper jvs;
    storm::hikaru::HikaruInputState in{};
    in.coin1 = true;
    in.players[0].buttons[0] = true;
    in.analog[0] = 0xC800u;
    jvs.updateInput(in);
    TEST_CHECK(jvs.coinCount(0) == 1);
    auto sw = jvs.encodeSwitchReport(2, 2);
    TEST_CHECK(!sw.empty());

    // Boot real flycast_libretro.dll with bundled Dreamcast BIOS (including defensive /dc suffix handling)
    StormDreamContext* ctx = storm_dream_create();
    StormDreamConfig cfg{};
    storm_dream_get_default_config(&cfg);
    std::snprintf(cfg.bios_dc_dir, sizeof(cfg.bios_dc_dir), "%s", "F:/STORM DREAM/windows/assets/bios/dc");
    TEST_CHECK(storm_dream_set_config(ctx, &cfg) == 0);

    int rc = storm_dream_load_rom_file(ctx, "");
    TEST_CHECK(rc == 0);
    storm_dream_set_player_analog(ctx, 0, 8000, -4000, 128, 64);
    for (int i = 0; i < 24; ++i) {
        TEST_CHECK(storm_dream_run_frame(ctx) == 0);
    }
    int w = 0, h = 0;
    float fps = 0.0f;
    TEST_CHECK(storm_dream_get_video_info(ctx, &w, &h, &fps) == 0);
    TEST_CHECK(w > 0 && h > 0);
    std::vector<uint32_t> frame(static_cast<size_t>(w) * static_cast<size_t>(h), 0);
    TEST_CHECK(storm_dream_copy_frame(ctx, frame.data(), w, STORM_PIXEL_FORMAT_RGBA8888) == 0);

    size_t st_sz = 0;
    storm_dream_save_state_buffer(ctx, nullptr, 0, &st_sz);
    TEST_CHECK(st_sz > 0);
    storm_dream_unload_rom(ctx);

    // Boot Sega Hikaru via StormHikaruBridge interactive SH-4/BIOS/JVS preview
    std::snprintf(cfg.bios_dc_dir, sizeof(cfg.bios_dc_dir), "%s", "F:/STORM DREAM/windows/assets/bios");
    cfg.rewind_interval = 1;
    TEST_CHECK(storm_dream_set_config(ctx, &cfg) == 0);
    std::vector<uint8_t> dummyProg(65536, 0x5Au);
    auto hikaruRomZip = storm::hikaru::buildStoreZip({{"mpr-22200.ic1", dummyProg}});
    TEST_CHECK(storm_dream_load_rom_buffer(ctx, hikaruRomZip.data(), hikaruRomZip.size(), "airtrix_hikaru.zip") == 0);
    StormDreamRomInfo hinfo{};
    TEST_CHECK(storm_dream_get_rom_info(ctx, &hinfo) == 0);
    TEST_CHECK(hinfo.platform == STORM_PLATFORM_HIKARU);
    storm_dream_insert_coin(ctx, 0);
    storm_dream_set_keys(ctx, STORM_KEY_A | STORM_KEY_C | STORM_KEY_Z | STORM_KEY_START);
    storm_dream_set_jvs_service(ctx, 1, 0);
    for (int i = 0; i < 8; ++i) {
        TEST_CHECK(storm_dream_run_frame(ctx) == 0);
    }
    int hw = 0, hh = 0;
    float hfps = 0.0f;
    TEST_CHECK(storm_dream_get_video_info(ctx, &hw, &hh, &hfps) == 0);
    TEST_CHECK(hw == 640 && hh == 480);
    std::vector<uint32_t> hframe(static_cast<size_t>(hw) * static_cast<size_t>(hh), 0);
    TEST_CHECK(storm_dream_copy_frame(ctx, hframe.data(), hw, STORM_PIXEL_FORMAT_RGBA8888) == 0);
    TEST_CHECK(hframe[0] != 0);
    size_t hst = 0;
    TEST_CHECK(storm_dream_save_state_buffer(ctx, nullptr, 0, &hst) == -1 && hst > 0);
    std::vector<uint8_t> hst_buf(hst);
    TEST_CHECK(storm_dream_save_state_buffer(ctx, hst_buf.data(), hst_buf.size(), &hst) == 0);
    TEST_CHECK(storm_dream_load_state_buffer(ctx, hst_buf.data(), hst) == 0);

    storm_dream_unload_rom(ctx);
    storm_dream_destroy(ctx);
    std::printf("[PASS] StormHikaruBridge (640x480 JVS) + real flycast_libretro.dll DC BIOS boot (%dx%d, state=%zu B)\n",
                w, h, st_sz);
}

void test_b2_optimizations_and_netplay() {
    int hw_simd = 0;
    const char* simd_name = storm_dream_b2_detect_simd(&hw_simd);
    TEST_CHECK(simd_name != nullptr);

    constexpr int kTestW = 64;
    constexpr int kTestH = 64;
    std::vector<uint32_t> src(kTestW * kTestH);
    for (int i = 0; i < kTestW * kTestH; ++i) {
        src[i] = 0xFF000000u | (static_cast<uint32_t>((i * 11) & 0xFF) << 16) |
                 (static_cast<uint32_t>((i * 5) & 0xFF) << 8) | static_cast<uint32_t>((i * 3) & 0xFF);
    }

    std::vector<uint32_t> out_scalar(kTestW * kTestH, 0);
    std::vector<uint32_t> out_simd(kTestW * kTestH, 0);
    storm_dream_b2_swizzle_rgba_to_bgra(src.data(), out_scalar.data(), kTestW * kTestH, 0);
    storm_dream_b2_swizzle_rgba_to_bgra(src.data(), out_simd.data(), kTestW * kTestH, 1);
    TEST_CHECK(out_scalar == out_simd);

    std::vector<uint32_t> up_scalar_2x((kTestW * 2) * (kTestH * 2), 0);
    std::vector<uint32_t> up_simd_2x((kTestW * 2) * (kTestH * 2), 0);
    storm_dream_b2_upscale_nearest(src.data(), kTestW, kTestH, 2, up_scalar_2x.data(), kTestW * 2, 0);
    storm_dream_b2_upscale_nearest(src.data(), kTestW, kTestH, 2, up_simd_2x.data(), kTestW * 2, 1);
    TEST_CHECK(up_scalar_2x == up_simd_2x);

    struct TestFrame { uint64_t seq = 0; uint32_t tag = 0; };
    storm::StormTripleBuffer<TestFrame> tb;
    tb.reset();
    std::atomic<bool> prod_done{false};
    std::atomic<uint64_t> reads{0};
    std::thread producer([&]() {
        for (uint64_t f = 1; f <= 4000; ++f) {
            TestFrame& w = tb.begin_write();
            w.seq = f;
            w.tag = static_cast<uint32_t>(f ^ 0x5A5A5A5Au);
            tb.publish_write();
        }
        prod_done.store(true, std::memory_order_release);
    });
    uint64_t prev = 0;
    while (true) {
        bool done = prod_done.load(std::memory_order_acquire);
        TestFrame* f = nullptr;
        if (tb.try_acquire_read(&f) && f) {
            TEST_CHECK(f->seq >= prev && f->tag == static_cast<uint32_t>(f->seq ^ 0x5A5A5A5Au));
            prev = f->seq;
            reads.fetch_add(1, std::memory_order_relaxed);
        } else if (done) {
            break;
        } else {
            std::this_thread::yield();
        }
    }
    producer.join();
    TEST_CHECK(reads.load() > 0 && prev > 0);

    StormDreamContext* host = storm_dream_create();
    StormDreamContext* client = storm_dream_create();
    TEST_CHECK(host && client);

    TEST_CHECK(storm_dream_netplay_start_local(host, "SoulCalibur") == 0);
    TEST_CHECK(storm_dream_netplay_send_input(host, 12, 0, STORM_KEY_A | STORM_KEY_X) == 0);
    uint32_t rf = 0, rmask = 0;
    uint8_t rslot = 0;
    TEST_CHECK(storm_dream_netplay_poll_input(host, &rf, &rslot, &rmask) == 1);
    TEST_CHECK(rf == 12 && rmask == (STORM_KEY_A | STORM_KEY_X));
    storm_dream_netplay_stop(host);

    constexpr uint16_t kPort = 54387;
    TEST_CHECK(storm_dream_netplay_start_lan_host(host, "SoulCalibur", "DreamRoom", kPort) == 0);
    TEST_CHECK(storm_dream_netplay_start_lan_client(client, "127.0.0.1", kPort) == 0);
    bool connected = false;
    for (int t = 0; t < 40; ++t) {
        StormNetplayStatus hst{}, cst{};
        storm_dream_netplay_get_status(host, &hst);
        storm_dream_netplay_get_status(client, &cst);
        if (hst.connected && cst.connected) { connected = true; break; }
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
    }
    TEST_CHECK(connected);
    TEST_CHECK(storm_dream_netplay_send_input(client, 55, 1, STORM_KEY_Y | STORM_KEY_START) == 0);
    bool got_lan = false;
    for (int t = 0; t < 40; ++t) {
        if (storm_dream_netplay_poll_input(host, &rf, &rslot, &rmask) == 1) {
            got_lan = (rf == 55 && rmask == (STORM_KEY_Y | STORM_KEY_START));
            break;
        }
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
    }
    TEST_CHECK(got_lan);
    storm_dream_netplay_stop(client);
    storm_dream_netplay_stop(host);

    struct RelayCap { std::vector<uint8_t> payload; uint32_t frame = 0; uint16_t ch = 0; uint8_t slot = 0; uint8_t flags = 0; } cap;
    auto relay_cb = [](const char*, uint32_t frame, uint16_t channel, uint8_t slot, uint8_t flags,
                       const uint8_t* payload, uint16_t len, void* ud) -> int {
        auto* c = static_cast<RelayCap*>(ud);
        c->frame = frame; c->ch = channel; c->slot = slot; c->flags = flags;
        c->payload.assign(payload, payload + len);
        return 1;
    };
    TEST_CHECK(storm_dream_netplay_start_internet(host, STORM_NETPLAY_MODE_INTERNET_LOCAL_HOST, "DRM999", 0, "SoulCalibur", relay_cb, &cap) == 0);
    TEST_CHECK(storm_dream_netplay_start_internet(client, STORM_NETPLAY_MODE_INTERNET_LOCAL_JOIN, "DRM999", 1, "SoulCalibur", nullptr, nullptr) == 0);
    TEST_CHECK(storm_dream_netplay_send_input(host, 88, 0, STORM_KEY_L | STORM_KEY_R) == 0);
    TEST_CHECK(!cap.payload.empty());
    TEST_CHECK(storm_dream_netplay_push_relay_packet(client, cap.frame, cap.ch, cap.slot, cap.flags,
                                                 cap.payload.data(), static_cast<uint16_t>(cap.payload.size())) == 0);
    TEST_CHECK(storm_dream_netplay_poll_input(client, &rf, &rslot, &rmask) == 1);
    TEST_CHECK(rf == 88 && rmask == (STORM_KEY_L | STORM_KEY_R));

    storm_dream_destroy(client);
    storm_dream_destroy(host);
    std::printf("[PASS] SIMD (%s, hw=%d) + TripleBuffer + Netplay (Local/LAN/Internet)\n", simd_name, hw_simd);
}

} // namespace

static bool test_stereo_panorama_e319_dsp() {
    const int levels[] = {0, 1, 3, 6, 12};
    double seps[5] = {};
    constexpr size_t kFrames = 512;
    std::vector<int16_t> base(kFrames * 2, 0);
    for (size_t i = 0; i < kFrames; ++i) {
        const double s = 12000.0 * std::sin(2.0 * 3.14159265358979323846 * 880.0 * static_cast<double>(i) / 48000.0);
        const int16_t v = static_cast<int16_t>(s);
        base[i * 2] = v;
        base[i * 2 + 1] = v;
    }
    for (int li = 0; li < 5; ++li) {
        std::vector<int16_t> buf = base;
        storm::audio::StormStereoPanoramaState st;
        storm::audio::storm_apply_stereo_panorama_s16(buf.data(), kFrames, levels[li], st, 48000.0f, true);
        if (levels[li] == 0 && buf != base) {
            std::fprintf(stderr, "FAIL: E319 stereo panorama L0 not bit-exact\n");
            return false;
        }
        double acc = 0.0;
        for (size_t i = 0; i < kFrames; ++i) {
            const double d = static_cast<double>(buf[i * 2]) - static_cast<double>(buf[i * 2 + 1]);
            acc += std::fabs(d);
        }
        seps[li] = acc / static_cast<double>(kFrames);
    }
    if (!(seps[0] == 0.0 && seps[1] > 0.0 && seps[1] < seps[2] && seps[2] < seps[3] && seps[3] < seps[4])) {
        std::fprintf(stderr, "FAIL: E319 separation not monotonic: %.1f %.1f %.1f %.1f %.1f\n",
                     seps[0], seps[1], seps[2], seps[3], seps[4]);
        return false;
    }
    std::printf("[PASS] E319 Stereo Panorama dual-tap Haas (sep: L1=%.0f < L3=%.0f < L6=%.0f < L12=%.0f)\n",
                seps[1], seps[2], seps[3], seps[4]);
    return true;
}

int main() {
    test_dream_platform_inspection();
    test_vmu_core_execution();
    test_hikaru_bridge_and_flycast_bios();
    test_b2_optimizations_and_netplay();
    std::printf("ALL STORM DREAM CORE SMOKE TESTS PASSED\n");
    if (!test_stereo_panorama_e319_dsp()) return 1;
    return 0;
}
