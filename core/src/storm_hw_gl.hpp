#ifndef STORM_HW_GL_HPP
#define STORM_HW_GL_HPP

#include <cstdint>
#include <vector>

namespace storm {

class StormHwGlHost {
public:
    StormHwGlHost() = default;
    ~StormHwGlHost() { destroy(); }

    StormHwGlHost(const StormHwGlHost&) = delete;
    StormHwGlHost& operator=(const StormHwGlHost&) = delete;

    bool init(uint32_t hw_context_type, unsigned major, unsigned minor, bool depth, bool stencil);
    bool make_current();
    void clear_current();
    bool ensure_fbo(uint32_t width, uint32_t height);
    bool ensure_fbo_scaled(uint32_t base_width, uint32_t base_height, int resolution_scale);
    uintptr_t fbo_id() const { return static_cast<uintptr_t>(fbo_); }
    unsigned gles_major() const { return gles_major_; }
    unsigned gles_minor() const { return gles_minor_; }
    void* get_proc_address(const char* sym) const;
    bool read_framebuffer_rgba(uint32_t width, uint32_t height, std::vector<uint32_t>& out_rgba, bool flip_y);
    bool is_ready() const { return ready_; }
    void destroy();

private:
    bool ready_ = false;
    bool use_depth_ = true;
    bool use_stencil_ = true;
    unsigned gles_major_ = 3;
    unsigned gles_minor_ = 0;
    uint32_t fbo_w_ = 0;
    uint32_t fbo_h_ = 0;
    uint32_t fbo_ = 0;
    uint32_t color_tex_ = 0;
    uint32_t depth_rbo_ = 0;

    std::vector<uint32_t> row_tmp_;

    struct Impl;
    Impl* impl_ = nullptr;
};

} // namespace storm

#endif // STORM_HW_GL_HPP
