#include "storm_vmu_core.hpp"

#include <algorithm>
#include <cctype>
#include <cmath>
#include <cstring>
#include <fstream>

namespace storm::vmu {

namespace {

constexpr uint16_t kSfrAcc    = 0x100;
constexpr uint16_t kSfrPsw    = 0x101;
constexpr uint16_t kSfrB      = 0x102;
constexpr uint16_t kSfrC      = 0x103;
constexpr uint16_t kSfrTrl    = 0x104;
constexpr uint16_t kSfrTrh    = 0x105;
constexpr uint16_t kSfrSp     = 0x106;
constexpr uint16_t kSfrPcon   = 0x107;
constexpr uint16_t kSfrIe     = 0x108;
constexpr uint16_t kSfrIp     = 0x109;
constexpr uint16_t kSfrExt    = 0x10D;
constexpr uint16_t kSfrOcr    = 0x10E;

constexpr uint16_t kSfrT0Con  = 0x110;
constexpr uint16_t kSfrT0Prr  = 0x111;
constexpr uint16_t kSfrT0L    = 0x112;
constexpr uint16_t kSfrT0Lr   = 0x113;
constexpr uint16_t kSfrT0H    = 0x114;
constexpr uint16_t kSfrT0Hr   = 0x115;

constexpr uint16_t kSfrT1Con  = 0x118;
constexpr uint16_t kSfrT1L    = 0x11A;
constexpr uint16_t kSfrT1Lr   = 0x11B;
constexpr uint16_t kSfrT1H    = 0x11C;
constexpr uint16_t kSfrT1Hr   = 0x11D;
constexpr uint16_t kSfrT1Lc   = 0x11E;
constexpr uint16_t kSfrT1Hc   = 0x11F;

constexpr uint16_t kSfrMcr    = 0x120;
constexpr uint16_t kSfrStad   = 0x122;
constexpr uint16_t kSfrCnr    = 0x123;
constexpr uint16_t kSfrTdr    = 0x124;
constexpr uint16_t kSfrXbnk   = 0x125;
constexpr uint16_t kSfrVccr   = 0x127;

constexpr uint16_t kSfrP1     = 0x144;
constexpr uint16_t kSfrP1Ddr  = 0x145;
constexpr uint16_t kSfrP1Fcr  = 0x146;

constexpr uint16_t kSfrP3     = 0x14C;
constexpr uint16_t kSfrP3Ddr  = 0x14D;
constexpr uint16_t kSfrP3Int  = 0x14E;

constexpr uint16_t kSfrFpr    = 0x154;
constexpr uint16_t kSfrP7     = 0x15C;

constexpr uint16_t kSfrI01Cr  = 0x160;
constexpr uint16_t kSfrI23Cr  = 0x161;
constexpr uint16_t kSfrIsl    = 0x162;
constexpr uint16_t kSfrVsel   = 0x163;
constexpr uint16_t kSfrVrmad1 = 0x164;
constexpr uint16_t kSfrVrmad2 = 0x165;
constexpr uint16_t kSfrVtrbf  = 0x166;
constexpr uint16_t kSfrBtcr   = 0x17F;

constexpr uint8_t kFlagCy     = 0x80;
constexpr uint8_t kFlagAc     = 0x40;
constexpr uint8_t kFlagOV     = 0x04;
constexpr uint8_t kFlagRamBk0 = 0x02;
constexpr uint8_t kFlagParity = 0x01;

constexpr uint32_t kStateMagic = 0x554D5653u; // 'SVMU'
constexpr uint32_t kStateVersion = 1u;

uint32_t fnv1a32(const uint8_t* data, size_t len) {
    uint32_t h = 2166136261u;
    for (size_t i = 0; i < len; ++i) {
        h ^= data[i];
        h *= 16777619u;
    }
    return h;
}

void writeU32(std::vector<uint8_t>& buf, uint32_t v) {
    buf.push_back(static_cast<uint8_t>(v & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 8) & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 16) & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 24) & 0xFFu));
}

void writeU64(std::vector<uint8_t>& buf, uint64_t v) {
    writeU32(buf, static_cast<uint32_t>(v & 0xFFFFFFFFu));
    writeU32(buf, static_cast<uint32_t>((v >> 32) & 0xFFFFFFFFu));
}

uint32_t readU32(const uint8_t* p) {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}

uint64_t readU64(const uint8_t* p) {
    return static_cast<uint64_t>(readU32(p)) |
           (static_cast<uint64_t>(readU32(p + 4)) << 32);
}

std::string toLower(std::string s) {
    for (char& ch : s) {
        ch = static_cast<char>(std::tolower(static_cast<unsigned char>(ch)));
    }
    return s;
}

std::pair<uint32_t, uint32_t> paletteColors(LcdPalette p) {
    switch (p) {
    case LcdPalette::BacklitCyan:
        return {0xFFB8E6EEu, 0xFF0B2838u};
    case LcdPalette::Monochrome:
        return {0xFFE8ECE8u, 0xFF141814u};
    case LcdPalette::ClassicGreen:
    default:
        return {0xFF9DB588u, 0xFF1E2F1Au};
    }
}

} // namespace

StormVmuCore::StormVmuCore() {
    flash_.fill(0x00);
    bios_.fill(0x00);
    reset(false);
}

void StormVmuCore::reset(bool preserveFlash) {
    if (!preserveFlash) {
        flash_.fill(0x00);
        dirtyBlocks_.fill(0);
    }
    ram_.fill(0x00);
    ramBank1_.fill(0x00);
    for (auto& bank : xram_) {
        bank.fill(0x00);
    }
    wram_.fill(0x00);

    pc_ = 0x0000;
    totalCycles_ = 0;
    t0PrescalerAcc_ = 0;
    baseTimerAcc_ = 0;
    intActiveMask_ = 0;
    halted_ = false;
    held_ = false;
    buzzerCycleAcc_ = 0.0;
    buzzerDcFilter_ = 0.0f;
    buzzerPrevInput_ = 0.0f;

    // Default SFR state matching VMU boot defaults
    ram_[kSfrSp] = 0x7F;
    ram_[kSfrExt] = hasBios_ ? 0x00 : 0x01;
    ram_[kSfrOcr] = 0x81;
    ram_[kSfrVccr] = hasBios_ ? 0x00 : 0x80;
    ram_[kSfrMcr] = 0x08;
    ram_[kSfrCnr] = 0x05;
    ram_[kSfrTdr] = 0x20;
    ram_[kSfrP3] = 0xFF;
}

bool StormVmuCore::loadBios(const uint8_t* data, size_t size) {
    if (!data || size == 0 || size > kBiosSize) {
        return false;
    }
    bios_.fill(0x00);
    std::memcpy(bios_.data(), data, size);
    hasBios_ = true;
    reset(true);
    return true;
}

bool StormVmuCore::loadBiosFile(const std::string& path) {
    std::ifstream ifs(path, std::ios::binary | std::ios::ate);
    if (!ifs.is_open()) {
        return false;
    }
    const auto sz = static_cast<size_t>(ifs.tellg());
    if (sz == 0 || sz > kBiosSize) {
        return false;
    }
    ifs.seekg(0, std::ios::beg);
    std::vector<uint8_t> buf(sz);
    if (!ifs.read(reinterpret_cast<char*>(buf.data()), static_cast<std::streamsize>(sz))) {
        return false;
    }
    return loadBios(buf.data(), buf.size());
}

