#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <string>
#include <vector>

namespace storm::vmu {

enum class LcdPalette : uint8_t {
    ClassicGreen = 0,
    BacklitCyan = 1,
    Monochrome = 2
};

enum VmuButton : uint8_t {
    BtnUp    = 1u << 0,
    BtnDown  = 1u << 1,
    BtnLeft  = 1u << 2,
    BtnRight = 1u << 3,
    BtnA     = 1u << 4,
    BtnB     = 1u << 5,
    BtnMode  = 1u << 6,
    BtnSleep = 1u << 7
};

class StormVmuCore {
public:
    static constexpr uint32_t kFlashSize = 128u * 1024u; // 128 KB (64 KB Bank 0 + 64 KB Bank 1)
    static constexpr uint32_t kBiosSize = 64u * 1024u;   // 64 KB optional BIOS ROM
    static constexpr uint32_t kRamSize = 512u;           // Bank 0 (0x000..0x0FF) + Bank 1/SFR/XRAM (0x100..0x1FF)
    static constexpr uint32_t kXramBanks = 3u;
    static constexpr uint32_t kXramBankSize = 128u;      // 0x180..0x1FF per bank
    static constexpr uint32_t kWorkRamSize = 512u;
    static constexpr uint32_t kBlockSize = 512u;
    static constexpr uint32_t kBlockCount = kFlashSize / kBlockSize; // 256 blocks
    static constexpr uint32_t kLcdWidth = 48u;
    static constexpr uint32_t kLcdHeight = 32u;
    static constexpr uint32_t kSampleRate = 44100u;

    StormVmuCore();

    void reset(bool preserveFlash = true);

    // Loading images & BIOS
    bool loadBios(const uint8_t* data, size_t size);
    bool loadBiosFile(const std::string& path);

    // Auto-detects .vms (<=64KB), raw 128KB .bin/.vmu, 128KB+32/512 headered .vmu, and .dci
    // When preserveUpperFlash is true and loading a <=64KB .vms/.dci, Bank 1 (0x10000..0x1FFFF)
    // containing Dreamcast VMU FAT/directory/saves is preserved intact.
    bool loadImage(const uint8_t* data, size_t size, const std::string& hintExt = "", bool preserveUpperFlash = false);
    bool loadImageFile(const std::string& path);

    // Input (bitmask of VmuButton, 1 = pressed)
    void setButtons(uint8_t pressedMask);
    uint8_t buttons() const { return buttonsPressed_; }

    // Execution
    uint32_t stepInstruction();
    void stepCycles(uint32_t cycles);
    void runFrame(uint32_t cpuCycles = 10000u);

    // Audio synthesis (44.1 kHz mono int16_t from T1LC/T1LR piezo buzzer)
    size_t generateAudioSamples(int16_t* outSamples, size_t sampleCount);

    // LCD rendering (XRGB8888: 0xFFRRGGBB)
    void setLcdPalette(LcdPalette palette) { palette_ = palette; }
    LcdPalette lcdPalette() const { return palette_; }
    void renderLcd48x32(uint32_t* outPixels) const;
    void renderLcd480x320(uint32_t* outPixels) const;
    bool isLcdEnabled() const;
    uint8_t iconFlags() const;

    // Save/Load state serialization
    std::vector<uint8_t> saveState() const;
    bool loadState(const std::vector<uint8_t>& state);

    // Dreamcast .vmu bidirectional Flash block sync
    void exportVmuFlash(uint8_t* out128Kb) const;
    bool importVmuFlash(const uint8_t* in128Kb);
    bool syncBlock(uint16_t blockIndex, uint8_t* ioBlock512, bool writeToVmu);
    bool isBlockDirty(uint16_t blockIndex) const;
    void clearBlockDirty(uint16_t blockIndex);
    void clearAllDirtyBlocks();

    // Direct accessors for unit testing & inspection
    uint16_t pc() const { return pc_; }
    void setPc(uint16_t newPc) { pc_ = newPc; }
    uint8_t readRam(uint16_t addr9) const;
    void writeRam(uint16_t addr9, uint8_t val);
    uint8_t acc() const { return ram_[0x100]; }
    uint8_t psw() const { return ram_[0x101]; }
    uint8_t regB() const { return ram_[0x102]; }
    uint8_t regC() const { return ram_[0x103]; }
    uint8_t sp() const { return ram_[0x106]; }
    const uint8_t* flashData() const { return flash_.data(); }
    uint8_t* flashDataMutable() { return flash_.data(); }
    uint64_t totalCycles() const { return totalCycles_; }

private:
    uint8_t fetchByte();
    uint8_t readCodeByte(uint16_t addr) const;
    uint8_t readIndirect(uint8_t regIdx) const;
    void writeIndirect(uint8_t regIdx, uint8_t val);
    uint16_t resolveIndirectAddr(uint8_t regIdx) const;
    void push8(uint8_t val);
    uint8_t pop8();
    void push16(uint16_t val);
    uint16_t pop16();

    void updateParity();
    void setFlag(uint8_t mask, bool on);
    bool getFlag(uint8_t mask) const;

    uint8_t doAdd(uint8_t a, uint8_t b, bool withCarry);
    uint8_t doSub(uint8_t a, uint8_t b, bool withCarry);

    void tickTimers(uint32_t cycles);
    void checkInterrupts();
    bool triggerInterrupt(uint16_t vector, uint8_t priorityLevel);
    uint32_t effectiveCpuHz() const;

    std::array<uint8_t, kFlashSize> flash_{};
    std::array<uint8_t, kBiosSize> bios_{};
    bool hasBios_ = false;

    std::array<uint8_t, kRamSize> ram_{};
    std::array<uint8_t, 256> ramBank1_{};
    std::array<std::array<uint8_t, kXramBankSize>, kXramBanks> xram_{};
    std::array<uint8_t, kWorkRamSize> wram_{};
    std::array<uint8_t, kBlockCount> dirtyBlocks_{};

    uint16_t pc_ = 0;
    uint64_t totalCycles_ = 0;
    uint32_t t0PrescalerAcc_ = 0;
    uint32_t baseTimerAcc_ = 0;
    uint8_t intActiveMask_ = 0;
    bool halted_ = false;
    bool held_ = false;

    uint8_t buttonsPressed_ = 0;
    LcdPalette palette_ = LcdPalette::ClassicGreen;

    // Piezo buzzer synthesis state
    double buzzerCycleAcc_ = 0.0;
    float buzzerDcFilter_ = 0.0f;
    float buzzerPrevInput_ = 0.0f;
};

} // namespace storm::vmu
