#ifndef STORM_DREAM_CORE_H
#define STORM_DREAM_CORE_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#if defined(_WIN32)
  #if defined(STORM_DREAM_STATIC)
    #define STORM_DREAM_API
  #elif defined(STORM_DREAM_EXPORTS)
    #define STORM_DREAM_API __declspec(dllexport)
  #else
    #define STORM_DREAM_API __declspec(dllimport)
  #endif
#else
  #define STORM_DREAM_API __attribute__((visibility("default")))
#endif

#define STORM_DREAM_VERSION_STRING "1.3.13"
#define STORM_DREAM_CORE_VERSION   "1.3.13"
#define STORM_CORE_BRAND_NAME      "STORM CORE"
#define STORM_COMPILER_BRAND_NAME  "STORM COMPILER"

/* Dreamcast / VMU / NAOMI / Atomiswave / Hikaru / System SP Key bitmask */
enum {
    STORM_KEY_A          = 1u << 0,
    STORM_KEY_B          = 1u << 1,
    STORM_KEY_X          = 1u << 2,
    STORM_KEY_Y          = 1u << 3,
    STORM_KEY_START      = 1u << 4,
    STORM_KEY_RIGHT      = 1u << 5,
    STORM_KEY_LEFT       = 1u << 6,
    STORM_KEY_UP         = 1u << 7,
    STORM_KEY_DOWN       = 1u << 8,
    STORM_KEY_L          = 1u << 9,
    STORM_KEY_R          = 1u << 10,
    STORM_KEY_C          = 1u << 11, /* 6-button arcade C */
    STORM_KEY_Z          = 1u << 12, /* 6-button arcade Z */
    STORM_KEY_COIN       = 1u << 13, /* JVS / Arcade Coin */
    STORM_KEY_TEST       = 1u << 14, /* JVS / Arcade Test */
    STORM_KEY_SERVICE    = 1u << 15, /* JVS / Arcade Service */
    STORM_KEY_VMU_MODE   = 1u << 16, /* VMU Mode button */
    STORM_KEY_VMU_SLEEP  = 1u << 17, /* VMU Sleep button */
    STORM_KEY_DISC_NEXT  = 1u << 18, /* Multi-disc swap */
    STORM_KEY_POWER      = 1u << 19, /* Power / Reset */
};

/* 7 Sega Dreamcast / Arcade / VMU Platform identifiers */
enum {
    STORM_PLATFORM_NONE       = 0,
    STORM_PLATFORM_DREAMCAST  = 1, /* Sega Dreamcast */
    STORM_PLATFORM_VMU        = 2, /* Sega VMU (standalone LC86K) */
    STORM_PLATFORM_NAOMI      = 3, /* Sega Naomi */
    STORM_PLATFORM_NAOMI2     = 4, /* Sega Naomi 2 */
    STORM_PLATFORM_ATOMISWAVE = 5, /* Sammy Atomiswave */
    STORM_PLATFORM_HIKARU     = 6, /* Sega Hikaru */
    STORM_PLATFORM_SYSTEM_SP  = 7, /* Sega System SP */
};

/* VMU LCD Palettes */
enum {
    STORM_VMU_PALETTE_CLASSIC_GREEN = 0,
    STORM_VMU_PALETTE_BACKLIT_CYAN  = 1,
    STORM_VMU_PALETTE_MONOCHROME    = 2,
};

/* 5-profile STORM COMPILER execution modes */
enum {
    STORM_COMPILER_LOW_LATENCY   = 0,
    STORM_COMPILER_BALANCED      = 1,
    STORM_COMPILER_PERFORMANCE   = 2,
    STORM_COMPILER_MAXIMUM       = 3,
    STORM_COMPILER_ACCURACY      = 4,
    STORM_COMPILER_AUTO          = 5,
    STORM_COMPILER_OFF           = 0,
    STORM_COMPILER_COMPATIBILITY = 0,
    STORM_COMPILER_ULTRA         = 3,
};

/* Device Optimization Profiles */
enum {
    STORM_OPT_LITE          = 0,
    STORM_OPT_BALANCED      = 1,
    STORM_OPT_PERFORMANCE   = 2,
    STORM_OPT_HIGH_ACCURACY = 3,
};

/* Region / Broadcast timing override */
enum {
    STORM_REGION_AUTO = 0,
    STORM_REGION_NTSC = 1,
    STORM_REGION_PAL  = 2,
};