bool StormVmuCore::loadImage(const uint8_t* data, size_t size, const std::string& hintExt, bool preserveUpperFlash) {
    if (!data || size == 0) {
        return false;
    }
    const std::string ext = toLower(hintExt);

    // 1. DCI format: 32-byte Dreamcast header + 32-bit word byte-swapped payload
    const bool isDci = (ext == ".dci" || ext == "dci") ||
                       (size > 32 && size <= kFlashSize + 32 && ((size - 32) % kBlockSize == 0) &&
                        ext != ".vmu" && ext != "vmu" && size != kFlashSize + 32);
    if (isDci && size > 32) {
        const size_t payloadLen = std::min<size_t>(size - 32, kFlashSize);
        if (preserveUpperFlash && payloadLen <= kBiosSize) {
            std::fill(flash_.begin(), flash_.begin() + kBiosSize, 0x00);
        } else {
            flash_.fill(0x00);
        }
        dirtyBlocks_.fill(0);
        const uint8_t* payload = data + 32;
        for (size_t i = 0; i + 3 < payloadLen; i += 4) {
            flash_[i + 0] = payload[i + 3];
            flash_[i + 1] = payload[i + 2];
            flash_[i + 2] = payload[i + 1];
            flash_[i + 3] = payload[i + 0];
        }
        for (size_t i = (payloadLen & ~size_t(3)); i < payloadLen; ++i) {
            flash_[i] = payload[i];
        }
        reset(true);
        ram_[kSfrExt] = 0x01;
        ram_[kSfrVccr] = 0x80;
        return true;
    }

    // 2. Exact 128 KB Flash image (.bin / .vmu)
    if (size == kFlashSize) {
        dirtyBlocks_.fill(0);
        std::memcpy(flash_.data(), data, kFlashSize);
        reset(true);
        ram_[kSfrExt] = hasBios_ ? 0x00 : 0x01;
        ram_[kSfrVccr] = hasBios_ ? 0x00 : 0x80;
        return true;
    }

    // 3. Headered .vmu image with 32-byte or 512-byte header
    if (size == kFlashSize + 32u) {
        dirtyBlocks_.fill(0);
        std::memcpy(flash_.data(), data + 32u, kFlashSize);
        reset(true);
        ram_[kSfrExt] = hasBios_ ? 0x00 : 0x01;
        ram_[kSfrVccr] = hasBios_ ? 0x00 : 0x80;
        return true;
    }
    if (size == kFlashSize + 512u) {
        dirtyBlocks_.fill(0);
        std::memcpy(flash_.data(), data + 512u, kFlashSize);
        reset(true);
        ram_[kSfrExt] = hasBios_ ? 0x00 : 0x01;
        ram_[kSfrVccr] = hasBios_ ? 0x00 : 0x80;
        return true;
    }

    // 4. Raw .vms executable (<= 64 KB) loaded into Flash Bank 0
    if (size <= kBiosSize) {
        if (preserveUpperFlash) {
            std::fill(flash_.begin(), flash_.begin() + kBiosSize, 0x00);
        } else {
            flash_.fill(0x00);
        }
        dirtyBlocks_.fill(0);
        std::memcpy(flash_.data(), data, size);
        reset(true);
        ram_[kSfrExt] = 0x01; // User Flash Bank 0
        ram_[kSfrVccr] = 0x80; // Enable LCD
        return true;
    }

    return false;
}

bool StormVmuCore::loadImageFile(const std::string& path) {
    std::ifstream ifs(path, std::ios::binary | std::ios::ate);
    if (!ifs.is_open()) {
        return false;
    }
    const auto sz = static_cast<size_t>(ifs.tellg());
    if (sz == 0 || sz > kFlashSize + 4096u) {
        return false;
    }
    ifs.seekg(0, std::ios::beg);
    std::vector<uint8_t> buf(sz);
    if (!ifs.read(reinterpret_cast<char*>(buf.data()), static_cast<std::streamsize>(sz))) {
        return false;
    }
    std::string ext;
    const size_t dot = path.find_last_of('.');
    if (dot != std::string::npos) {
        ext = path.substr(dot);
    }
    return loadImage(buf.data(), buf.size(), ext);
}

void StormVmuCore::setButtons(uint8_t pressedMask) {
    const uint8_t prev = buttonsPressed_;
    buttonsPressed_ = pressedMask;
    // Trigger P3 interrupt if newly pressed and P3INT enabled
    if ((pressedMask & ~prev) != 0 && (ram_[kSfrP3Int] & 0x01) != 0) {
        ram_[kSfrP3Int] |= 0x02;
        halted_ = false;
        held_ = false;
    }
}

uint8_t StormVmuCore::readCodeByte(uint16_t addr) const {
    if (hasBios_ && (ram_[kSfrExt] & 0x01) == 0) {
        return bios_[addr];
    }
    const uint32_t bankOffset = ((ram_[kSfrExt] & 0x08) != 0) ? 0x10000u : 0x00000u;
    return flash_[bankOffset + addr];
}

uint8_t StormVmuCore::fetchByte() {
    const uint8_t b = readCodeByte(pc_);
    pc_ = static_cast<uint16_t>(pc_ + 1);
    return b;
}

uint8_t StormVmuCore::readRam(uint16_t addr9) const {
    addr9 &= 0x1FFu;
    if (addr9 < 0x100u) {
        return ((ram_[kSfrPsw] & kFlagRamBk0) != 0) ? ramBank1_[addr9] : ram_[addr9];
    }
    if (addr9 >= 0x180u) {
        const uint8_t xbank = ram_[kSfrXbnk] & 0x03u;
        if (xbank < kXramBanks) {
            return xram_[xbank][addr9 - 0x180u];
        }
        return 0xFFu;
    }
    // SFR reads with side effects
    if (addr9 == kSfrP3) {
        return static_cast<uint8_t>(~buttonsPressed_);
    }
    if (addr9 == kSfrVtrbf) {
        const uint16_t waddr = static_cast<uint16_t>(((ram_[kSfrVrmad2] & 0x01u) << 8) | ram_[kSfrVrmad1]);
        const uint8_t val = wram_[waddr];
        if ((ram_[kSfrVsel] & 0x10u) != 0) {
            auto* self = const_cast<StormVmuCore*>(this);
            const uint16_t next = static_cast<uint16_t>((waddr + 1u) & 0x1FFu);
            self->ram_[kSfrVrmad1] = static_cast<uint8_t>(next & 0xFFu);
            self->ram_[kSfrVrmad2] = static_cast<uint8_t>((self->ram_[kSfrVrmad2] & 0xFEu) | ((next >> 8) & 0x01u));
        }
        return val;
    }
    return ram_[addr9];
}

