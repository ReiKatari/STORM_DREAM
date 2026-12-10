#include "storm_hikaru_bridge.hpp"

#include <algorithm>
#include <array>
#include <cctype>
#include <cstring>
#include <fstream>

namespace storm::hikaru {

namespace {

uint16_t readLe16(const uint8_t* p) {
    return static_cast<uint16_t>(p[0]) | (static_cast<uint16_t>(p[1]) << 8);
}

uint32_t readLe32(const uint8_t* p) {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}

void writeLe16(std::vector<uint8_t>& buf, uint16_t v) {
    buf.push_back(static_cast<uint8_t>(v & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 8) & 0xFFu));
}

void writeLe32(std::vector<uint8_t>& buf, uint32_t v) {
    buf.push_back(static_cast<uint8_t>(v & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 8) & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 16) & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 24) & 0xFFu));
}

std::string toLowerStr(std::string s) {
    for (char& ch : s) {
        ch = static_cast<char>(std::tolower(static_cast<unsigned char>(ch)));
    }
    return s;
}

// RFC 1951 BitReader & Huffman Decoder
struct BitReader {
    const uint8_t* data = nullptr;
    size_t size = 0;
    size_t bytePos = 0;
    uint32_t bitBuf = 0;
    uint32_t bitCount = 0;

    bool ensure(uint32_t n) {
        while (bitCount < n) {
            if (bytePos >= size) {
                return false;
            }
            bitBuf |= static_cast<uint32_t>(data[bytePos++]) << bitCount;
            bitCount += 8u;
        }
        return true;
    }

    bool readBits(uint32_t n, uint32_t& out) {
        if (n == 0) {
            out = 0;
            return true;
        }
        if (!ensure(n)) {
            return false;
        }
        out = bitBuf & ((1u << n) - 1u);
        bitBuf >>= n;
        bitCount -= n;
        return true;
    }

    void alignByte() {
        const uint32_t skip = bitCount & 7u;
        bitBuf >>= skip;
        bitCount -= skip;
    }

    bool readAlignedBytes(uint8_t* dst, size_t n) {
        alignByte();
        for (size_t i = 0; i < n; ++i) {
            uint32_t b = 0;
            if (!readBits(8u, b)) {
                return false;
            }
            dst[i] = static_cast<uint8_t>(b);
        }
        return true;
    }
};

struct HuffTable {
    static constexpr int kMaxBits = 15;
    std::array<int, kMaxBits + 1> count{};
    std::vector<int> symbols;

    bool build(const int* lengths, int numSyms) {
        count.fill(0);
        for (int i = 0; i < numSyms; ++i) {
            if (lengths[i] < 0 || lengths[i] > kMaxBits) {
                return false;
            }
            if (lengths[i] > 0) {
                count[lengths[i]]++;
            }
        }
        int left = 1;
        for (int len = 1; len <= kMaxBits; ++len) {
            left <<= 1;
            left -= count[len];
            if (left < 0) {
                return false;
            }
        }
        std::array<int, kMaxBits + 1> offs{};
        for (int len = 1; len < kMaxBits; ++len) {
            offs[len + 1] = offs[len] + count[len];
        }
        symbols.assign(numSyms, 0);
        for (int sym = 0; sym < numSyms; ++sym) {
            if (lengths[sym] != 0) {
                symbols[offs[lengths[sym]]++] = sym;
            }
        }
        return true;
    }

    bool decode(BitReader& br, int& outSym) const {
        int code = 0;
        int first = 0;
        int index = 0;
        for (int len = 1; len <= kMaxBits; ++len) {
            uint32_t bit = 0;
            if (!br.readBits(1u, bit)) {
                return false;
            }
            code |= static_cast<int>(bit);
            const int cnt = count[len];
            if (code - cnt < first) {
                outSym = symbols[index + (code - first)];
                return true;
            }
            index += cnt;
            first += cnt;
            first <<= 1;
            code <<= 1;
        }
        return false;
    }
};

bool decodeBlockSymbols(BitReader& br, const HuffTable& litLenTable, const HuffTable& distTable, std::vector<uint8_t>& out) {
    static constexpr int kLenBase[29] = {
        3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31,
        35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258
    };
    static constexpr uint32_t kLenExtra[29] = {
        0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2,
        3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0
    };
    static constexpr int kDistBase[30] = {
        1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193,
        257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577
    };
    static constexpr uint32_t kDistExtra[30] = {
        0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6,
        7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13
    };

    for (;;) {
        int sym = 0;
        if (!litLenTable.decode(br, sym)) {
            return false;
        }
        if (sym < 256) {
            out.push_back(static_cast<uint8_t>(sym));
        } else if (sym == 256) {
            return true;
        } else {
            const int lenIdx = sym - 257;
            if (lenIdx < 0 || lenIdx >= 29) {
                return false;
            }
            uint32_t extra = 0;
            if (!br.readBits(kLenExtra[lenIdx], extra)) {
                return false;
            }
            const size_t matchLen = static_cast<size_t>(kLenBase[lenIdx] + extra);

            int dSym = 0;
            if (!distTable.decode(br, dSym) || dSym < 0 || dSym >= 30) {
                return false;
            }
            uint32_t dExtra = 0;
            if (!br.readBits(kDistExtra[dSym], dExtra)) {
                return false;
            }
            const size_t dist = static_cast<size_t>(kDistBase[dSym] + dExtra);
            if (dist == 0 || dist > out.size()) {
                return false;
            }
            for (size_t i = 0; i < matchLen; ++i) {
                const uint8_t b = out[out.size() - dist];
                out.push_back(b);
            }
        }
    }
}