/* Pixel output formats */
enum {
    STORM_PIXEL_FORMAT_RGBA8888 = 0,
    STORM_PIXEL_FORMAT_BGRA8888 = 1,
};

/* Color correction modes */
enum {
    STORM_COLOR_CORRECTION_DISABLED        = 0,
    STORM_COLOR_CORRECTION_CORRECT_CURVES  = 1,
    STORM_COLOR_CORRECTION_MODERN_BALANCED = 2,
    STORM_COLOR_CORRECTION_MODERN_BOOST    = 3,
    STORM_COLOR_CORRECTION_REDUCE_CONTRAST = 4,
    STORM_COLOR_CORRECTION_LOW_CONTRAST    = 5,
    STORM_COLOR_CORRECTION_MODERN_ACCURATE = 6,
    STORM_COLOR_CORRECTION_GBA_AGB_AGS     = 7,
};

/* Video filter modes */
enum {
    STORM_VIDEO_FILTER_NEAREST        = 0,
    STORM_VIDEO_FILTER_BILINEAR       = 1,
    STORM_VIDEO_FILTER_LCD_GRID       = 2,
    STORM_VIDEO_FILTER_RGB_SUBPIXEL   = 3,
    STORM_VIDEO_FILTER_XBRZ_LITE      = 4,
    STORM_VIDEO_FILTER_CRT_SCANLINES  = 5,
    STORM_VIDEO_FILTER_SHARP_BILINEAR = 6,
    STORM_VIDEO_FILTER_FSR1           = 7,
    STORM_VIDEO_FILTER_FSR3           = 8,
};

/* 6-tier AMD FSR 3.1 quality presets (default SUPER_QUALITY = 80%) */
enum {
    STORM_FSR_NATIVE_AA         = 0,
    STORM_FSR_SUPER_QUALITY     = 1,
    STORM_FSR_QUALITY           = 2,
    STORM_FSR_BALANCED          = 3,
    STORM_FSR_PERFORMANCE       = 4,
    STORM_FSR_ULTRA_PERFORMANCE = 5,
};

/* Audio high-pass filter modes */
enum {
    STORM_AUDIO_HIGHPASS_OFF       = 0,
    STORM_AUDIO_HIGHPASS_ACCURATE  = 1,
    STORM_AUDIO_HIGHPASS_REMOVE_DC = 2,
};

/* Audio interpolation modes */
enum {
    STORM_AUDIO_INTERP_NEAREST = 0,
    STORM_AUDIO_INTERP_LINEAR  = 1,
    STORM_AUDIO_INTERP_HERMITE = 2,
};

/* Hardware capability flags */
enum {
    STORM_HW_BATTERY      = 1u << 0,
    STORM_HW_VMU          = 1u << 1,
    STORM_HW_ARCADE_JVS   = 1u << 2,
    STORM_HW_HIKARU       = 1u << 3,
    STORM_HW_MULTI_DISC   = 1u << 4,
    STORM_HW_VGA_BOX      = 1u << 5,
    STORM_HW_RUMBLE_PACK  = 1u << 6,
    STORM_HW_PAL_TIMING   = 1u << 7,
};

/* Memory regions */
enum {
    STORM_MEM_SYSTEM_RAM = 0, /* 16-32 MiB SH-4 Main RAM */
    STORM_MEM_SAVE_RAM   = 1, /* VMU 128 KiB Flash / Arcade NVRAM */
    STORM_MEM_CART_ROM   = 2, /* Loaded image / ROM */
    STORM_MEM_SYSTEM_BUS = 3, /* Mapped bus */
};

/* Resolution upscale algorithms */
enum {
    STORM_UPSCALE_NONE      = 0,
    STORM_UPSCALE_XBRZ      = 1,
    STORM_UPSCALE_SCALE_EPX = 2,
    STORM_UPSCALE_MMPX      = 3,
    STORM_UPSCALE_LCD_HD    = 4,
    STORM_UPSCALE_CRT_HD    = 5,
};

/* RAM Cheat Finder comparison operators */
enum {
    STORM_SEARCH_EQ        = 0,
    STORM_SEARCH_NEQ       = 1,
    STORM_SEARCH_GT        = 2,
    STORM_SEARCH_LT        = 3,
    STORM_SEARCH_CHANGED   = 4,
    STORM_SEARCH_UNCHANGED = 5,
    STORM_SEARCH_INCREASED = 6,
    STORM_SEARCH_DECREASED = 7,
};

typedef struct StormDreamContext StormDreamContext;