void StormVmuCore::writeRam(uint16_t addr9, uint8_t val) {
    addr9 &= 0x1FFu;
    if (addr9 < 0x100u) {
        if ((ram_[kSfrPsw] & kFlagRamBk0) != 0) {
            ramBank1_[addr9] = val;
        } else {
            ram_[addr9] = val;
        }
        return;
    }
    if (addr9 >= 0x180u) {
        const uint8_t xbank = ram_[kSfrXbnk] & 0x03u;
        if (xbank < kXramBanks) {
            xram_[xbank][addr9 - 0x180u] = val;
        }
        return;
    }
    if (addr9 == kSfrAcc) {
        ram_[kSfrAcc] = val;
        updateParity();
        return;
    }
    if (addr9 == kSfrPcon) {
        ram_[kSfrPcon] = val;
        halted_ = (val & 0x01u) != 0;
        held_ = (val & 0x02u) != 0;
        return;
    }
    if (addr9 == kSfrVtrbf) {
        const uint16_t waddr = static_cast<uint16_t>(((ram_[kSfrVrmad2] & 0x01u) << 8) | ram_[kSfrVrmad1]);
        wram_[waddr] = val;
        if ((ram_[kSfrVsel] & 0x10u) != 0) {
            const uint16_t next = static_cast<uint16_t>((waddr + 1u) & 0x1FFu);
            ram_[kSfrVrmad1] = static_cast<uint8_t>(next & 0xFFu);
            ram_[kSfrVrmad2] = static_cast<uint8_t>((ram_[kSfrVrmad2] & 0xFEu) | ((next >> 8) & 0x01u));
        }
        return;
    }
    if (addr9 == kSfrT0Lr) {
        ram_[kSfrT0Lr] = val;
        if ((ram_[kSfrT0Con] & 0x40u) == 0) {
            ram_[kSfrT0L] = val;
        }
        return;
    }
    if (addr9 == kSfrT0Hr) {
        ram_[kSfrT0Hr] = val;
        if ((ram_[kSfrT0Con] & 0x80u) == 0) {
            ram_[kSfrT0H] = val;
        }
        return;
    }
    if (addr9 == kSfrT1Lr) {
        ram_[kSfrT1Lr] = val;
        if ((ram_[kSfrT1Con] & 0x40u) == 0) {
            ram_[kSfrT1L] = val;
        }
        return;
    }
    if (addr9 == kSfrT1Hr) {
        ram_[kSfrT1Hr] = val;
        if ((ram_[kSfrT1Con] & 0x80u) == 0) {
            ram_[kSfrT1H] = val;
        }
        return;
    }
    ram_[addr9] = val;
}

uint16_t StormVmuCore::resolveIndirectAddr(uint8_t regIdx) const {
    // LC86K87: R0..R3 always reside in RAM Bank 0 at (IRBK*4 + i).
    // @R0/@R1 target Work RAM (0x000..0x0FF in active RAMBK0 bank);
    // @R2/@R3 target SFR/XRAM (0x100..0x1FF).
    const uint8_t irbk = (ram_[kSfrPsw] >> 3) & 0x03u;
    const uint8_t ptr = ram_[irbk * 4u + (regIdx & 0x03u)];
    const uint16_t highBit = ((regIdx & 0x02u) != 0) ? 0x100u : 0x000u;
    return static_cast<uint16_t>(highBit | ptr);
}

uint8_t StormVmuCore::readIndirect(uint8_t regIdx) const {
    return readRam(resolveIndirectAddr(regIdx));
}

void StormVmuCore::writeIndirect(uint8_t regIdx, uint8_t val) {
    writeRam(resolveIndirectAddr(regIdx), val);
}

void StormVmuCore::push8(uint8_t val) {
    // LC86K87 stack always resides in RAM Bank 0 regardless of RAMBK0.
    ram_[kSfrSp] = static_cast<uint8_t>(ram_[kSfrSp] + 1u);
    ram_[ram_[kSfrSp]] = val;
}

uint8_t StormVmuCore::pop8() {
    const uint8_t val = ram_[ram_[kSfrSp]];
    ram_[kSfrSp] = static_cast<uint8_t>(ram_[kSfrSp] - 1u);
    return val;
}

void StormVmuCore::push16(uint16_t val) {
    push8(static_cast<uint8_t>(val & 0xFFu));
    push8(static_cast<uint8_t>((val >> 8) & 0xFFu));
}

uint16_t StormVmuCore::pop16() {
    const uint8_t hi = pop8();
    const uint8_t lo = pop8();
    return static_cast<uint16_t>((static_cast<uint16_t>(hi) << 8) | lo);
}

void StormVmuCore::updateParity() {
    uint8_t a = ram_[kSfrAcc];
    uint8_t p = 0;
    while (a != 0) {
        p ^= static_cast<uint8_t>(a & 1u);
        a >>= 1;
    }
    setFlag(kFlagParity, p != 0);
}

void StormVmuCore::setFlag(uint8_t mask, bool on) {
    if (on) {
        ram_[kSfrPsw] |= mask;
    } else {
        ram_[kSfrPsw] &= static_cast<uint8_t>(~mask);
    }
}

bool StormVmuCore::getFlag(uint8_t mask) const {
    return (ram_[kSfrPsw] & mask) != 0;
}

uint8_t StormVmuCore::doAdd(uint8_t a, uint8_t b, bool withCarry) {
    const uint16_t cyIn = (withCarry && getFlag(kFlagCy)) ? 1u : 0u;
    const uint16_t sum = static_cast<uint16_t>(a) + static_cast<uint16_t>(b) + cyIn;
    const bool ac = ((a & 0x0Fu) + (b & 0x0Fu) + cyIn) > 0x0Fu;
    const bool cy = sum > 0xFFu;
    const uint8_t res = static_cast<uint8_t>(sum & 0xFFu);
    const bool ov = (((a ^ res) & (b ^ res)) & 0x80u) != 0;
    setFlag(kFlagCy, cy);
    setFlag(kFlagAc, ac);
    setFlag(kFlagOV, ov);
    return res;
}

uint8_t StormVmuCore::doSub(uint8_t a, uint8_t b, bool withCarry) {
    const int cyIn = (withCarry && getFlag(kFlagCy)) ? 1 : 0;
    const int diff = static_cast<int>(a) - static_cast<int>(b) - cyIn;
    const bool ac = static_cast<int>(a & 0x0Fu) < (static_cast<int>(b & 0x0Fu) + cyIn);
    const bool cy = diff < 0;
    const uint8_t res = static_cast<uint8_t>(diff & 0xFF);
    const bool ov = (((a ^ b) & (a ^ res)) & 0x80u) != 0;
    setFlag(kFlagCy, cy);
    setFlag(kFlagAc, ac);
    setFlag(kFlagOV, ov);
    return res;
}