void buildFixedTables(HuffTable& litLen, HuffTable& dist) {
    std::array<int, 288> lengths{};
    for (int i = 0; i <= 143; ++i) lengths[i] = 8;
    for (int i = 144; i <= 255; ++i) lengths[i] = 9;
    for (int i = 256; i <= 279; ++i) lengths[i] = 7;
    for (int i = 280; i <= 287; ++i) lengths[i] = 8;
    litLen.build(lengths.data(), 288);

    std::array<int, 32> distLengths{};
    distLengths.fill(5);
    dist.build(distLengths.data(), 32);
}

bool decodeDynamicTables(BitReader& br, HuffTable& litLen, HuffTable& dist) {
    static constexpr int kOrder[19] = {
        16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15
    };
    uint32_t hlit = 0, hdist = 0, hclen = 0;
    if (!br.readBits(5u, hlit) || !br.readBits(5u, hdist) || !br.readBits(4u, hclen)) {
        return false;
    }
    const int numLit = static_cast<int>(hlit) + 257;
    const int numDist = static_cast<int>(hdist) + 1;
    const int numCodeLen = static_cast<int>(hclen) + 4;
    if (numLit > 286 || numDist > 30) {
        return false;
    }

    std::array<int, 19> codeLens{};
    for (int i = 0; i < numCodeLen; ++i) {
        uint32_t v = 0;
        if (!br.readBits(3u, v)) {
            return false;
        }
        codeLens[kOrder[i]] = static_cast<int>(v);
    }

    HuffTable codeLenTable;
    if (!codeLenTable.build(codeLens.data(), 19)) {
        return false;
    }

    std::vector<int> allLens(static_cast<size_t>(numLit + numDist), 0);
    int idx = 0;
    while (idx < numLit + numDist) {
        int sym = 0;
        if (!codeLenTable.decode(br, sym)) {
            return false;
        }
        if (sym < 16) {
            allLens[idx++] = sym;
        } else {
            int repeat = 0;
            int val = 0;
            uint32_t extra = 0;
            if (sym == 16) {
                if (idx == 0 || !br.readBits(2u, extra)) return false;
                val = allLens[idx - 1];
                repeat = 3 + static_cast<int>(extra);
            } else if (sym == 17) {
                if (!br.readBits(3u, extra)) return false;
                val = 0;
                repeat = 3 + static_cast<int>(extra);
            } else if (sym == 18) {
                if (!br.readBits(7u, extra)) return false;
                val = 0;
                repeat = 11 + static_cast<int>(extra);
            } else {
                return false;
            }
            if (idx + repeat > numLit + numDist) {
                return false;
            }
            for (int r = 0; r < repeat; ++r) {
                allLens[idx++] = val;
            }
        }
    }

    return litLen.build(allLens.data(), numLit) && dist.build(allLens.data() + numLit, numDist);
}

bool containsAny(const std::string& hay, std::initializer_list<const char*> needles) {
    for (const char* n : needles) {
        if (hay.find(n) != std::string::npos) {
            return true;
        }
    }
    return false;
}

bool parseInterleaveHint(const std::string& lowerName, uint8_t& outLane, uint8_t& outStride) {
    if (containsAny(lowerName, {"_even", ".even", "_u1", ".u1", ".ic1l", "_lo"})) {
        outLane = 0;
        outStride = 2;
        return true;
    }
    if (containsAny(lowerName, {"_odd", ".odd", "_u2", ".u2", ".ic1h", "_hi"})) {
        outLane = 1;
        outStride = 2;
        return true;
    }
    return false;
}