typedef struct StormDreamRomInfo {
    int      platform;
    char     title[64];
    char     game_code[16];
    char     maker[8];
    char     region[16];
    uint32_t crc32;
    char     md5[33];
    uint32_t rom_size;
    uint32_t hw_flags;
    int      disc_index;
    int      disc_count;
    int      vmu_attached;
    char     active_core[16];
} StormDreamRomInfo;

typedef struct StormDreamAudioConfig {
    int   highpass_mode;
    int   interp_mode;
    float channel_volumes[6];
    float master_volume;
    int   dynamic_rate_control;
    float drc_max_skew;
    int   target_sample_rate;
} StormDreamAudioConfig;

typedef struct StormDreamConfig {
    int      compiler_mode;
    int      region_mode;
    int      resolution_scale;       /* 1..4 */
    int      widescreen_hack;        /* 0 or 1 */
    int      per_pixel_alpha;        /* 0 or 1 (OIT) */
    int      cable_type;             /* 0=VGA, 1=RGB, 2=TV */
    int      vmu_palette;            /* STORM_VMU_PALETTE_* */
    int      enable_vmu_audio;       /* 0 or 1 */
    int      fsr_mode;               /* 0=Off, 1=FSR1, 2=FSR3.1 */
    int      fsr_quality;            /* STORM_FSR_* (default 1 = Super Quality 80%) */
    char     bios_dc_dir[512];       /* Directory containing dc_boot.bin, naomi.zip, hikaru.zip, etc. */
    char     vmu_bios_path[512];     /* Optional vmu_bios.bin */
    int      color_correction_mode;
    int      video_filter;
    int      audio_highpass_mode;
    int      audio_interp_mode;
    float    channel_volumes[6];
    float    master_volume;
    int      run_ahead_frames;
    int      rewind_enabled;
    int      rewind_buffer_mb;
    int      rewind_interval;
    int      dynamic_rate_control;
    float    drc_max_skew;
    int      optimization_profile;
} StormDreamConfig;

typedef struct StormDreamCompilerStats {
    int      enabled;
    int      mode;
    int      idle_opt_active;
    int      simd_enabled;
    uint64_t fastmem_hits;
    uint64_t fastmem_misses;
    uint64_t simd_frames_processed;
    uint64_t simd_rewind_blocks_scanned;
    uint64_t zero_copy_frames;
    double   avg_frame_time_us;
    char     compiler_name[32];
    char     core_name[32];
    char     simd_backend[32];
} StormDreamCompilerStats;

/* Lifecycle */
STORM_DREAM_API const char* storm_dream_version(void);
STORM_DREAM_API StormDreamContext* storm_dream_create(void);
STORM_DREAM_API void storm_dream_destroy(StormDreamContext* ctx);
STORM_DREAM_API void storm_dream_reset(StormDreamContext* ctx);

/* Configuration */
STORM_DREAM_API void storm_dream_get_default_config(StormDreamConfig* out_cfg);
STORM_DREAM_API int storm_dream_set_config(StormDreamContext* ctx, const StormDreamConfig* cfg);
STORM_DREAM_API int storm_dream_set_audio_config(StormDreamContext* ctx, const StormDreamAudioConfig* cfg);

/* ROM loading & inspection */
STORM_DREAM_API int storm_dream_load_rom_file(StormDreamContext* ctx, const char* rom_path);
STORM_DREAM_API int storm_dream_load_rom_buffer(StormDreamContext* ctx, const void* data, size_t size, const char* virtual_name);
STORM_DREAM_API void storm_dream_unload_rom(StormDreamContext* ctx);
STORM_DREAM_API int storm_dream_inspect_rom_file(const char* rom_path, StormDreamRomInfo* out_info);
STORM_DREAM_API int storm_dream_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, StormDreamRomInfo* out_info);
STORM_DREAM_API int storm_dream_get_rom_info(const StormDreamContext* ctx, StormDreamRomInfo* out_info);

/* IPS/UPS/BPS soft patching */
STORM_DREAM_API int storm_dream_apply_patch_file(StormDreamContext* ctx, const char* patch_path);
STORM_DREAM_API int storm_dream_apply_patch_buffer(const void* rom_data, size_t rom_size,
                                                 const void* patch_data, size_t patch_size,
                                                 uint8_t** out_patched, size_t* out_size);
STORM_DREAM_API void storm_dream_free_buffer(void* ptr);