uint32_t StormVmuCore::stepInstruction() {
    checkInterrupts();

    if (halted_ || held_) {
        tickTimers(1u);
        totalCycles_ += 1u;
        return 1u;
    }

    const uint8_t op = fetchByte();
    uint32_t cycles = 1u;

    const auto d9FromOp = [this](uint8_t opcode) -> uint16_t {
        const uint8_t low = fetchByte();
        return static_cast<uint16_t>(((opcode & 0x01u) << 8) | low);
    };
    const auto d9BitFromOp = [this](uint8_t opcode) -> uint16_t {
        const uint8_t low = fetchByte();
        return static_cast<uint16_t>(((opcode & 0x10u) << 4) | low);
    };

    switch (op) {
    case 0x00: // NOP
        cycles = 1;
        break;
    case 0x01: { // BR r8
        const int8_t r8 = static_cast<int8_t>(fetchByte());
        pc_ = static_cast<uint16_t>(pc_ + r8);
        cycles = 2;
        break;
    }
    case 0x02:
    case 0x03: { // LD d9
        const uint16_t addr = d9FromOp(op);
        writeRam(kSfrAcc, readRam(addr));
        cycles = 1;
        break;
    }
    case 0x04:
    case 0x05:
    case 0x06:
    case 0x07: // LD @Ri
        writeRam(kSfrAcc, readIndirect(op & 0x03u));
        cycles = 1;
        break;

    case 0x10: { // CALLR r16
        const uint8_t lo = fetchByte();
        const uint8_t hi = fetchByte();
        const int16_t rel = static_cast<int16_t>(static_cast<uint16_t>(lo) | (static_cast<uint16_t>(hi) << 8));
        push16(pc_);
        pc_ = static_cast<uint16_t>(static_cast<int32_t>(pc_) + rel - 1);
        cycles = 4;
        break;
    }
    case 0x11: { // BRF r16
        const uint8_t lo = fetchByte();
        const uint8_t hi = fetchByte();
        const int16_t rel = static_cast<int16_t>(static_cast<uint16_t>(lo) | (static_cast<uint16_t>(hi) << 8));
        pc_ = static_cast<uint16_t>(static_cast<int32_t>(pc_) + rel - 1);
        cycles = 4;
        break;
    }
    case 0x12:
    case 0x13: { // ST d9
        const uint16_t addr = d9FromOp(op);
        writeRam(addr, ram_[kSfrAcc]);
        cycles = 1;
        break;
    }
    case 0x14:
    case 0x15:
    case 0x16:
    case 0x17: // ST @Ri
        writeIndirect(op & 0x03u, ram_[kSfrAcc]);
        cycles = 1;
        break;

    case 0x20: { // CALLF a16 (big-endian hi, lo)
        const uint8_t hi = fetchByte();
        const uint8_t lo = fetchByte();
        push16(pc_);
        pc_ = static_cast<uint16_t>((static_cast<uint16_t>(hi) << 8) | lo);
        cycles = 2;
        break;
    }
    case 0x21: { // JMPF a16 (big-endian hi, lo)
        const uint8_t hi = fetchByte();
        const uint8_t lo = fetchByte();
        pc_ = static_cast<uint16_t>((static_cast<uint16_t>(hi) << 8) | lo);
        cycles = 2;
        break;
    }
    case 0x22:
    case 0x23: { // MOV #i8, d9
        const uint16_t addr = d9FromOp(op);
        const uint8_t imm = fetchByte();
        writeRam(addr, imm);
        cycles = 2;
        break;
    }
    case 0x24:
    case 0x25:
    case 0x26:
    case 0x27: { // MOV #i8, @Ri
        const uint8_t imm = fetchByte();
        writeIndirect(op & 0x03u, imm);
        cycles = 1;
        break;
    }

    case 0x30: { // MUL: (C,A) * B -> B(23..16), C(15..8), A(7..0)
        const uint32_t lhs = (static_cast<uint32_t>(ram_[kSfrC]) << 8) | ram_[kSfrAcc];
        const uint32_t rhs = ram_[kSfrB];
        const uint32_t prod = lhs * rhs;
        writeRam(kSfrAcc, static_cast<uint8_t>(prod & 0xFFu));
        ram_[kSfrC] = static_cast<uint8_t>((prod >> 8) & 0xFFu);
        ram_[kSfrB] = static_cast<uint8_t>((prod >> 16) & 0xFFu);
        setFlag(kFlagCy, false);
        setFlag(kFlagOV, ram_[kSfrB] != 0);
        cycles = 7;
        break;
    }
    case 0x31: { // BE #i8, r8
        const uint8_t imm = fetchByte();
        const int8_t r8 = static_cast<int8_t>(fetchByte());
        const uint8_t a = ram_[kSfrAcc];
        setFlag(kFlagCy, a < imm);
        if (a == imm) {
            pc_ = static_cast<uint16_t>(pc_ + r8);
        }
        cycles = 2;
        break;
    }
    case 0x32:
    case 0x33: { // BE d9, r8
        const uint16_t addr = d9FromOp(op);
        const int8_t r8 = static_cast<int8_t>(fetchByte());
        const uint8_t a = ram_[kSfrAcc];
        const uint8_t v = readRam(addr);
        setFlag(kFlagCy, a < v);
        if (a == v) {
            pc_ = static_cast<uint16_t>(pc_ + r8);
        }
        cycles = 2;
        break;
    }
    case 0x34:
    case 0x35:
    case 0x36:
    case 0x37: { // BE @Ri, #i8, r8
        const uint8_t imm = fetchByte();
        const int8_t r8 = static_cast<int8_t>(fetchByte());
        const uint8_t v = readIndirect(op & 0x03u);
        setFlag(kFlagCy, v < imm);
        if (v == imm) {
            pc_ = static_cast<uint16_t>(pc_ + r8);
        }
        cycles = 2;
        break;
    }

    case 0x40: { // DIV: (C,A) / B -> quot in (C,A), rem in B
        const uint16_t dividend = static_cast<uint16_t>((static_cast<uint16_t>(ram_[kSfrC]) << 8) | ram_[kSfrAcc]);
        const uint8_t divisor = ram_[kSfrB];
        setFlag(kFlagCy, false);
        if (divisor == 0) {
            setFlag(kFlagOV, true);
        } else {
            const uint16_t q = dividend / divisor;
            const uint8_t r = static_cast<uint8_t>(dividend % divisor);
            writeRam(kSfrAcc, static_cast<uint8_t>(q & 0xFFu));
            ram_[kSfrC] = static_cast<uint8_t>((q >> 8) & 0xFFu);
            ram_[kSfrB] = r;
            setFlag(kFlagOV, false);
        }
        cycles = 7;
        break;
    }
    case 0x41: { // BNE #i8, r8
        const uint8_t imm = fetchByte();
        const int8_t r8 = static_cast<int8_t>(fetchByte());
        const uint8_t a = ram_[kSfrAcc];
        setFlag(kFlagCy, a < imm);
        if (a != imm) {
            pc_ = static_cast<uint16_t>(pc_ + r8);
        }
        cycles = 2;
        break;
    }
    case 0x42:
    case 0x43: { // BNE d9, r8
        const uint16_t addr = d9FromOp(op);
        const int8_t r8 = static_cast<int8_t>(fetchByte());
        const uint8_t a = ram_[kSfrAcc];
        const uint8_t v = readRam(addr);
        setFlag(kFlagCy, a < v);
        if (a != v) {
            pc_ = static_cast<uint16_t>(pc_ + r8);
        }
        cycles = 2;
        break;
    }
    case 0x44:
    case 0x45:
    case 0x46:
    case 0x47: { // BNE @Ri, #i8, r8
        const uint8_t imm = fetchByte();
        const int8_t r8 = static_cast<int8_t>(fetchByte());
        const uint8_t v = readIndirect(op & 0x03u);
        setFlag(kFlagCy, v < imm);
        if (v != imm) {
            pc_ = static_cast<uint16_t>(pc_ + r8);
        }
        cycles = 2;
        break;
    }

    case 0x50: { // LDF
        const uint32_t bank = (ram_[kSfrFpr] & 0x01u) ? 0x10000u : 0x00000u;
        const uint32_t addr = bank | (static_cast<uint32_t>(ram_[kSfrTrh]) << 8) | ram_[kSfrTrl];
        writeRam(kSfrAcc, flash_[addr]);
        cycles = 2;
        break;
    }
    case 0x51: { // STF
        const uint32_t bank = (ram_[kSfrFpr] & 0x01u) ? 0x10000u : 0x00000u;
        const uint32_t addr = bank | (static_cast<uint32_t>(ram_[kSfrTrh]) << 8) | ram_[kSfrTrl];
        flash_[addr] = ram_[kSfrAcc];
        dirtyBlocks_[addr / kBlockSize] = 1;
        cycles = 2;
        break;
    }
    case 0x52:
    case 0x53: { // DBNZ d9, r8
        const uint16_t addr = d9FromOp(op);
        const int8_t r8 = static_cast<int8_t>(fetchByte());
        const uint8_t val = static_cast<uint8_t>(readRam(addr) - 1u);
        writeRam(addr, val);
        if (val != 0) {
            pc_ = static_cast<uint16_t>(pc_ + r8);
        }
        cycles = 2;
        break;
    }
    case 0x54:
    case 0x55:
    case 0x56:
    case 0x57: { // DBNZ @Ri, r8
        const int8_t r8 = static_cast<int8_t>(fetchByte());
        const uint16_t addr = resolveIndirectAddr(op & 0x03u);
        const uint8_t val = static_cast<uint8_t>(readRam(addr) - 1u);
        writeRam(addr, val);
        if (val != 0) {
            pc_ = static_cast<uint16_t>(pc_ + r8);
        }
        cycles = 2;
        break;
    }

    case 0x60:
    case 0x61: { // PUSH d9
        const uint16_t addr = d9FromOp(op);
        push8(readRam(addr));
        cycles = 2;
        break;
    }
    case 0x62:
    case 0x63: { // INC d9
        const uint16_t addr = d9FromOp(op);
        writeRam(addr, static_cast<uint8_t>(readRam(addr) + 1u));
        cycles = 1;
        break;
    }
    case 0x64:
    case 0x65:
    case 0x66:
    case 0x67: { // INC @Ri
        const uint16_t addr = resolveIndirectAddr(op & 0x03u);
        writeRam(addr, static_cast<uint8_t>(readRam(addr) + 1u));
        cycles = 1;
        break;
    }

    case 0x70:
    case 0x71: { // POP d9
        const uint16_t addr = d9FromOp(op);
        writeRam(addr, pop8());
        cycles = 2;
        break;
    }
    case 0x72:
    case 0x73: { // DEC d9
        const uint16_t addr = d9FromOp(op);
        writeRam(addr, static_cast<uint8_t>(readRam(addr) - 1u));
        cycles = 1;
        break;
    }
    case 0x74:
    case 0x75:
    case 0x76:
    case 0x77: { // DEC @Ri
        const uint16_t addr = resolveIndirectAddr(op & 0x03u);
        writeRam(addr, static_cast<uint8_t>(readRam(addr) - 1u));
        cycles = 1;
        break;
    }

    case 0x80: { // BZ r8
        const int8_t r8 = static_cast<int8_t>(fetchByte());
        if (ram_[kSfrAcc] == 0) {
            pc_ = static_cast<uint16_t>(pc_ + r8);
        }
        cycles = 2;
        break;
    }
    case 0x81: { // ADD #i8
        const uint8_t imm = fetchByte();
        writeRam(kSfrAcc, doAdd(ram_[kSfrAcc], imm, false));
        cycles = 1;
        break;
    }
    case 0x82:
    case 0x83: { // ADD d9
        const uint16_t addr = d9FromOp(op);
        writeRam(kSfrAcc, doAdd(ram_[kSfrAcc], readRam(addr), false));
        cycles = 1;
        break;
    }
    case 0x84:
    case 0x85:
    case 0x86:
    case 0x87: // ADD @Ri
        writeRam(kSfrAcc, doAdd(ram_[kSfrAcc], readIndirect(op & 0x03u), false));
        cycles = 1;
        break;

    case 0x90: { // BNZ r8
        const int8_t r8 = static_cast<int8_t>(fetchByte());
        if (ram_[kSfrAcc] != 0) {
            pc_ = static_cast<uint16_t>(pc_ + r8);
        }
        cycles = 2;
        break;
    }
    case 0x91: { // ADDC #i8
        const uint8_t imm = fetchByte();
        writeRam(kSfrAcc, doAdd(ram_[kSfrAcc], imm, true));
        cycles = 1;
        break;
    }
    case 0x92:
    case 0x93: { // ADDC d9
        const uint16_t addr = d9FromOp(op);
        writeRam(kSfrAcc, doAdd(ram_[kSfrAcc], readRam(addr), true));
        cycles = 1;
        break;
    }
    case 0x94:
    case 0x95:
    case 0x96:
    case 0x97: // ADDC @Ri
        writeRam(kSfrAcc, doAdd(ram_[kSfrAcc], readIndirect(op & 0x03u), true));
        cycles = 1;
        break;

    case 0xA0: // RET
        pc_ = pop16();
        cycles = 2;
        break;
    case 0xA1: { // SUB #i8
        const uint8_t imm = fetchByte();
        writeRam(kSfrAcc, doSub(ram_[kSfrAcc], imm, false));
        cycles = 1;
        break;
    }
    case 0xA2:
    case 0xA3: { // SUB d9
        const uint16_t addr = d9FromOp(op);
        writeRam(kSfrAcc, doSub(ram_[kSfrAcc], readRam(addr), false));
        cycles = 1;
        break;
    }
    case 0xA4:
    case 0xA5:
    case 0xA6:
    case 0xA7: // SUB @Ri
        writeRam(kSfrAcc, doSub(ram_[kSfrAcc], readIndirect(op & 0x03u), false));
        cycles = 1;
        break;

    case 0xB0: // RETI
        pc_ = pop16();
        intActiveMask_ = 0;
        cycles = 2;
        break;
    case 0xB1: { // SUBC #i8
        const uint8_t imm = fetchByte();
        writeRam(kSfrAcc, doSub(ram_[kSfrAcc], imm, true));
        cycles = 1;
        break;
    }
    case 0xB2:
    case 0xB3: { // SUBC d9
        const uint16_t addr = d9FromOp(op);
        writeRam(kSfrAcc, doSub(ram_[kSfrAcc], readRam(addr), true));
        cycles = 1;
        break;
    }
    case 0xB4:
    case 0xB5:
    case 0xB6:
    case 0xB7: // SUBC @Ri
        writeRam(kSfrAcc, doSub(ram_[kSfrAcc], readIndirect(op & 0x03u), true));
        cycles = 1;
        break;

    case 0xC0: { // ROR
        const uint8_t a = ram_[kSfrAcc];
        writeRam(kSfrAcc, static_cast<uint8_t>((a >> 1) | ((a & 0x01u) << 7)));
        cycles = 1;
        break;
    }
    case 0xC1: { // LDC
        const uint16_t base = static_cast<uint16_t>((static_cast<uint16_t>(ram_[kSfrTrh]) << 8) | ram_[kSfrTrl]);
        const uint16_t addr = static_cast<uint16_t>(base + ram_[kSfrAcc]);
        writeRam(kSfrAcc, readCodeByte(addr));
        cycles = 2;
        break;
    }
    case 0xC2:
    case 0xC3: { // XCH d9
        const uint16_t addr = d9FromOp(op);
        const uint8_t tmp = readRam(addr);
        writeRam(addr, ram_[kSfrAcc]);
        writeRam(kSfrAcc, tmp);
        cycles = 1;
        break;
    }
    case 0xC4:
    case 0xC5:
    case 0xC6:
    case 0xC7: { // XCH @Ri
        const uint16_t addr = resolveIndirectAddr(op & 0x03u);
        const uint8_t tmp = readRam(addr);
        writeRam(addr, ram_[kSfrAcc]);
        writeRam(kSfrAcc, tmp);
        cycles = 1;
        break;
    }

    case 0xD0: { // RORC
        const uint8_t a = ram_[kSfrAcc];
        const uint8_t oldCy = getFlag(kFlagCy) ? 0x80u : 0x00u;
        setFlag(kFlagCy, (a & 0x01u) != 0);
        writeRam(kSfrAcc, static_cast<uint8_t>((a >> 1) | oldCy));
        cycles = 1;
        break;
    }
    case 0xD1: { // OR #i8
        const uint8_t imm = fetchByte();
        writeRam(kSfrAcc, static_cast<uint8_t>(ram_[kSfrAcc] | imm));
        cycles = 1;
        break;
    }
    case 0xD2:
    case 0xD3: { // OR d9
        const uint16_t addr = d9FromOp(op);
        writeRam(kSfrAcc, static_cast<uint8_t>(ram_[kSfrAcc] | readRam(addr)));
        cycles = 1;
        break;
    }
    case 0xD4:
    case 0xD5:
    case 0xD6:
    case 0xD7: // OR @Ri
        writeRam(kSfrAcc, static_cast<uint8_t>(ram_[kSfrAcc] | readIndirect(op & 0x03u)));
        cycles = 1;
        break;

    case 0xE0: { // ROL
        const uint8_t a = ram_[kSfrAcc];
        writeRam(kSfrAcc, static_cast<uint8_t>((a << 1) | ((a & 0x80u) >> 7)));
        cycles = 1;
        break;
    }
    case 0xE1: { // AND #i8
        const uint8_t imm = fetchByte();
        writeRam(kSfrAcc, static_cast<uint8_t>(ram_[kSfrAcc] & imm));
        cycles = 1;
        break;
    }
    case 0xE2:
    case 0xE3: { // AND d9
        const uint16_t addr = d9FromOp(op);
        writeRam(kSfrAcc, static_cast<uint8_t>(ram_[kSfrAcc] & readRam(addr)));
        cycles = 1;
        break;
    }
    case 0xE4:
    case 0xE5:
    case 0xE6:
    case 0xE7: // AND @Ri
        writeRam(kSfrAcc, static_cast<uint8_t>(ram_[kSfrAcc] & readIndirect(op & 0x03u)));
        cycles = 1;
        break;

    case 0xF0: { // ROLC
        const uint8_t a = ram_[kSfrAcc];
        const uint8_t oldCy = getFlag(kFlagCy) ? 0x01u : 0x00u;
        setFlag(kFlagCy, (a & 0x80u) != 0);
        writeRam(kSfrAcc, static_cast<uint8_t>((a << 1) | oldCy));
        cycles = 1;
        break;
    }
    case 0xF1: { // XOR #i8
        const uint8_t imm = fetchByte();
        writeRam(kSfrAcc, static_cast<uint8_t>(ram_[kSfrAcc] ^ imm));
        cycles = 1;
        break;
    }
    case 0xF2:
    case 0xF3: { // XOR d9
        const uint16_t addr = d9FromOp(op);
        writeRam(kSfrAcc, static_cast<uint8_t>(ram_[kSfrAcc] ^ readRam(addr)));
        cycles = 1;
        break;
    }
    case 0xF4:
    case 0xF5:
    case 0xF6:
    case 0xF7: // XOR @Ri
        writeRam(kSfrAcc, static_cast<uint8_t>(ram_[kSfrAcc] ^ readIndirect(op & 0x03u)));
        cycles = 1;
        break;

    default: {
        // Group bit-encoded instructions (bits 3..0 in 0x8..0xF)
        const uint8_t group = static_cast<uint8_t>(op & 0xE8u);
        if (group == 0x08u) { // CALL a12 (0x08..0x0F, 0x18..0x1F)
            const uint8_t low = fetchByte();
            const uint16_t target = static_cast<uint16_t>(
                (pc_ & 0xF000u) | ((op & 0x10u) << 7) | ((op & 0x07u) << 8) | low);
            push16(pc_);
            pc_ = target;
            cycles = 2;
        } else if (group == 0x28u) { // JMP a12 (0x28..0x2F, 0x38..0x3F)
            const uint8_t low = fetchByte();
            pc_ = static_cast<uint16_t>(
                (pc_ & 0xF000u) | ((op & 0x10u) << 7) | ((op & 0x07u) << 8) | low);
            cycles = 2;
        } else if (group == 0x48u) { // BPC d9, b3, r8 (0x48..0x4F, 0x58..0x5F)
            const uint16_t addr = d9BitFromOp(op);
            const int8_t r8 = static_cast<int8_t>(fetchByte());
            const uint8_t mask = static_cast<uint8_t>(1u << (op & 0x07u));
            const uint8_t v = readRam(addr);
            if ((v & mask) != 0) {
                writeRam(addr, static_cast<uint8_t>(v & ~mask));
                pc_ = static_cast<uint16_t>(pc_ + r8);
            }
            cycles = 2;
        } else if (group == 0x68u) { // BP d9, b3, r8 (0x68..0x6F, 0x78..0x7F)
            const uint16_t addr = d9BitFromOp(op);
            const int8_t r8 = static_cast<int8_t>(fetchByte());
            const uint8_t mask = static_cast<uint8_t>(1u << (op & 0x07u));
            if ((readRam(addr) & mask) != 0) {
                pc_ = static_cast<uint16_t>(pc_ + r8);
            }
            cycles = 2;
        } else if (group == 0x88u) { // BN d9, b3, r8 (0x88..0x8F, 0x98..0x9F)
            const uint16_t addr = d9BitFromOp(op);
            const int8_t r8 = static_cast<int8_t>(fetchByte());
            const uint8_t mask = static_cast<uint8_t>(1u << (op & 0x07u));
            if ((readRam(addr) & mask) == 0) {
                pc_ = static_cast<uint16_t>(pc_ + r8);
            }
            cycles = 2;
        } else if (group == 0xA8u) { // NOT1 d9, b3 (0xA8..0xAF, 0xB8..0xBF)
            const uint16_t addr = d9BitFromOp(op);
            const uint8_t mask = static_cast<uint8_t>(1u << (op & 0x07u));
            writeRam(addr, static_cast<uint8_t>(readRam(addr) ^ mask));
            cycles = 1;
        } else if (group == 0xC8u) { // CLR1 d9, b3 (0xC8..0xCF, 0xD8..0xDF)
            const uint16_t addr = d9BitFromOp(op);
            const uint8_t mask = static_cast<uint8_t>(1u << (op & 0x07u));
            writeRam(addr, static_cast<uint8_t>(readRam(addr) & ~mask));
            cycles = 1;
        } else if (group == 0xE8u) { // SET1 d9, b3 (0xE8..0xEF, 0xF8..0xFF)
            const uint16_t addr = d9BitFromOp(op);
            const uint8_t mask = static_cast<uint8_t>(1u << (op & 0x07u));
            writeRam(addr, static_cast<uint8_t>(readRam(addr) | mask));
            cycles = 1;
        }
        break;
    }
    }

    tickTimers(cycles);
    totalCycles_ += cycles;
    return cycles;
}