std::vector<uint8_t> combineRegionBuffers(const std::vector<std::pair<HikaruRomRegion, const std::vector<uint8_t>*>>& items) {
    // Check if any item is interleaved
    bool hasInterleave = false;
    uint32_t maxNonInterleavedEnd = 0;
    uint32_t maxInterleavedSize = 0;
    for (const auto& item : items) {
        if (item.first.interleaved && item.first.interleaveStride > 1) {
            hasInterleave = true;
            maxInterleavedSize = std::max<uint32_t>(
                maxInterleavedSize,
                static_cast<uint32_t>(item.second->size()) * item.first.interleaveStride);
        } else {
            maxNonInterleavedEnd = std::max<uint32_t>(maxNonInterleavedEnd, item.first.targetOffset + item.first.size);
        }
    }

    if (!hasInterleave) {
        std::vector<uint8_t> out(maxNonInterleavedEnd, 0xFFu);
        for (const auto& item : items) {
            if (!item.second->empty()) {
                std::memcpy(out.data() + item.first.targetOffset, item.second->data(), item.second->size());
            }
        }
        return out;
    }

    const uint32_t total = std::max(maxNonInterleavedEnd, maxInterleavedSize);
    std::vector<uint8_t> out(total, 0xFFu);
    for (const auto& item : items) {
        const auto& src = *item.second;
        if (item.first.interleaved && item.first.interleaveStride > 1) {
            const uint8_t stride = item.first.interleaveStride;
            const uint8_t lane = item.first.interleaveLane;
            for (size_t i = 0; i < src.size(); ++i) {
                const size_t dstIdx = i * stride + lane;
                if (dstIdx < out.size()) {
                    out[dstIdx] = src[i];
                }
            }
        } else if (!src.empty()) {
            std::memcpy(out.data() + item.first.targetOffset, src.data(), src.size());
        }
    }
    return out;
}

uint8_t jvsChecksum(const uint8_t* body, size_t len) {
    uint32_t sum = 0;
    for (size_t i = 0; i < len; ++i) {
        sum += body[i];
    }
    return static_cast<uint8_t>(sum & 0xFFu);
}

std::vector<uint8_t> encodeJvsFrame(uint8_t destNode, const std::vector<uint8_t>& payload) {
    std::vector<uint8_t> raw;
    raw.reserve(3u + payload.size());
    raw.push_back(destNode);
    raw.push_back(static_cast<uint8_t>(payload.size() + 1u)); // includes checksum byte
    raw.insert(raw.end(), payload.begin(), payload.end());
    const uint8_t sum = jvsChecksum(raw.data(), raw.size());
    raw.push_back(sum);

    std::vector<uint8_t> framed;
    framed.reserve(raw.size() + 4u);
    framed.push_back(0xE0u); // SYNC
    for (uint8_t b : raw) {
        if (b == 0xE0u || b == 0xD0u) {
            framed.push_back(0xD0u);
            framed.push_back(static_cast<uint8_t>(b - 1u));
        } else {
            framed.push_back(b);
        }
    }
    return framed;
}

} // namespace

uint32_t computeCrc32(const uint8_t* data, size_t size) {
    uint32_t crc = 0xFFFFFFFFu;
    for (size_t i = 0; i < size; ++i) {
        crc ^= data[i];
        for (int b = 0; b < 8; ++b) {
            const uint32_t mask = static_cast<uint32_t>(-(static_cast<int32_t>(crc & 1u)));
            crc = (crc >> 1) ^ (0xEDB88320u & mask);
        }
    }
    return ~crc;
}

bool inflateRawDeflate(const uint8_t* src, size_t srcSize, size_t expectedSize, std::vector<uint8_t>& out) {
    out.clear();
    if (expectedSize > 0) {
        out.reserve(expectedSize);
    }
    BitReader br{src, srcSize, 0, 0, 0};

    uint32_t bfinal = 0;
    do {
        uint32_t btype = 0;
        if (!br.readBits(1u, bfinal) || !br.readBits(2u, btype)) {
            return false;
        }
        if (btype == 0u) {
            uint8_t hdr[4]{};
            if (!br.readAlignedBytes(hdr, 4u)) {
                return false;
            }
            const uint16_t len = readLe16(hdr);
            const uint16_t nlen = readLe16(hdr + 2);
            if (static_cast<uint16_t>(len ^ 0xFFFFu) != nlen) {
                return false;
            }
            const size_t start = out.size();
            out.resize(start + len);
            if (!br.readAlignedBytes(out.data() + start, len)) {
                return false;
            }
        } else if (btype == 1u) {
            HuffTable litLen, dist;
            buildFixedTables(litLen, dist);
            if (!decodeBlockSymbols(br, litLen, dist, out)) {
                return false;
            }
        } else if (btype == 2u) {
            HuffTable litLen, dist;
            if (!decodeDynamicTables(br, litLen, dist) || !decodeBlockSymbols(br, litLen, dist, out)) {
                return false;
            }
        } else {
            return false;
        }
    } while (bfinal == 0u);

    return true;
}

