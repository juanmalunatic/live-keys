#include "livekeys/demo_soundfont.h"

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <fstream>
#include <vector>

namespace {

using Bytes = std::vector<uint8_t>;

void u16(Bytes& b, int v) {
    b.push_back(static_cast<uint8_t>(v));
    b.push_back(static_cast<uint8_t>(v >> 8));
}
void u32(Bytes& b, uint32_t v) {
    u16(b, static_cast<int>(v & 0xFFFF));
    u16(b, static_cast<int>(v >> 16));
}
void name(Bytes& b, const std::string& s) {
    for (size_t i = 0; i < 20; ++i) b.push_back(i < s.size() ? static_cast<uint8_t>(s[i]) : 0);
}
void append(Bytes& b, const Bytes& other) { b.insert(b.end(), other.begin(), other.end()); }

Bytes chunk(const char* id, const Bytes& body) {
    Bytes b(id, id + 4);
    u32(b, static_cast<uint32_t>(body.size()));
    append(b, body);
    if (body.size() % 2) b.push_back(0);
    return b;
}
Bytes list(const char* type, const std::vector<Bytes>& chunks) {
    Bytes body(type, type + 4);
    for (const Bytes& c : chunks) append(body, c);
    return chunk("LIST", body);
}

constexpr int kLength = 4400, kLoopStart = 1000, kLoopEnd = 4000;
constexpr int kGap = 46;  // Ceros que SF2 exige tras cada muestra.

struct Preset { const char* name; int pan; int wave; };
constexpr Preset kPresets[] = {{"Seno", 0, 0}, {"Izquierda", -500, 0}, {"Derecha", 500, 0},
                               {"Organo", 0, 1}, {"Sierra", 0, 2}, {"Cuadrada", 0, 3}};
constexpr int kPresetCount = 6;
constexpr int kWaveCount = 4;

double harmonic(int wave, int h) {
    switch (wave) {
        case 0: return h == 1 ? 1.0 : 0.0;
        case 1: return h == 1 ? 1.0 : h == 2 ? 0.7 : h == 3 ? 0.5 : h == 4 ? 0.4 : h == 8 ? 0.2 : 0.0;
        case 2: return h <= 20 ? 1.0 / h : 0.0;
        default: return h <= 20 && h % 2 ? 1.0 / h : 0.0;
    }
}

// Cada onda se repite cada 100 muestras.
std::vector<double> period(int wave) {
    std::vector<double> p(100);
    double peak = 0.0;
    for (int i = 0; i < 100; ++i) {
        for (int h = 1; h <= 20; ++h) p[i] += harmonic(wave, h) * std::sin(2.0 * 3.14159265358979 * h * i / 100.0);
        peak = std::max(peak, std::fabs(p[i]));
    }
    for (double& v : p) v /= peak;
    return p;
}

}  // namespace

namespace livekeys {

bool writeDemoSoundFont(const std::string& path) {
    Bytes ifil, smpl;
    u16(ifil, 2);
    u16(ifil, 1);
    for (int w = 0; w < kWaveCount; ++w) {
        const std::vector<double> p = period(w);
        for (int i = 0; i < kLength; ++i) u16(smpl, static_cast<int>(std::lround(16000.0 * p[i % 100])));
        for (int i = 0; i < kGap; ++i) u16(smpl, 0);
    }

    Bytes phdr, pbag, pmod(10, 0), pgen, inst, ibag, imod(10, 0), igen, shdr;
    for (int p = 0; p < kPresetCount; ++p) {
        name(phdr, kPresets[p].name);
        u16(phdr, p); u16(phdr, 0); u16(phdr, p);
        u32(phdr, 0); u32(phdr, 0); u32(phdr, 0);
        u16(pbag, p); u16(pbag, 0);
        u16(pgen, 41); u16(pgen, p);               // instrument

        name(inst, kPresets[p].name); u16(inst, p);
        u16(ibag, p * 4); u16(ibag, 0);
        u16(igen, 17); u16(igen, kPresets[p].pan);         // pan
        u16(igen, 38); u16(igen, -3986);           // releaseVolEnv, ~0.1 s
        u16(igen, 54); u16(igen, 1);               // bucle continuo
        u16(igen, 53); u16(igen, kPresets[p].wave);               // sampleID, siempre al final
    }
    name(phdr, "EOP"); u16(phdr, 0); u16(phdr, 0); u16(phdr, kPresetCount);
    u32(phdr, 0); u32(phdr, 0); u32(phdr, 0);
    u16(pbag, kPresetCount); u16(pbag, 0);
    u32(pgen, 0);
    name(inst, "EOI"); u16(inst, kPresetCount);
    u16(ibag, kPresetCount * 4); u16(ibag, 0);
    u32(igen, 0);

    for (int w = 0; w < kWaveCount; ++w) {
        const uint32_t start = static_cast<uint32_t>(w * (kLength + kGap));
        name(shdr, "Onda");
        u32(shdr, start); u32(shdr, start + kLength);
        u32(shdr, start + kLoopStart); u32(shdr, start + kLoopEnd); u32(shdr, 44000);
        shdr.push_back(69); shdr.push_back(0); u16(shdr, 0); u16(shdr, 1);
    }
    name(shdr, "EOS");
    shdr.resize((kWaveCount + 1) * 46, 0);

    const Bytes text = {'L', 'K', 0, 0};
    Bytes body = {'s', 'f', 'b', 'k'};
    append(body, list("INFO", {chunk("ifil", ifil), chunk("isng", text), chunk("INAM", text)}));
    append(body, list("sdta", {chunk("smpl", smpl)}));
    append(body, list("pdta", {chunk("phdr", phdr), chunk("pbag", pbag), chunk("pmod", pmod),
                               chunk("pgen", pgen), chunk("inst", inst), chunk("ibag", ibag),
                               chunk("imod", imod), chunk("igen", igen), chunk("shdr", shdr)}));
    const Bytes file = chunk("RIFF", body);

    std::ofstream out(path, std::ios::binary);
    out.write(reinterpret_cast<const char*>(file.data()), static_cast<std::streamsize>(file.size()));
    return out.good();
}

}  // namespace livekeys