void StormVmuCore::stepCycles(uint32_t cycles) {
    uint32_t done = 0;
    while (done < cycles) {
        done += stepInstruction();
    }
}

void StormVmuCore::runFrame(uint32_t cpuCycles) {
    stepCycles(cpuCycles);
}

uint32_t StormVmuCore::effectiveCpuHz() const {
    const uint8_t ocr = ram_[kSfrOcr];
    // Bits 5..4 select clock source in LC86K87: 00/01 = RC (~600kHz) or Sub (32768), 10 = CF (6MHz)
    if ((ocr & 0x20u) != 0) {
        return 1000000u; // 6 MHz / 6 cycles per machine cycle = 1 MHz instruction clock
    }
    if ((ocr & 0x10u) != 0) {
        return 32768u / 6u;
    }
    return 100000u; // ~600 kHz RC / 6 = 100 kHz instruction clock
}

void StormVmuCore::tickTimers(uint32_t cycles) {
    // Timer 0
    const uint8_t t0con = ram_[kSfrT0Con];
    if ((t0con & 0xC0u) != 0) {
        const uint32_t prescaleLimit = 256u - ram_[kSfrT0Prr];
        t0PrescalerAcc_ += cycles;
        while (t0PrescalerAcc_ >= prescaleLimit) {
            t0PrescalerAcc_ -= prescaleLimit;
            if ((t0con & 0x40u) != 0) { // T0LRUN
                if (ram_[kSfrT0L] == 0xFFu) {
                    ram_[kSfrT0L] = ram_[kSfrT0Lr];
                    ram_[kSfrT0Con] |= 0x02u; // T0LOVF
                    if ((t0con & 0x20u) != 0 && (t0con & 0x80u) != 0) { // T0LONG cascade
                        if (ram_[kSfrT0H] == 0xFFu) {
                            ram_[kSfrT0H] = ram_[kSfrT0Hr];
                            ram_[kSfrT0Con] |= 0x08u; // T0HOVF
                        } else {
                            ram_[kSfrT0H]++;
                        }
                    }
                } else {
                    ram_[kSfrT0L]++;
                }
            }
            if ((t0con & 0x20u) == 0 && (t0con & 0x80u) != 0) { // T0HRUN independent
                if (ram_[kSfrT0H] == 0xFFu) {
                    ram_[kSfrT0H] = ram_[kSfrT0Hr];
                    ram_[kSfrT0Con] |= 0x08u;
                } else {
                    ram_[kSfrT0H]++;
                }
            }
        }
    }

    // Timer 1 (runs at instruction clock)
    const uint8_t t1con = ram_[kSfrT1Con];
    if ((t1con & 0xC0u) != 0) {
        for (uint32_t c = 0; c < cycles; ++c) {
            if ((t1con & 0x40u) != 0) { // T1LRUN
                if (ram_[kSfrT1L] == 0xFFu) {
                    ram_[kSfrT1L] = ram_[kSfrT1Lr];
                    ram_[kSfrT1Con] |= 0x02u; // T1LOVF
                    if ((t1con & 0x20u) != 0 && (t1con & 0x80u) != 0) { // T1LONG cascade
                        if (ram_[kSfrT1H] == 0xFFu) {
                            ram_[kSfrT1H] = ram_[kSfrT1Hr];
                            ram_[kSfrT1Con] |= 0x08u; // T1HOVF
                        } else {
                            ram_[kSfrT1H]++;
                        }
                    }
                } else {
                    ram_[kSfrT1L]++;
                }
            }
            if ((t1con & 0x20u) == 0 && (t1con & 0x80u) != 0) {
                if (ram_[kSfrT1H] == 0xFFu) {
                    ram_[kSfrT1H] = ram_[kSfrT1Hr];
                    ram_[kSfrT1Con] |= 0x08u;
                } else {
                    ram_[kSfrT1H]++;
                }
            }
        }
    }

    // Base Timer
    const uint8_t btcr = ram_[kSfrBtcr];
    if ((btcr & 0x40u) != 0) { // Base timer run
        baseTimerAcc_ += cycles;
        const uint32_t threshold = 16384u; // periodic BT tick
        if (baseTimerAcc_ >= threshold) {
            baseTimerAcc_ -= threshold;
            ram_[kSfrBtcr] |= 0x0Au; // BT0/BT1 flags
        }
    }
}