bool readZipFromMemory(const uint8_t* zipBytes, size_t zipSize, std::vector<ZipEntryData>& outEntries, std::string* err) {
    outEntries.clear();
    if (!zipBytes || zipSize < 22u) {
        if (err) *err = "ZIP buffer too small";
        return false;
    }

    // Locate End of Central Directory (0x06054B50)
    size_t eocdOffset = SIZE_MAX;
    const size_t minSearch = (zipSize > 65557u) ? (zipSize - 65557u) : 0u;
    for (size_t pos = zipSize - 22u;; --pos) {
        if (readLe32(zipBytes + pos) == 0x06054B50u) {
            eocdOffset = pos;
            break;
        }
        if (pos == minSearch) {
            break;
        }
    }
    if (eocdOffset == SIZE_MAX) {
        if (err) *err = "ZIP EOCD signature not found";
        return false;
    }

    const uint16_t entryCount = readLe16(zipBytes + eocdOffset + 10u);
    const uint32_t cdSize = readLe32(zipBytes + eocdOffset + 12u);
    const uint32_t cdOffset = readLe32(zipBytes + eocdOffset + 16u);
    if (static_cast<uint64_t>(cdOffset) + cdSize > zipSize) {
        if (err) *err = "ZIP central directory out of bounds";
        return false;
    }

    size_t cursor = cdOffset;
    for (uint16_t i = 0; i < entryCount; ++i) {
        if (cursor + 46u > zipSize || readLe32(zipBytes + cursor) != 0x02014B50u) {
            if (err) *err = "Invalid ZIP central directory header";
            return false;
        }
        const uint16_t method = readLe16(zipBytes + cursor + 10u);
        const uint32_t crc = readLe32(zipBytes + cursor + 16u);
        const uint32_t compSize = readLe32(zipBytes + cursor + 20u);
        const uint32_t uncompSize = readLe32(zipBytes + cursor + 24u);
        const uint16_t nameLen = readLe16(zipBytes + cursor + 28u);
        const uint16_t extraLen = readLe16(zipBytes + cursor + 30u);
        const uint16_t commentLen = readLe16(zipBytes + cursor + 32u);
        const uint32_t localOff = readLe32(zipBytes + cursor + 42u);

        if (cursor + 46u + nameLen + extraLen + commentLen > zipSize) {
            if (err) *err = "Truncated ZIP central directory entry";
            return false;
        }
        std::string name(reinterpret_cast<const char*>(zipBytes + cursor + 46u), nameLen);
        cursor += 46u + nameLen + extraLen + commentLen;

        // Skip directory entries
        if (!name.empty() && name.back() == '/') {
            continue;
        }
        if (localOff + 30u > zipSize || readLe32(zipBytes + localOff) != 0x04034B50u) {
            if (err) *err = "Invalid local file header for " + name;
            return false;
        }
        const uint16_t lNameLen = readLe16(zipBytes + localOff + 26u);
        const uint16_t lExtraLen = readLe16(zipBytes + localOff + 28u);
        const size_t dataStart = static_cast<size_t>(localOff) + 30u + lNameLen + lExtraLen;
        if (dataStart + compSize > zipSize) {
            if (err) *err = "Compressed data out of bounds for " + name;
            return false;
        }

        ZipEntryData entry;
        entry.filename = name;
        entry.compressionMethod = method;
        entry.crc32 = crc;
        entry.compressedSize = compSize;
        entry.uncompressedSize = uncompSize;

        if (method == 0u) {
            entry.data.assign(zipBytes + dataStart, zipBytes + dataStart + compSize);
        } else if (method == 8u) {
            if (!inflateRawDeflate(zipBytes + dataStart, compSize, uncompSize, entry.data)) {
                if (err) *err = "Deflate decompression failed for " + name;
                return false;
            }
        } else {
            if (err) *err = "Unsupported ZIP compression method for " + name;
            return false;
        }

        const uint32_t actualCrc = computeCrc32(entry.data.data(), entry.data.size());
        if (actualCrc != entry.crc32) {
            if (err) *err = "CRC32 mismatch for " + name;
            return false;
        }
        outEntries.push_back(std::move(entry));
    }

    return true;
}

bool readZipFromFile(const std::string& path, std::vector<ZipEntryData>& outEntries, std::string* err) {
    std::ifstream ifs(path, std::ios::binary | std::ios::ate);
    if (!ifs.is_open()) {
        if (err) *err = "Failed to open ZIP file: " + path;
        return false;
    }
    const auto sz = static_cast<size_t>(ifs.tellg());
    if (sz == 0) {
        if (err) *err = "Empty ZIP file: " + path;
        return false;
    }
    ifs.seekg(0, std::ios::beg);
    std::vector<uint8_t> buf(sz);
    if (!ifs.read(reinterpret_cast<char*>(buf.data()), static_cast<std::streamsize>(sz))) {
        if (err) *err = "Failed to read ZIP file: " + path;
        return false;
    }
    return readZipFromMemory(buf.data(), buf.size(), outEntries, err);
}

