#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <string>
#include <vector>

namespace storm::hikaru {

enum class HikaruRegionType : uint8_t {
    BootEprom = 0,
    MainProgramMask = 1,
    FlashBank = 2,
    AicaSound = 3,
    MieMcu = 4,
    Unknown = 5
};

struct ZipEntryData {
    std::string filename;
    uint16_t compressionMethod = 0;
    uint32_t crc32 = 0;
    uint32_t compressedSize = 0;
    uint32_t uncompressedSize = 0;
    std::vector<uint8_t> data;
};

struct HikaruRomRegion {
    std::string filename;
    std::string icLabel;
    HikaruRegionType type = HikaruRegionType::Unknown;
    uint32_t targetOffset = 0;
    uint32_t size = 0;
    uint32_t crc32 = 0;
    bool interleaved = false;
    uint8_t interleaveLane = 0;
    uint8_t interleaveStride = 1;
};

struct HikaruBootDescriptor {
    std::string gameId;
    bool biosValid = false;
    bool gameValid = false;
    std::string diagnostic;

    uint32_t sh4EntryPoint = 0xA0000000u;
    uint32_t sh4MainLoadAddr = 0x8C000000u;
    uint32_t aicaLoadAddr = 0x00800000u;

    std::vector<uint8_t> biosBootRom;
    std::vector<uint8_t> mainProgramRom;
    std::vector<uint8_t> flashRom;
    std::vector<uint8_t> soundRom;
    std::vector<uint8_t> mieRom;
    std::vector<HikaruRomRegion> regions;
};

struct HikaruPlayerInput {
    bool start = false;
    bool up = false;
    bool down = false;
    bool left = false;
    bool right = false;
    std::array<bool, 6> buttons{};
};

struct HikaruInputState {
    bool testButton = false;
    bool serviceButton = false;
    bool coin1 = false;
    bool coin2 = false;
    bool tilt = false;
    std::array<HikaruPlayerInput, 2> players{};
    std::array<uint16_t, 4> analog{0x8000u, 0x8000u, 0x8000u, 0x8000u};
};

// Clean-room ZIP & RFC 1951 Inflate + CRC32 helpers
uint32_t computeCrc32(const uint8_t* data, size_t size);
bool inflateRawDeflate(const uint8_t* src, size_t srcSize, size_t expectedSize, std::vector<uint8_t>& out);
bool readZipFromMemory(const uint8_t* zipBytes, size_t zipSize, std::vector<ZipEntryData>& outEntries, std::string* err = nullptr);
bool readZipFromFile(const std::string& path, std::vector<ZipEntryData>& outEntries, std::string* err = nullptr);

// Builds an uncompressed (Store) ZIP archive in memory (useful for tests/packaging)
std::vector<uint8_t> buildStoreZip(const std::vector<std::pair<std::string, std::vector<uint8_t>>>& files);

// Hikaru ROM-set & BIOS validator/unpacker
class StormHikaruBridge {
public:
    static bool validateBiosZip(const uint8_t* biosZipBytes, size_t size, HikaruBootDescriptor& outDesc);
    static bool validateBiosZipFile(const std::string& biosZipPath, HikaruBootDescriptor& outDesc);

    static bool buildBootDescriptor(const uint8_t* biosZipBytes, size_t biosSize,
                                    const uint8_t* gameZipBytes, size_t gameSize,
                                    const std::string& gameId,
                                    HikaruBootDescriptor& outDesc);

    static bool buildBootDescriptorFromFiles(const std::string& biosZipPath,
                                             const std::string& gameZipPath,
                                             const std::string& gameId,
                                             HikaruBootDescriptor& outDesc);

    static HikaruRegionType classifyRegion(const std::string& entryName);
    static std::string extractIcLabel(const std::string& entryName);
};

// Sega JVS I/O Node emulator for Hikaru Coin/Test/Service + 6-button + analog inputs
class JvsInputMapper {
public:
    JvsInputMapper() = default;

    void reset();
    void updateInput(const HikaruInputState& state);

    uint16_t coinCount(uint8_t slot) const;
    uint8_t nodeAddress() const { return nodeAddr_; }
    const HikaruInputState& currentState() const { return state_; }

    // Encodes raw JVS payload (without sync/checksum) for switch/coin/analog
    std::vector<uint8_t> encodeSwitchReport(uint8_t playerCount = 2, uint8_t bytesPerPlayer = 2) const;
    std::vector<uint8_t> encodeCoinReport(uint8_t slotCount = 2) const;
    std::vector<uint8_t> encodeAnalogReport(uint8_t channelCount = 4) const;

    // Processes an incoming JVS frame (starting with 0xE0) and returns framed JVS response
    std::vector<uint8_t> processJvsFrame(const uint8_t* frame, size_t len);

private:
    HikaruInputState state_{};
    bool prevCoin1_ = false;
    bool prevCoin2_ = false;
    std::array<uint16_t, 2> coinCounts_{0, 0};
    uint8_t nodeAddr_ = 0xFFu;
};

// Renders a 640x480 interactive SH-4 / BIOS / IC ROM / JVS cabinet telemetry frame
void renderHikaruTelemetryFrame(const HikaruBootDescriptor& desc,
                                const JvsInputMapper& jvs,
                                uint64_t frameCounter,
                                uint32_t* outRgba640x480);

} // namespace storm::hikaru