bool StormVmuCore::triggerInterrupt(uint16_t vector, uint8_t priorityLevel) {
    if ((intActiveMask_ & (1u << priorityLevel)) != 0) {
        return false;
    }
    halted_ = false;
    held_ = false;
    intActiveMask_ |= static_cast<uint8_t>(1u << priorityLevel);
    push16(pc_);
    pc_ = vector;
    return true;
}

void StormVmuCore::checkInterrupts() {
    if ((ram_[kSfrIe] & 0x80u) == 0) {
        return;
    }
    // T0L interrupt (vector 0x0013)
    if ((ram_[kSfrT0Con] & 0x03u) == 0x03u) {
        if (triggerInterrupt(0x0013u, 1u)) {
            return;
        }
    }
    // Base Timer interrupt (vector 0x001B)
    if ((ram_[kSfrBtcr] & 0x03u) == 0x03u || (ram_[kSfrBtcr] & 0x0Cu) == 0x0Cu) {
        if (triggerInterrupt(0x001Bu, 1u)) {
            return;
        }
    }
    // T0H interrupt (vector 0x0023)
    if ((ram_[kSfrT0Con] & 0x0Cu) == 0x0Cu) {
        if (triggerInterrupt(0x0023u, 1u)) {
            return;
        }
    }
    // T1L / T1H interrupt (vector 0x002B)
    if ((ram_[kSfrT1Con] & 0x03u) == 0x03u || (ram_[kSfrT1Con] & 0x0Cu) == 0x0Cu) {
        if (triggerInterrupt(0x002Bu, 1u)) {
            return;
        }
    }
    // P3 button interrupt (vector 0x004B)
    if ((ram_[kSfrP3Int] & 0x03u) == 0x03u) {
        if (triggerInterrupt(0x004Bu, 0u)) {
            return;
        }
    }
}