std::vector<uint8_t> buildStoreZip(const std::vector<std::pair<std::string, std::vector<uint8_t>>>& files) {
    std::vector<uint8_t> out;
    struct CdRecord {
        std::string name;
        uint32_t crc;
        uint32_t size;
        uint32_t localOffset;
    };
    std::vector<CdRecord> records;
    records.reserve(files.size());

    for (const auto& f : files) {
        const uint32_t offset = static_cast<uint32_t>(out.size());
        const uint32_t crc = computeCrc32(f.second.data(), f.second.size());
        const uint32_t sz = static_cast<uint32_t>(f.second.size());
        const uint16_t nameLen = static_cast<uint16_t>(f.first.size());

        // Local file header
        writeLe32(out, 0x04034B50u);
        writeLe16(out, 20u); // version needed
        writeLe16(out, 0u);  // flags
        writeLe16(out, 0u);  // store
        writeLe16(out, 0u);  // mod time
        writeLe16(out, 0u);  // mod date
        writeLe32(out, crc);
        writeLe32(out, sz);
        writeLe32(out, sz);
        writeLe16(out, nameLen);
        writeLe16(out, 0u);
        out.insert(out.end(), f.first.begin(), f.first.end());
        out.insert(out.end(), f.second.begin(), f.second.end());

        records.push_back({f.first, crc, sz, offset});
    }

    const uint32_t cdStart = static_cast<uint32_t>(out.size());
    for (const auto& rec : records) {
        writeLe32(out, 0x02014B50u);
        writeLe16(out, 20u);
        writeLe16(out, 20u);
        writeLe16(out, 0u);
        writeLe16(out, 0u);
        writeLe16(out, 0u);
        writeLe16(out, 0u);
        writeLe32(out, rec.crc);
        writeLe32(out, rec.size);
        writeLe32(out, rec.size);
        writeLe16(out, static_cast<uint16_t>(rec.name.size()));
        writeLe16(out, 0u);
        writeLe16(out, 0u);
        writeLe16(out, 0u);
        writeLe16(out, 0u);
        writeLe32(out, 0u);
        writeLe32(out, rec.localOffset);
        out.insert(out.end(), rec.name.begin(), rec.name.end());
    }
    const uint32_t cdSize = static_cast<uint32_t>(out.size()) - cdStart;

    // EOCD
    writeLe32(out, 0x06054B50u);
    writeLe16(out, 0u);
    writeLe16(out, 0u);
    writeLe16(out, static_cast<uint16_t>(records.size()));
    writeLe16(out, static_cast<uint16_t>(records.size()));
    writeLe32(out, cdSize);
    writeLe32(out, cdStart);
    writeLe16(out, 0u);

    return out;
}

HikaruRegionType StormHikaruBridge::classifyRegion(const std::string& entryName) {
    const std::string lower = toLowerStr(entryName);
    if (containsAny(lower, {"mie", "315-", "jvs"})) {
        return HikaruRegionType::MieMcu;
    }
    if (containsAny(lower, {"aica", "snd", "wave", "sound", "pcm"})) {
        return HikaruRegionType::AicaSound;
    }
    if (containsAny(lower, {"fls", "flash"})) {
        return HikaruRegionType::FlashBank;
    }
    if (containsAny(lower, {"epr-", "boot", "bios", ".ic9", ".ic27"})) {
        return HikaruRegionType::BootEprom;
    }
    if (containsAny(lower, {"mpr-", "prog", "main", ".ic", ".u", ".rom", ".bin"})) {
        return HikaruRegionType::MainProgramMask;
    }
    return HikaruRegionType::Unknown;
}

std::string StormHikaruBridge::extractIcLabel(const std::string& entryName) {
    const std::string lower = toLowerStr(entryName);
    const size_t icPos = lower.rfind(".ic");
    if (icPos != std::string::npos) {
        return lower.substr(icPos + 1);
    }
    const size_t uPos = lower.rfind(".u");
    if (uPos != std::string::npos) {
        return lower.substr(uPos + 1);
    }
    return entryName;
}

bool StormHikaruBridge::validateBiosZip(const uint8_t* biosZipBytes, size_t size, HikaruBootDescriptor& outDesc) {
    std::vector<ZipEntryData> entries;
    std::string err;
    if (!readZipFromMemory(biosZipBytes, size, entries, &err)) {
        outDesc.biosValid = false;
        outDesc.diagnostic = "hikaru.zip parse failed: " + err;
        return false;
    }

    std::vector<std::pair<HikaruRomRegion, const std::vector<uint8_t>*>> bootParts;
    std::vector<std::pair<HikaruRomRegion, const std::vector<uint8_t>*>> mieParts;
    uint32_t bootOffset = 0;
    uint32_t mieOffset = 0;

    for (const auto& entry : entries) {
        HikaruRegionType type = classifyRegion(entry.filename);
        if (type == HikaruRegionType::Unknown || type == HikaruRegionType::MainProgramMask) {
            // Inside hikaru.zip, non-MIE EPROMs belong to the SH-4 Boot EPROM set
            type = HikaruRegionType::BootEprom;
        }
        HikaruRomRegion reg;
        reg.filename = entry.filename;
        reg.icLabel = extractIcLabel(entry.filename);
        reg.type = type;
        reg.size = static_cast<uint32_t>(entry.data.size());
        reg.crc32 = entry.crc32;
        reg.interleaved = parseInterleaveHint(toLowerStr(entry.filename), reg.interleaveLane, reg.interleaveStride);

        if (type == HikaruRegionType::MieMcu) {
            reg.targetOffset = mieOffset;
            mieOffset += reg.size;
            outDesc.regions.push_back(reg);
            mieParts.push_back({reg, &entry.data});
        } else {
            reg.targetOffset = bootOffset;
            bootOffset += reg.size;
            outDesc.regions.push_back(reg);
            bootParts.push_back({reg, &entry.data});
        }
    }

    if (bootParts.empty()) {
        outDesc.biosValid = false;
        outDesc.diagnostic = "hikaru.zip contains no boot EPROM entries";
        return false;
    }

    outDesc.biosBootRom = combineRegionBuffers(bootParts);
    if (!mieParts.empty()) {
        outDesc.mieRom = combineRegionBuffers(mieParts);
    }

    // Minimal size check: real Hikaru boot EPROMs are >= 512 bytes (up to 4 MB)
    if (outDesc.biosBootRom.size() < 256u) {
        outDesc.biosValid = false;
        outDesc.diagnostic = "hikaru.zip boot EPROM too small";
        return false;
    }

    outDesc.biosValid = true;
    outDesc.diagnostic = "Hikaru BIOS validated";
    return true;
}