/* Execution & Peripherals */
STORM_DREAM_API void storm_dream_set_keys(StormDreamContext* ctx, uint32_t mask);
STORM_DREAM_API void storm_dream_set_player_keys(StormDreamContext* ctx, int player_0_to_3, uint32_t mask);
STORM_DREAM_API void storm_dream_set_player_analog(StormDreamContext* ctx, int player_0_to_3,
                                                   int16_t stick_x, int16_t stick_y,
                                                   uint8_t l_trig, uint8_t r_trig);
STORM_DREAM_API int storm_dream_get_vmu_lcd(const StormDreamContext* ctx, uint32_t* out_pixels, int scaled_10x);
STORM_DREAM_API void storm_dream_vmu_set_buttons(StormDreamContext* ctx, uint32_t vmu_btn_mask);
STORM_DREAM_API int storm_dream_vmu_sync_file(StormDreamContext* ctx, const char* vmu_path, int save_to_disk);
STORM_DREAM_API int storm_dream_disc_swap(StormDreamContext* ctx, int disc_index);
STORM_DREAM_API int storm_dream_disc_get_info(const StormDreamContext* ctx, int* out_disc_idx, int* out_disc_count);
STORM_DREAM_API void storm_dream_insert_coin(StormDreamContext* ctx, int slot);
STORM_DREAM_API void storm_dream_set_jvs_service(StormDreamContext* ctx, int test_pressed, int service_pressed);
STORM_DREAM_API int storm_dream_hikaru_validate_bios(const char* hikaru_zip_path);
STORM_DREAM_API int storm_dream_run_frame(StormDreamContext* ctx);
STORM_DREAM_API void storm_dream_set_fast_forward(StormDreamContext* ctx, float mult);

/* Video */
STORM_DREAM_API int storm_dream_get_video_info(const StormDreamContext* ctx, int* out_w, int* out_h, float* out_fps);
STORM_DREAM_API int storm_dream_copy_frame(StormDreamContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format);
STORM_DREAM_API int storm_dream_get_raw_frame_rgba(const StormDreamContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h);

/* Audio */
STORM_DREAM_API int storm_dream_read_audio(StormDreamContext* ctx, int16_t* dst_interleaved, int max_frames);
STORM_DREAM_API void storm_dream_set_audio_buffer_level(StormDreamContext* ctx, float fill_ratio);
STORM_DREAM_API void storm_dream_set_rewind_active(StormDreamContext* ctx, int active);
STORM_DREAM_API void storm_dream_flush_rewind_audio(StormDreamContext* ctx);
STORM_DREAM_API void storm_dream_set_audio_latency_ms(StormDreamContext* ctx, int latency_ms);
STORM_DREAM_API void storm_dream_set_audio_stereo_panorama(StormDreamContext* ctx, int level_0_to_12);

/* Savestates & SRAM */
STORM_DREAM_API int storm_dream_save_state_file(StormDreamContext* ctx, const char* path);
STORM_DREAM_API int storm_dream_load_state_file(StormDreamContext* ctx, const char* path);
STORM_DREAM_API int storm_dream_save_state_buffer(StormDreamContext* ctx, void* dst, size_t capacity, size_t* out_size);
STORM_DREAM_API int storm_dream_load_state_buffer(StormDreamContext* ctx, const void* src, size_t size);
STORM_DREAM_API int storm_dream_save_sram_file(StormDreamContext* ctx, const char* path);
STORM_DREAM_API int storm_dream_load_sram_file(StormDreamContext* ctx, const char* path);
STORM_DREAM_API int storm_dream_is_sram_dirty(const StormDreamContext* ctx);

/* Rewind */
STORM_DREAM_API int storm_dream_rewind_step(StormDreamContext* ctx);
STORM_DREAM_API int storm_dream_rewind_available_frames(const StormDreamContext* ctx);

/* Cheats */
STORM_DREAM_API void storm_dream_cheats_clear(StormDreamContext* ctx);
STORM_DREAM_API int storm_dream_cheat_add(StormDreamContext* ctx, const char* name, const char* code, int enabled);

/* Memory & Upscaling & Compiler */
STORM_DREAM_API int storm_dream_read_memory(const StormDreamContext* ctx, int region, uint32_t addr, uint8_t* dst, size_t len);
STORM_DREAM_API int storm_dream_write_memory(StormDreamContext* ctx, int region, uint32_t addr, const uint8_t* src, size_t len);
STORM_DREAM_API int storm_dream_compute_ra_hash(const char* rom_path, int platform, char out_md5_33[33]);
STORM_DREAM_API int storm_dream_compute_ra_hash_buffer(const void* data, size_t size, int platform, char out_md5_33[33]);
STORM_DREAM_API int storm_dream_get_loaded_ra_hash(const StormDreamContext* ctx, char out_md5_33[33]);