size_t StormVmuCore::generateAudioSamples(int16_t* outSamples, size_t sampleCount) {
    if (!outSamples || sampleCount == 0) {
        return 0;
    }
    const bool buzzerActive = ((ram_[kSfrT1Con] & 0x40u) != 0) && ((ram_[kSfrP1Fcr] & 0x80u) != 0 || (ram_[kSfrP1] & 0x80u) != 0);
    if (!buzzerActive) {
        std::memset(outSamples, 0, sampleCount * sizeof(int16_t));
        return sampleCount;
    }

    const double cpuHz = static_cast<double>(effectiveCpuHz());
    const double cyclesPerSample = cpuHz / static_cast<double>(kSampleRate);
    const uint32_t period = std::max<uint32_t>(1u, 256u - ram_[kSfrT1Lr]);
    const uint32_t cmp = ram_[kSfrT1Lc];

    for (size_t i = 0; i < sampleCount; ++i) {
        buzzerCycleAcc_ += cyclesPerSample;
        const uint32_t ticks = static_cast<uint32_t>(buzzerCycleAcc_);
        buzzerCycleAcc_ -= static_cast<double>(ticks);

        // Advance phase in Timer 1 reload window [T1LR .. 255]
        uint32_t pos = ram_[kSfrT1L];
        if (pos < ram_[kSfrT1Lr]) {
            pos = ram_[kSfrT1Lr];
        }
        const uint32_t offset = (pos - ram_[kSfrT1Lr] + ticks) % period;
        ram_[kSfrT1L] = static_cast<uint8_t>(ram_[kSfrT1Lr] + offset);

        const float rawLevel = (ram_[kSfrT1L] >= cmp) ? 1.0f : -1.0f;
        // High-pass DC blocker
        const float filtered = rawLevel - buzzerPrevInput_ + 0.995f * buzzerDcFilter_;
        buzzerPrevInput_ = rawLevel;
        buzzerDcFilter_ = filtered;

        const float scaled = std::max(-1.0f, std::min(1.0f, filtered * 0.35f));
        outSamples[i] = static_cast<int16_t>(scaled * 24000.0f);
    }
    return sampleCount;
}