bool StormHikaruBridge::validateBiosZipFile(const std::string& biosZipPath, HikaruBootDescriptor& outDesc) {
    std::ifstream ifs(biosZipPath, std::ios::binary | std::ios::ate);
    if (!ifs.is_open()) {
        outDesc.biosValid = false;
        outDesc.diagnostic = "Cannot open BIOS ZIP: " + biosZipPath;
        return false;
    }
    const auto sz = static_cast<size_t>(ifs.tellg());
    ifs.seekg(0, std::ios::beg);
    std::vector<uint8_t> buf(sz);
    if (!ifs.read(reinterpret_cast<char*>(buf.data()), static_cast<std::streamsize>(sz))) {
        outDesc.biosValid = false;
        outDesc.diagnostic = "Cannot read BIOS ZIP: " + biosZipPath;
        return false;
    }
    return validateBiosZip(buf.data(), buf.size(), outDesc);
}

bool StormHikaruBridge::buildBootDescriptor(const uint8_t* biosZipBytes, size_t biosSize,
                                            const uint8_t* gameZipBytes, size_t gameSize,
                                            const std::string& gameId,
                                            HikaruBootDescriptor& outDesc) {
    outDesc = HikaruBootDescriptor{};
    outDesc.gameId = gameId;

    if (!validateBiosZip(biosZipBytes, biosSize, outDesc)) {
        return false;
    }

    std::vector<ZipEntryData> gameEntries;
    std::string err;
    if (!readZipFromMemory(gameZipBytes, gameSize, gameEntries, &err)) {
        outDesc.gameValid = false;
        outDesc.diagnostic = "Game ROM ZIP parse failed: " + err;
        return false;
    }

    // Sort deterministically by filename so IC splits assemble in canonical order
    std::sort(gameEntries.begin(), gameEntries.end(),
              [](const ZipEntryData& a, const ZipEntryData& b) { return a.filename < b.filename; });

    std::vector<std::pair<HikaruRomRegion, const std::vector<uint8_t>*>> mainParts;
    std::vector<std::pair<HikaruRomRegion, const std::vector<uint8_t>*>> flashParts;
    std::vector<std::pair<HikaruRomRegion, const std::vector<uint8_t>*>> soundParts;
    std::vector<std::pair<HikaruRomRegion, const std::vector<uint8_t>*>> extraBootParts;

    uint32_t mainOff = 0, flashOff = 0, soundOff = 0, bootOff = static_cast<uint32_t>(outDesc.biosBootRom.size());

    for (const auto& entry : gameEntries) {
        HikaruRegionType type = classifyRegion(entry.filename);
        if (type == HikaruRegionType::Unknown) {
            type = HikaruRegionType::MainProgramMask;
        }
        HikaruRomRegion reg;
        reg.filename = entry.filename;
        reg.icLabel = extractIcLabel(entry.filename);
        reg.type = type;
        reg.size = static_cast<uint32_t>(entry.data.size());
        reg.crc32 = entry.crc32;
        reg.interleaved = parseInterleaveHint(toLowerStr(entry.filename), reg.interleaveLane, reg.interleaveStride);

        switch (type) {
        case HikaruRegionType::BootEprom:
            reg.targetOffset = bootOff;
            bootOff += reg.size;
            extraBootParts.push_back({reg, &entry.data});
            break;
        case HikaruRegionType::FlashBank:
            reg.targetOffset = flashOff;
            flashOff += reg.size;
            flashParts.push_back({reg, &entry.data});
            break;
        case HikaruRegionType::AicaSound:
            reg.targetOffset = soundOff;
            soundOff += reg.size;
            soundParts.push_back({reg, &entry.data});
            break;
        case HikaruRegionType::MainProgramMask:
        default:
            reg.targetOffset = mainOff;
            mainOff += reg.size;
            mainParts.push_back({reg, &entry.data});
            break;
        }
        outDesc.regions.push_back(reg);
    }

    if (mainParts.empty() && flashParts.empty()) {
        outDesc.gameValid = false;
        outDesc.diagnostic = "Game ROM ZIP contains no main program or flash ROMs";
        return false;
    }

    outDesc.mainProgramRom = combineRegionBuffers(mainParts);
    outDesc.flashRom = combineRegionBuffers(flashParts);
    outDesc.soundRom = combineRegionBuffers(soundParts);
    if (!extraBootParts.empty()) {
        auto extraBoot = combineRegionBuffers(extraBootParts);
        outDesc.biosBootRom.insert(outDesc.biosBootRom.end(), extraBoot.begin(), extraBoot.end());
    }

    outDesc.gameValid = true;
    outDesc.diagnostic = "Hikaru BIOS + game set validated (" + std::to_string(outDesc.regions.size()) + " IC regions)";
    return true;
}