STORM_DREAM_API void storm_dream_set_upscale(StormDreamContext* ctx, int scale, int mode);
STORM_DREAM_API int storm_dream_get_upscaled_size(const StormDreamContext* ctx, int* out_w, int* out_h);
STORM_DREAM_API int storm_dream_copy_upscaled_frame(StormDreamContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format);
STORM_DREAM_API void storm_dream_set_performance(StormDreamContext* ctx, int cpu_overclock_pct, int frame_skip);

STORM_DREAM_API int storm_dream_mem_search_reset(StormDreamContext* ctx, int region, int value_size);
STORM_DREAM_API int storm_dream_mem_search_filter(StormDreamContext* ctx, int op, uint32_t target_value);
STORM_DREAM_API int storm_dream_mem_search_get_results(const StormDreamContext* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count);

STORM_DREAM_API void storm_dream_set_optimization_profile(StormDreamContext* ctx, int profile);
STORM_DREAM_API int storm_dream_set_compiler_config(StormDreamContext* ctx, int enabled, int mode);
STORM_DREAM_API int storm_dream_get_compiler_stats(const StormDreamContext* ctx, StormDreamCompilerStats* out_stats);
STORM_DREAM_API int storm_dream_resolve_compiler_mode(int requested_mode);

/* RetroAchievements Runtime */
enum {
    STORM_ERR_HARDCORE_BLOCKED = -10,
};

enum {
    STORM_RA_EVENT_NONE              = 0,
    STORM_RA_EVENT_ACH_TRIGGERED     = 1,
    STORM_RA_EVENT_ACH_PRIMED        = 2,
    STORM_RA_EVENT_ACH_UNPRIMED      = 3,
    STORM_RA_EVENT_ACH_MEASURED      = 4,
    STORM_RA_EVENT_ACH_RESET         = 5,
    STORM_RA_EVENT_LBOARD_STARTED    = 6,
    STORM_RA_EVENT_LBOARD_UPDATED    = 7,
    STORM_RA_EVENT_LBOARD_CANCELED   = 8,
    STORM_RA_EVENT_LBOARD_TRIGGERED  = 9,
};

typedef struct StormDreamRaEvent {
    int32_t  type;
    uint32_t id;
    int32_t  value;
    int32_t  target;
    char     formatted[64];
} StormDreamRaEvent;

STORM_DREAM_API int storm_dream_set_hardcore_mode(StormDreamContext* ctx, int enabled);
STORM_DREAM_API int storm_dream_get_hardcore_mode(const StormDreamContext* ctx);
STORM_DREAM_API void storm_dream_ra_reset(StormDreamContext* ctx);
STORM_DREAM_API void storm_dream_ra_clear_all(StormDreamContext* ctx);
STORM_DREAM_API int storm_dream_ra_activate_achievement(StormDreamContext* ctx, uint32_t id, const char* memaddr);
STORM_DREAM_API void storm_dream_ra_deactivate_achievement(StormDreamContext* ctx, uint32_t id);
STORM_DREAM_API int storm_dream_ra_activate_leaderboard(StormDreamContext* ctx, uint32_t id, const char* memaddr, const char* format);
STORM_DREAM_API void storm_dream_ra_deactivate_leaderboard(StormDreamContext* ctx, uint32_t id);
STORM_DREAM_API int storm_dream_ra_activate_rich_presence(StormDreamContext* ctx, const char* script);
STORM_DREAM_API int storm_dream_ra_poll_event(StormDreamContext* ctx, StormDreamRaEvent* out_event);
STORM_DREAM_API int storm_dream_ra_get_rich_presence(StormDreamContext* ctx, char* out_buf, int buf_size);
STORM_DREAM_API int storm_dream_ra_get_achievement_measured(const StormDreamContext* ctx, uint32_t id, uint32_t* out_val, uint32_t* out_target);
STORM_DREAM_API int storm_dream_ra_get_achievement_state(const StormDreamContext* ctx, uint32_t id);
STORM_DREAM_API int storm_dream_ra_serialize_progress(const StormDreamContext* ctx, uint8_t* dst, int capacity);
STORM_DREAM_API int storm_dream_ra_deserialize_progress(StormDreamContext* ctx, const uint8_t* src, int size);