bool StormVmuCore::isLcdEnabled() const {
    return (ram_[kSfrVccr] & 0x80u) != 0;
}

uint8_t StormVmuCore::iconFlags() const {
    uint8_t flags = 0;
    if (xram_[2][0x01] != 0) flags |= 0x01u;
    if (xram_[2][0x02] != 0) flags |= 0x02u;
    if (xram_[2][0x03] != 0) flags |= 0x04u;
    if (xram_[2][0x04] != 0) flags |= 0x08u;
    return flags;
}

void StormVmuCore::renderLcd48x32(uint32_t* outPixels) const {
    if (!outPixels) {
        return;
    }
    const auto [offColor, onColor] = paletteColors(palette_);
    const bool enabled = isLcdEnabled();

    for (uint32_t y = 0; y < kLcdHeight; ++y) {
        const uint32_t bank = (y < 16u) ? 0u : 1u;
        // Sanyo LC86K87 XRAM layout: 2 rows (12 bytes) + 4 unused padding bytes = 16 bytes per row-pair
        const uint32_t localY = y & 0x0Fu;
        const uint32_t rowOffset = (localY >> 1) * 16u + (localY & 1u) * 6u;
        for (uint32_t bx = 0; bx < 6u; ++bx) {
            const uint8_t bits = enabled ? xram_[bank][rowOffset + bx] : 0u;
            for (uint32_t bit = 0; bit < 8u; ++bit) {
                const uint32_t x = bx * 8u + bit;
                const bool on = ((bits >> (7u - bit)) & 1u) != 0;
                outPixels[y * kLcdWidth + x] = on ? onColor : offColor;
            }
        }
    }
}

void StormVmuCore::renderLcd480x320(uint32_t* outPixels) const {
    if (!outPixels) {
        return;
    }
    std::array<uint32_t, kLcdWidth * kLcdHeight> native{};
    renderLcd48x32(native.data());
    constexpr uint32_t kScale = 10u;
    constexpr uint32_t kOutW = kLcdWidth * kScale;
    for (uint32_t y = 0; y < kLcdHeight; ++y) {
        for (uint32_t sy = 0; sy < kScale; ++sy) {
            uint32_t* dstRow = outPixels + (y * kScale + sy) * kOutW;
            for (uint32_t x = 0; x < kLcdWidth; ++x) {
                const uint32_t px = native[y * kLcdWidth + x];
                for (uint32_t sx = 0; sx < kScale; ++sx) {
                    dstRow[x * kScale + sx] = px;
                }
            }
        }
    }
}

std::vector<uint8_t> StormVmuCore::saveState() const {
    std::vector<uint8_t> out;
    out.reserve(kFlashSize + 4096u);

    writeU32(out, kStateMagic);
    writeU32(out, kStateVersion);
    writeU32(out, pc_);
    writeU64(out, totalCycles_);
    writeU32(out, t0PrescalerAcc_);
    writeU32(out, baseTimerAcc_);
    out.push_back(intActiveMask_);
    out.push_back(halted_ ? 1u : 0u);
    out.push_back(held_ ? 1u : 0u);
    out.push_back(buttonsPressed_);
    out.push_back(static_cast<uint8_t>(palette_));
    out.push_back(hasBios_ ? 1u : 0u);

    out.insert(out.end(), ram_.begin(), ram_.end());
    for (const auto& bank : xram_) {
        out.insert(out.end(), bank.begin(), bank.end());
    }
    out.insert(out.end(), wram_.begin(), wram_.end());
    out.insert(out.end(), flash_.begin(), flash_.end());
    out.insert(out.end(), dirtyBlocks_.begin(), dirtyBlocks_.end());

    const uint32_t checksum = fnv1a32(out.data(), out.size());
    writeU32(out, checksum);
    return out;
}

bool StormVmuCore::loadState(const std::vector<uint8_t>& state) {
    const size_t expectedSize =
        4u * 5u + 8u + 6u + kRamSize + (kXramBanks * kXramBankSize) + kWorkRamSize + kFlashSize + kBlockCount + 4u;
    if (state.size() != expectedSize) {
        return false;
    }
    const uint32_t magic = readU32(state.data());
    const uint32_t version = readU32(state.data() + 4);
    if (magic != kStateMagic || version != kStateVersion) {
        return false;
    }
    const uint32_t expectedCrc = fnv1a32(state.data(), state.size() - 4u);
    const uint32_t storedCrc = readU32(state.data() + state.size() - 4u);
    if (expectedCrc != storedCrc) {
        return false;
    }

    size_t off = 8u;
    pc_ = static_cast<uint16_t>(readU32(state.data() + off));
    off += 4u;
    totalCycles_ = readU64(state.data() + off);
    off += 8u;
    t0PrescalerAcc_ = readU32(state.data() + off);
    off += 4u;
    baseTimerAcc_ = readU32(state.data() + off);
    off += 4u;

    intActiveMask_ = state[off++];
    halted_ = state[off++] != 0;
    held_ = state[off++] != 0;
    buttonsPressed_ = state[off++];
    palette_ = static_cast<LcdPalette>(state[off++]);
    off++; // hasBios_ flag (informational)

    std::memcpy(ram_.data(), state.data() + off, kRamSize);
    off += kRamSize;
    for (auto& bank : xram_) {
        std::memcpy(bank.data(), state.data() + off, kXramBankSize);
        off += kXramBankSize;
    }
    std::memcpy(wram_.data(), state.data() + off, kWorkRamSize);
    off += kWorkRamSize;
    std::memcpy(flash_.data(), state.data() + off, kFlashSize);
    off += kFlashSize;
    std::memcpy(dirtyBlocks_.data(), state.data() + off, kBlockCount);
    return true;
}

void StormVmuCore::exportVmuFlash(uint8_t* out128Kb) const {
    if (out128Kb) {
        std::memcpy(out128Kb, flash_.data(), kFlashSize);
    }
}

bool StormVmuCore::importVmuFlash(const uint8_t* in128Kb) {
    if (!in128Kb) {
        return false;
    }
    std::memcpy(flash_.data(), in128Kb, kFlashSize);
    dirtyBlocks_.fill(0);
    return true;
}

bool StormVmuCore::syncBlock(uint16_t blockIndex, uint8_t* ioBlock512, bool writeToVmu) {
    if (!ioBlock512 || blockIndex >= kBlockCount) {
        return false;
    }
    uint8_t* slot = flash_.data() + static_cast<size_t>(blockIndex) * kBlockSize;
    if (writeToVmu) {
        std::memcpy(slot, ioBlock512, kBlockSize);
        dirtyBlocks_[blockIndex] = 1;
    } else {
        std::memcpy(ioBlock512, slot, kBlockSize);
        dirtyBlocks_[blockIndex] = 0;
    }
    return true;
}

bool StormVmuCore::isBlockDirty(uint16_t blockIndex) const {
    return (blockIndex < kBlockCount) && (dirtyBlocks_[blockIndex] != 0);
}

void StormVmuCore::clearBlockDirty(uint16_t blockIndex) {
    if (blockIndex < kBlockCount) {
        dirtyBlocks_[blockIndex] = 0;
    }
}

void StormVmuCore::clearAllDirtyBlocks() {
    dirtyBlocks_.fill(0);
}

} // namespace storm::vmu