bool StormHikaruBridge::buildBootDescriptorFromFiles(const std::string& biosZipPath,
                                                     const std::string& gameZipPath,
                                                     const std::string& gameId,
                                                     HikaruBootDescriptor& outDesc) {
    auto readAll = [](const std::string& path, std::vector<uint8_t>& dst) -> bool {
        std::ifstream ifs(path, std::ios::binary | std::ios::ate);
        if (!ifs.is_open()) return false;
        const auto sz = static_cast<size_t>(ifs.tellg());
        ifs.seekg(0, std::ios::beg);
        dst.resize(sz);
        return static_cast<bool>(ifs.read(reinterpret_cast<char*>(dst.data()), static_cast<std::streamsize>(sz)));
    };
    std::vector<uint8_t> biosBytes, gameBytes;
    if (!readAll(biosZipPath, biosBytes) || !readAll(gameZipPath, gameBytes)) {
        outDesc.diagnostic = "Failed to open BIOS or game ZIP file";
        return false;
    }
    return buildBootDescriptor(biosBytes.data(), biosBytes.size(),
                               gameBytes.data(), gameBytes.size(),
                               gameId, outDesc);
}

void JvsInputMapper::reset() {
    state_ = HikaruInputState{};
    prevCoin1_ = false;
    prevCoin2_ = false;
    coinCounts_ = {0, 0};
    nodeAddr_ = 0xFFu;
}

void JvsInputMapper::updateInput(const HikaruInputState& state) {
    if (state.coin1 && !prevCoin1_) {
        coinCounts_[0] = static_cast<uint16_t>((coinCounts_[0] + 1u) & 0x3FFFu);
    }
    if (state.coin2 && !prevCoin2_) {
        coinCounts_[1] = static_cast<uint16_t>((coinCounts_[1] + 1u) & 0x3FFFu);
    }
    prevCoin1_ = state.coin1;
    prevCoin2_ = state.coin2;
    state_ = state;
}

uint16_t JvsInputMapper::coinCount(uint8_t slot) const {
    return (slot < 2u) ? coinCounts_[slot] : 0u;
}

std::vector<uint8_t> JvsInputMapper::encodeSwitchReport(uint8_t playerCount, uint8_t bytesPerPlayer) const {
    std::vector<uint8_t> out;
    uint8_t systemByte = 0u;
    if (state_.testButton) systemByte |= 0x80u;
    if (state_.tilt) systemByte |= 0x40u;
    out.push_back(systemByte);

    const uint8_t pCount = std::min<uint8_t>(playerCount, 2u);
    for (uint8_t p = 0; p < pCount; ++p) {
        const auto& pl = state_.players[p];
        uint8_t b0 = 0u;
        if (pl.start) b0 |= 0x80u;
        if (p == 0 && state_.serviceButton) b0 |= 0x40u;
        if (pl.up) b0 |= 0x20u;
        if (pl.down) b0 |= 0x10u;
        if (pl.left) b0 |= 0x08u;
        if (pl.right) b0 |= 0x04u;
        if (pl.buttons[0]) b0 |= 0x02u;
        if (pl.buttons[1]) b0 |= 0x01u;
        out.push_back(b0);

        if (bytesPerPlayer >= 2u) {
            uint8_t b1 = 0u;
            if (pl.buttons[2]) b1 |= 0x80u;
            if (pl.buttons[3]) b1 |= 0x40u;
            if (pl.buttons[4]) b1 |= 0x20u;
            if (pl.buttons[5]) b1 |= 0x10u;
            out.push_back(b1);
        }
        for (uint8_t extra = 2u; extra < bytesPerPlayer; ++extra) {
            out.push_back(0u);
        }
    }
    return out;
}

