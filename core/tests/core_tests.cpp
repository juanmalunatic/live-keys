// Pruebas L0. Cada caso es un proceso de ctest: `core_tests <caso>`.
#include <atomic>
#include <cmath>
#include <cstdio>
#include <fstream>
#include <functional>
#include <initializer_list>
#include <map>
#include <random>
#include <string>
#include <thread>
#include <vector>

#include "livekeys/engine.h"
#include "livekeys/demo_soundfont.h"

using namespace livekeys;

namespace {

int failures = 0;
std::string caseName;

#define CHECK(condition)                                                     \
    do {                                                                     \
        if (!(condition)) {                                                  \
            std::printf("FALLA %s:%d: %s\n", __FILE__, __LINE__, #condition); \
            ++failures;                                                      \
        }                                                                    \
    } while (0)

constexpr float kSilence = 1e-4f;
constexpr float kAudible = 0.01f;

struct Rig {
    Engine engine;
    std::string error;

    explicit Rig(const EngineConfig& config = {}) : engine(config) {
        const std::string path = caseName + "_test.sf2";  // Uno por proceso: corren en paralelo.
        CHECK(writeDemoSoundFont(path));
        CHECK(engine.loadSoundFont(path, error));
        CHECK(engine.selectProgram(0, 0, 0));
    }
    void midi(std::initializer_list<uint8_t> bytes) { engine.handleMidi(bytes.begin(), bytes.size()); }

    std::vector<float> render(double seconds) {
        constexpr int kBlock = 192;
        const int blocks = static_cast<int>(seconds * 48000 / kBlock);
        std::vector<float> audio(static_cast<size_t>(blocks) * kBlock * 2);
        for (int b = 0; b < blocks; ++b) engine.render(&audio[static_cast<size_t>(b) * kBlock * 2], kBlock);
        return audio;
    }
    // Estado medido solo sobre el audio renderizado en esta llamada.
    EngineStatus after(double seconds) {
        engine.takeStatus();
        render(seconds);
        return engine.takeStatus();
    }
    void checkSilent() {
        render(1.0);  // Deja terminar las colas.
        const EngineStatus s = after(0.2);
        CHECK(s.heldNotes == 0);
        CHECK(!s.sustainDown);
        CHECK(s.activeVoices == 0);
        CHECK(s.peakLeft < kSilence && s.peakRight < kSilence);
    }
};

std::vector<MidiMessage> parse(std::initializer_list<uint8_t> bytes) {
    MidiParser parser;
    std::vector<MidiMessage> messages;
    MidiMessage m;
    for (uint8_t b : bytes) if (parser.push(b, m)) messages.push_back(m);
    return messages;
}

void parser() {
    auto m = parse({0x90, 60, 100, 62, 101});  // Running status.
    CHECK(m.size() == 2 && m[1].status == 0x90 && m[1].data1 == 62 && m[1].data2 == 101);
    m = parse({0x90, 0xF8, 60, 0xFE, 100});  // Reloj y active sensing intercalados.
    CHECK(m.size() == 1 && m[0].data1 == 60 && m[0].data2 == 100);
    m = parse({0xF0, 1, 2, 3, 0xF7, 5, 6, 0xC3, 7});  // SysEx, datos huérfanos, programa.
    CHECK(m.size() == 1 && m[0].type() == 0xC0 && m[0].channel() == 3 && m[0].data1 == 7);
    m = parse({12, 13, 0x80, 60, 0});  // Flujo empezado a mitad de mensaje.
    CHECK(m.size() == 1 && m[0].type() == 0x80);
}

void silence() {
    Rig r;
    const EngineStatus s = r.after(0.2);
    CHECK(s.soundFontLoaded);
    CHECK(s.framesRendered > 0);
    CHECK(s.renderErrors == 0);
    CHECK(s.peakLeft < kSilence && s.peakRight < kSilence);
    // Ni una muestra distinta de cero: el sinte no agrega ruido de fondo.
    for (float sample : r.render(0.5)) CHECK(sample == 0.0f);
}

void note() {
    Rig r;
    r.midi({0x90, 69});  // Mensaje partido entre dos lecturas.
    r.midi({100});
    EngineStatus s = r.after(0.2);
    CHECK(s.midiMessages == 1 && s.noteOns == 1 && s.heldNotes == 1);
    CHECK(s.activeVoices > 0);
    CHECK(s.peakLeft > kAudible && s.peakRight > kAudible);
    r.midi({0x90, 69, 0});
    r.checkSilent();
    for (float sample : r.render(0.5)) CHECK(sample == 0.0f);
}

void output_lost() {
    Rig r;
    r.midi({0x90, 69, 100, 0xB0, 64, 127});
    r.render(0.1);
    // Se sigue tocando durante la caída, sin que nadie renderice.
    for (int i = 0; i < 50000; ++i) {
        const auto key = static_cast<uint8_t>(30 + i % 70);
        r.midi({0x90, key, 100, 0x80, key, 0});
    }
    r.midi({0x90, 72, 100});  // Una tecla queda apretada.
    r.engine.outputStarting();
    CHECK(r.engine.takeStatus().noteOns == 50002);
    for (float sample : r.render(0.5)) CHECK(sample == 0.0f);  // Vuelve en silencio, sin golpe.
    r.midi({0x90, 60, 100});
    CHECK(r.after(0.2).peakLeft > kAudible);  // Y toca de inmediato, con el mismo tono.
    r.midi({0x80, 60, 0});
    r.checkSilent();
}

void pitch() {
    Rig r;
    r.midi({0x90, 69, 100});
    r.render(0.1);
    const std::vector<float> audio = r.render(1.0);
    int crossings = 0;
    for (size_t i = 2; i < audio.size(); i += 2) crossings += audio[i - 2] < 0 && audio[i] >= 0;
    std::printf("cruces por segundo: %d\n", crossings);
    CHECK(std::abs(crossings - 440) <= 2);
}

void sustain() {
    Rig r;
    r.midi({0xB0, 64, 127, 0x90, 60, 100, 0x80, 60, 0});
    r.render(1.0);
    EngineStatus s = r.after(0.2);
    CHECK(s.heldNotes == 0 && s.sustainDown);
    CHECK(s.peakLeft > kAudible);
    r.midi({0xB0, 64, 0});
    r.checkSilent();
}

void stereo() {
    Rig r;
    for (int program : {1, 2}) {
        CHECK(r.engine.selectProgram(0, 0, program));
        r.midi({0x90, 60, 100});
        const EngineStatus s = r.after(0.2);
        const float on = program == 1 ? s.peakLeft : s.peakRight;
        const float off = program == 1 ? s.peakRight : s.peakLeft;
        CHECK(on > kAudible);
        CHECK(off < on * 0.01f);
        r.midi({0x80, 60, 0});
        r.checkSilent();
    }
}

void change_while_held() {
    Rig r;
    r.midi({0xB0, 64, 127, 0x90, 60, 100});
    r.render(0.1);
    CHECK(r.engine.selectProgram(0, 0, 1));
    r.midi({0x90, 64, 100, 0x80, 60, 0, 0x80, 64, 0});
    CHECK(r.after(0.2).peakLeft > kAudible);
    r.midi({0xB0, 64, 0});
    r.checkSilent();
}

void midi_disconnect() {
    Rig r;
    r.midi({0xB0, 64, 127, 0x90, 60, 100, 0x90, 64});  // Se corta a mitad de mensaje.
    r.render(0.1);
    r.engine.releaseAll();
    r.midi({100});  // El resto huérfano no debe sonar tras reconectar.
    r.checkSilent();
    r.midi({0x90, 60, 100});
    CHECK(r.after(0.1).peakLeft > kAudible);
}

void panic() {
    Rig r;
    for (uint8_t key = 40; key < 80; ++key) r.midi({0x90, key, 127});
    r.render(0.1);
    r.engine.panic();
    r.render(0.05);
    const EngineStatus s = r.after(0.1);
    CHECK(s.activeVoices == 0 && s.heldNotes == 0);
    CHECK(s.peakLeft < kSilence && s.peakRight < kSilence);
}

// Pedales y perillas del teclado: PÁNICO los deja como al arrancar, con el volumen del tono.
void stuck_controls() {
    Rig r;
    r.engine.setChannelVolume(0, 90);
    // Cada nota empieza desde el silencio, así que dos audios iguales son comparables.
    const auto play = [&] {
        r.midi({0x90, 60, 100});
        std::vector<float> audio = r.render(1.0);
        r.engine.panic();
        r.render(0.1);
        return audio;
    };
    const auto peak = [](const std::vector<float>& audio, size_t side) {
        float top = 0.0f;
        for (size_t i = side; i < audio.size(); i += 2) top = std::max(top, std::fabs(audio[i]));
        return top;
    };
    const auto difference = [](const std::vector<float>& a, const std::vector<float>& b) {
        float top = 0.0f;
        for (size_t i = 0; i < a.size(); ++i) top = std::max(top, std::fabs(a[i] - b[i]));
        return top;
    };
    play();
    const std::vector<float> clean = play();
    CHECK(peak(clean, 0) > kAudible && peak(clean, 1) > kAudible);
    CHECK(difference(clean, play()) < kSilence);

    r.midi({0xB0, 11, 0});  // Expresión en cero.
    CHECK(r.engine.takeStatus().expression == 0);
    CHECK(peak(play(), 0) < kSilence);
    CHECK(difference(clean, play()) < kSilence);

    r.midi({0xB0, 7, 0});  // Perilla de volumen en cero.
    CHECK(r.engine.takeStatus().volume == 0);
    CHECK(peak(play(), 0) < kSilence);
    CHECK(difference(clean, play()) < kSilence);

    CHECK(r.engine.takeStatus().volume == 90 && r.engine.takeStatus().expression == 127);

    r.midi({0xB0, 10, 0});  // Panorama a un lado.
    CHECK(peak(play(), 1) < kSilence);
    CHECK(difference(clean, play()) < kSilence);

    r.midi({0xB0, 1, 127});  // Modulación.
    CHECK(difference(clean, play()) > kAudible);
    CHECK(difference(clean, play()) < kSilence);

    r.midi({0xD0, 127});  // Aftertouch.
    CHECK(difference(clean, play()) > kAudible);
    CHECK(difference(clean, play()) < kSilence);
}

void bad_soundfont() {
    Rig r;
    CHECK(!r.engine.loadSoundFont("no_existe.sf2", r.error));
    CHECK(!r.error.empty());
    { std::ofstream("corrupto.sf2", std::ios::binary) << "RIFF\x10\0\0\0sfbkbasura"; }
    CHECK(!r.engine.loadSoundFont("corrupto.sf2", r.error));
    CHECK(!r.engine.selectProgram(0, 0, 99));
    r.midi({0x90, 60, 100});  // El banco anterior sigue sonando.
    CHECK(r.after(0.1).peakLeft > kAudible);
}

void stress_changes() {
    Rig r;
    std::mt19937 random(1234);
    std::vector<uint8_t> held;
    for (int i = 0; i < 5000; ++i) {
        CHECK(r.engine.selectProgram(0, 0, static_cast<int>(random() % 3)));
        const uint8_t key = static_cast<uint8_t>(36 + random() % 60);
        r.midi({0x90, key, static_cast<uint8_t>(1 + random() % 127)});
        held.push_back(key);
        if (random() % 4 == 0) r.midi({0xB0, 64, static_cast<uint8_t>(random() % 2 ? 127 : 0)});
        while (held.size() > 8) {
            r.midi({0x80, held.front(), 0});
            held.erase(held.begin());
        }
        r.render(0.004);
    }
    for (uint8_t key : held) r.midi({0x80, key, 0});
    r.midi({0xB0, 64, 0});
    r.checkSilent();
    CHECK(r.engine.takeStatus().renderErrors == 0);
}

void threads() {
    Rig r;
    std::atomic<bool> done{false};
    std::thread audio([&] {
        std::vector<float> block(192 * 2);
        while (!done) r.engine.render(block.data(), 192);
    });
    std::thread ui([&] {
        while (!done) {
            r.engine.takeStatus();
            r.engine.setGain(0.5f);
            std::this_thread::yield();
        }
    });
    for (int i = 0; i < 20000; ++i) {
        const uint8_t key = static_cast<uint8_t>(36 + i % 60);
        r.midi({0x90, key, 100});
        if (i % 50 == 0) r.engine.selectProgram(0, 0, i / 50 % 3);
        r.midi({0x80, key, 0});
    }
    done = true;
    audio.join();
    ui.join();
    r.checkSilent();
    CHECK(r.engine.takeStatus().noteOffs == 20000);
}

void single_channel() {
    EngineConfig config;
    config.singleChannel = true;
    Rig r(config);
    r.midi({0xC5, 2, 0xB5, 0, 9});           // Programa y banco del teclado: se ignoran.
    r.midi({0x95, 60, 100});                 // Canal 6: suena igual.
    const EngineStatus s = r.after(0.2);
    CHECK(s.midiMessages == 3 && s.heldNotes == 1);
    CHECK(s.peakLeft > kAudible && s.peakRight > kAudible);  // Sigue el programa 0, centrado.
    r.midi({0x85, 60, 0});
    r.checkSilent();
}

EngineConfig oneKeyboard() {
    EngineConfig config;
    config.singleChannel = true;
    return config;
}

bool same(float a, float b) { return std::fabs(a - b) < 0.02f * std::max(a, b); }

// Lo que suena al cambiar de tono sigue igual hasta soltarlo. Programa 1: solo izquierda; 2: solo derecha.
void tone_change() {
    Rig r(oneKeyboard());
    CHECK(r.engine.selectTone(0, 1, 100));
    r.midi({0x90, 60, 100});
    r.render(0.3);
    const float level = r.after(0.2).peakLeft;
    CHECK(level > kAudible);

    CHECK(r.engine.selectTone(0, 2, 30));
    r.render(0.2);
    EngineStatus s = r.after(0.2);
    CHECK(same(s.peakLeft, level) && s.peakRight < kSilence);
    r.midi({0x90, 64, 100});
    r.render(0.3);
    s = r.after(0.2);
    CHECK(same(s.peakLeft, level) && s.peakRight > kSilence && s.heldNotes == 2);
    const float second = s.peakRight;
    r.midi({0x80, 60, 0});
    r.render(1.0);
    s = r.after(0.2);
    CHECK(s.peakLeft < kSilence && same(s.peakRight, second) && s.heldNotes == 1);

    // Muchos cambios con una tecla pulsada, incluido el mismo sonido con otro volumen.
    for (int i = 0; i < 100; ++i) CHECK(r.engine.selectTone(0, i % 2 ? 1 : 2, i));
    r.render(0.2);
    s = r.after(0.2);
    CHECK(same(s.peakRight, second) && s.peakLeft < kSilence);
    CHECK(!r.engine.selectTone(0, 99, 100));  // Un sonido que no existe no cambia nada.
    CHECK(r.engine.takeStatus().volume == 99);
    r.midi({0x80, 64, 0});
    r.checkSilent();
}

void tone_change_controls() {
    Rig r(oneKeyboard());
    // El pedal sostiene lo viejo aunque se repita la tecla con el tono nuevo.
    r.engine.selectTone(0, 1, 100);
    r.midi({0xB0, 64, 127, 0x90, 60, 100, 0x80, 60, 0});
    r.engine.selectTone(0, 2, 100);
    r.midi({0x90, 60, 100, 0x80, 60, 0});
    r.render(0.5);
    EngineStatus s = r.after(0.2);
    CHECK(s.peakLeft > kAudible && s.peakRight > kAudible && s.sustainDown);
    r.midi({0xB0, 64, 0});
    r.checkSilent();

    // La expresión manda sobre lo viejo y lo nuevo, y no se mueve al cambiar de tono.
    r.engine.selectTone(0, 1, 100);
    r.midi({0x90, 60, 100});
    r.engine.selectTone(0, 2, 100);
    r.midi({0x90, 64, 100, 0xB0, 11, 0});
    r.render(0.3);
    s = r.after(0.2);
    CHECK(s.peakLeft < kSilence && s.peakRight < kSilence);
    r.engine.selectTone(0, 0, 100);
    CHECK(r.engine.takeStatus().expression == 0);
    r.engine.panic();
    s = r.engine.takeStatus();
    CHECK(s.expression == 127 && s.volume == 100);

    // Un Note On repetido sin su Note Off no deja colgada la nota del tono anterior.
    r.engine.selectTone(0, 1, 100);
    r.midi({0x90, 60, 100});
    r.engine.selectTone(0, 2, 100);
    r.midi({0x90, 60, 100, 0x80, 60, 0});
    r.checkSilent();

    // Probar termina aunque se cambie de tono en el medio.
    r.engine.testNote(60, 100);
    r.engine.selectTone(0, 1, 100);
    r.engine.testNote(60, 0);
    r.checkSilent();

    // Editar: el volumen se oye en lo que está sonando.
    r.midi({0x90, 60, 100});
    const float loud = r.after(0.3).peakLeft;
    r.engine.setToneVolume(40);
    r.render(0.2);
    CHECK(r.after(0.2).peakLeft < loud * 0.5f);
    r.engine.panic();
    r.checkSilent();
}

void stress_tones() {
    Rig r(oneKeyboard());
    std::mt19937 random(4321);
    std::vector<uint8_t> held;
    for (int i = 0; i < 5000; ++i) {
        CHECK(r.engine.selectTone(0, static_cast<int>(random() % 6), static_cast<int>(random() % 128)));
        const uint8_t key = static_cast<uint8_t>(36 + random() % 60);
        r.midi({0x90, key, static_cast<uint8_t>(1 + random() % 127)});
        held.push_back(key);
        if (random() % 4 == 0) r.midi({0xB0, 64, static_cast<uint8_t>(random() % 2 ? 127 : 0)});
        if (random() % 4 == 0) r.midi({0xE0, 0, static_cast<uint8_t>(random() % 128)});
        while (held.size() > 8) {
            r.midi({0x80, held.front(), 0});
            held.erase(held.begin());
        }
        r.render(0.004);
    }
    for (uint8_t key : held) r.midi({0x80, key, 0});
    r.midi({0xB0, 64, 0});
    r.checkSilent();
    CHECK(r.engine.takeStatus().renderErrors == 0);
}

void presets_and_volume() {
    Rig r;
    const std::vector<PresetInfo> list = r.engine.presets();
    CHECK(list.size() == 6);
    for (const PresetInfo& p : list) {
        CHECK(r.engine.selectProgram(0, p.bank, p.program));
        r.engine.testNote(60, 100);
        const EngineStatus s = r.after(0.2);
        CHECK(s.peakLeft > kAudible || s.peakRight > kAudible);
        CHECK(s.midiMessages == 0);
        r.engine.testNote(60, 0);
        r.checkSilent();
    }
    r.engine.testNote(60, 100);
    const float loud = r.after(0.2).peakLeft;
    r.engine.setChannelVolume(0, 40);
    r.render(0.1);
    const float quiet = r.after(0.2).peakLeft;
    CHECK(quiet > kSilence && quiet < loud * 0.5f);
    r.engine.setGain(0.0f);
    r.render(0.1);
    CHECK(r.after(0.2).peakLeft < kSilence);
}

const std::map<std::string, std::function<void()>> kCases = {
    {"parser", parser}, {"silence", silence}, {"note", note}, {"output_lost", output_lost}, {"pitch", pitch},
    {"sustain", sustain}, {"stereo", stereo}, {"change_while_held", change_while_held},
    {"midi_disconnect", midi_disconnect}, {"panic", panic}, {"stuck_controls", stuck_controls}, {"bad_soundfont", bad_soundfont},
    {"stress_changes", stress_changes}, {"threads", threads},
    {"single_channel", single_channel}, {"presets_and_volume", presets_and_volume},
    {"tone_change", tone_change}, {"tone_change_controls", tone_change_controls}, {"stress_tones", stress_tones},
};

}  // namespace

int main(int argc, char** argv) {
    const auto it = argc == 2 ? kCases.find(argv[1]) : kCases.end();
    if (it == kCases.end()) {
        std::printf("Uso: core_tests <caso>\n");
        for (const auto& c : kCases) std::printf("  %s\n", c.first.c_str());
        return 2;
    }
    caseName = it->first;
    it->second();
    std::printf("%s: %d fallas\n", caseName.c_str(), failures);
    return failures ? 1 : 0;
}