STORM_DREAM_API int storm_dream_ra_build_login_request(const char* user, const char* password, const char* token,
                                                     char* out_url, int url_cap, char* out_post, int post_cap);
STORM_DREAM_API int storm_dream_ra_build_start_session_request(const char* username, const char* api_token, uint32_t game_id,
                                                             const char* game_hash, int hardcore,
                                                             char* out_url, int url_cap, char* out_post, int post_cap);
STORM_DREAM_API int storm_dream_ra_build_award_request(const char* user, const char* token, uint32_t ach_id, int hardcore, const char* game_hash,
                                                     char* out_url, int url_cap, char* out_post, int post_cap);
STORM_DREAM_API int storm_dream_ra_build_lboard_request(const char* user, const char* token, uint32_t lboard_id, int32_t score, const char* game_hash,
                                                      char* out_url, int url_cap, char* out_post, int post_cap);
STORM_DREAM_API int storm_dream_ra_build_ping_request(const char* username, const char* api_token, uint32_t game_id,
                                                    const char* rich_presence, const char* game_hash, int hardcore,
                                                    char* out_url, int url_cap, char* out_post, int post_cap);

/* Netplay & SIMD */
enum {
    STORM_NETPLAY_MODE_NONE                = 0,
    STORM_NETPLAY_MODE_LOCAL_SAME_DEVICE   = 1,
    STORM_NETPLAY_MODE_LAN_HOST            = 2,
    STORM_NETPLAY_MODE_LAN_CLIENT          = 3,
    STORM_NETPLAY_MODE_INTERNET_HOST       = 4,
    STORM_NETPLAY_MODE_INTERNET_CLIENT     = 5,
    STORM_NETPLAY_MODE_INTERNET_LOCAL_HOST = 6,
    STORM_NETPLAY_MODE_INTERNET_LOCAL_JOIN = 7,
};

typedef struct StormNetplayStatus {
    int      mode;
    int      active;
    int      connected;
    int      player_slot;
    int      player_count;
    int      ping_ms;
    uint64_t tx_packets;
    uint64_t rx_packets;
    char     room_code[16];
    char     status_text[128];
} StormNetplayStatus;

typedef struct StormNetplayLanRoom {
    char     host_ip[64];
    uint16_t port;
    char     room_name[64];
    char     emulator[32];
    char     game_title[64];
    int      player_count;
} StormNetplayLanRoom;

typedef int (*StormNetplayRelaySendCallback)(const char* room_code, uint32_t frame, uint16_t channel,
                                             uint8_t player_slot, uint8_t flags,
                                             const uint8_t* payload, uint16_t payload_len, void* user_data);

STORM_DREAM_API int storm_dream_netplay_start_local(StormDreamContext* ctx, const char* game_title);
STORM_DREAM_API int storm_dream_netplay_start_lan_host(StormDreamContext* ctx, const char* game_title, const char* room_name, uint16_t tcp_port);
STORM_DREAM_API int storm_dream_netplay_start_lan_client(StormDreamContext* ctx, const char* host_ip, uint16_t tcp_port);
STORM_DREAM_API int storm_dream_netplay_start_internet(StormDreamContext* ctx, int mode, const char* room_code, int player_slot,
                                                     const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data);
STORM_DREAM_API int storm_dream_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms);
STORM_DREAM_API int storm_dream_netplay_push_relay_packet(StormDreamContext* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                                        uint8_t flags, const uint8_t* payload, uint16_t payload_len);
STORM_DREAM_API int storm_dream_netplay_get_status(const StormDreamContext* ctx, StormNetplayStatus* out_status);
STORM_DREAM_API void storm_dream_netplay_stop(StormDreamContext* ctx);
STORM_DREAM_API int storm_dream_netplay_send_input(StormDreamContext* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask);
STORM_DREAM_API int storm_dream_netplay_poll_input(StormDreamContext* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask);
STORM_DREAM_API int storm_dream_netplay_set_relay_info(StormDreamContext* ctx, int player_count, int ping_ms);

STORM_DREAM_API const char* storm_dream_b2_detect_simd(int* out_hw_simd);
STORM_DREAM_API void storm_dream_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd);
STORM_DREAM_API void storm_dream_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd);

#ifdef __cplusplus
}
#endif

#endif /* STORM_DREAM_CORE_H */