std::vector<uint8_t> JvsInputMapper::encodeCoinReport(uint8_t slotCount) const {
    std::vector<uint8_t> out;
    const uint8_t slots = std::min<uint8_t>(slotCount, 2u);
    for (uint8_t s = 0; s < slots; ++s) {
        const uint16_t cnt = coinCounts_[s] & 0x3FFFu;
        out.push_back(static_cast<uint8_t>((cnt >> 8) & 0x3Fu));
        out.push_back(static_cast<uint8_t>(cnt & 0xFFu));
    }
    return out;
}

std::vector<uint8_t> JvsInputMapper::encodeAnalogReport(uint8_t channelCount) const {
    std::vector<uint8_t> out;
    const uint8_t ch = std::min<uint8_t>(channelCount, 4u);
    for (uint8_t c = 0; c < ch; ++c) {
        const uint16_t val = state_.analog[c];
        out.push_back(static_cast<uint8_t>((val >> 8) & 0xFFu));
        out.push_back(static_cast<uint8_t>(val & 0xFFu));
    }
    return out;
}

std::vector<uint8_t> JvsInputMapper::processJvsFrame(const uint8_t* frame, size_t len) {
    if (!frame || len < 4u || frame[0] != 0xE0u) {
        return {};
    }
    // Unstuff 0xD0 escape sequences
    std::vector<uint8_t> raw;
    for (size_t i = 1; i < len; ++i) {
        if (frame[i] == 0xD0u && i + 1 < len) {
            raw.push_back(static_cast<uint8_t>(frame[++i] + 1u));
        } else {
            raw.push_back(frame[i]);
        }
    }
    if (raw.size() < 4u) {
        return {};
    }
    const uint8_t targetNode = raw[0];
    const uint8_t byteCount = raw[1];
    if (static_cast<size_t>(byteCount) + 2u != raw.size()) {
        return {};
    }
    const uint8_t expectedSum = jvsChecksum(raw.data(), raw.size() - 1u);
    if (expectedSum != raw.back()) {
        return {};
    }
    if (targetNode != 0xFFu && targetNode != nodeAddr_) {
        return {};
    }

    std::vector<uint8_t> resp;
    resp.push_back(0x01u); // Status: normal

    size_t idx = 2u;
    const size_t cmdEnd = raw.size() - 1u;
    while (idx < cmdEnd) {
        const uint8_t cmd = raw[idx++];
        if (cmd == 0xF0u && idx < cmdEnd) {
            // Reset
            idx++; // arg 0xD9
            nodeAddr_ = 0xFFu;
            return {}; // Reset does not send a reply on JVS bus
        } else if (cmd == 0xF1u && idx < cmdEnd) {
            // Set address
            nodeAddr_ = raw[idx++];
            resp.push_back(0x01u);
        } else if (cmd == 0x10u) {
            // I/O ID string
            resp.push_back(0x01u);
            const char id[] = "SEGA ENTERPRISES,LTD.;I/O BD JVS;837-13551;Ver1.00";
            resp.insert(resp.end(), id, id + sizeof(id)); // includes NUL
        } else if (cmd == 0x11u) {
            resp.push_back(0x01u);
            resp.push_back(0x13u); // Cmd rev 1.3
        } else if (cmd == 0x12u) {
            resp.push_back(0x01u);
            resp.push_back(0x30u); // JVS rev 3.0
        } else if (cmd == 0x13u) {
            resp.push_back(0x01u);
            resp.push_back(0x10u); // Comm ver 1.0
        } else if (cmd == 0x20u && idx + 1 < cmdEnd) {
            const uint8_t players = raw[idx++];
            const uint8_t bytesPerPlayer = raw[idx++];
            resp.push_back(0x01u);
            const auto sw = encodeSwitchReport(players, bytesPerPlayer);
            resp.insert(resp.end(), sw.begin(), sw.end());
        } else if (cmd == 0x21u && idx < cmdEnd) {
            const uint8_t slots = raw[idx++];
            resp.push_back(0x01u);
            const auto coins = encodeCoinReport(slots);
            resp.insert(resp.end(), coins.begin(), coins.end());
        } else if (cmd == 0x22u && idx < cmdEnd) {
            const uint8_t channels = raw[idx++];
            resp.push_back(0x01u);
            const auto analog = encodeAnalogReport(channels);
            resp.insert(resp.end(), analog.begin(), analog.end());
        } else if (cmd == 0x30u && idx + 2 < cmdEnd) {
            const uint8_t slot = raw[idx++];
            const uint16_t sub = static_cast<uint16_t>((static_cast<uint16_t>(raw[idx]) << 8) | raw[idx + 1]);
            idx += 2;
            if (slot >= 1u && slot <= 2u) {
                auto& c = coinCounts_[slot - 1u];
                c = (c >= sub) ? static_cast<uint16_t>(c - sub) : 0u;
            }
            resp.push_back(0x01u);
        } else {
            resp.push_back(0x02u); // Unsupported command
            break;
        }
    }

    return encodeJvsFrame(0x00u, resp);
}

} // namespace storm::hikaru
