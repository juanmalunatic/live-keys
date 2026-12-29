#pragma once
#include <atomic>
#include <bitset>
#include <cstddef>
#include <cstdint>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

#include "livekeys/midi_parser.h"

struct _fluid_hashtable_t;
struct _fluid_synth_t;

namespace livekeys {

struct EngineConfig {
    double sampleRate = 48000.0;
    int polyphony = 128;
    float gain = 0.5f;
    // Un solo teclado: todo entra por el canal 0 y se ignoran los cambios de
    // programa y banco que envía el controlador; el tono lo elige la app.
    bool singleChannel = false;
};

struct PresetInfo {
    int bank;
    int program;
    std::string name;
};

// Evidencia observada en cada tramo que el núcleo puede ver.
struct EngineStatus {
    // MIDI IN
    uint64_t midiMessages = 0;
    uint64_t noteOns = 0;
    uint64_t noteOffs = 0;
    int heldNotes = 0;
    bool sustainDown = false;
    // Síntesis
    bool soundFontLoaded = false;
    int activeVoices = 0;
    uint64_t framesRendered = 0;
    uint64_t renderErrors = 0;
    float peakLeft = 0.0f;   // Máximo desde la consulta anterior.
    float peakRight = 0.0f;
};

// Motor independiente de la plataforma.
//
// Hilos: render() es solo para el hilo de audio y no toma locks propios, no
// asigna memoria ni hace I/O. El resto se llama desde cualquier otro hilo.
// loadSoundFont() debe llamarse con el audio detenido.
class Engine {
public:
    static constexpr int kChannels = 16;

    explicit Engine(const EngineConfig& config = {});
    ~Engine();
    Engine(const Engine&) = delete;
    Engine& operator=(const Engine&) = delete;

    // Si falla, conserva el banco anterior y describe el problema en `error`.
    bool loadSoundFont(const std::string& path, std::string& error);

    void handleMidi(const uint8_t* bytes, size_t size);
    bool selectProgram(int channel, int bank, int program);
    std::vector<PresetInfo> presets();
    void setGain(float gain);
    // Volumen del canal, 0-127 (CC7).
    void setChannelVolume(int channel, int volume);
    // Nota de prueba. No cuenta como actividad MIDI: es evidencia de otro tramo.
    void testNote(int channel, int key, int velocity);

    // Para una desconexión MIDI: suelta teclas y pedal; las colas terminan solas.
    void releaseAll();
    // Silencio inmediato.
    void panic();
    // Sin salida nadie llama a render() y las notas se acumularían hasta perder voces: se cuentan
    // como recibidas, pero no suenan.
    void outputStopped();
    // Vuelve a aceptar notas, empezando en silencio. Llamar sin ningún render() en curso.
    void outputStarting();

    // Escribe `frames` cuadros estéreo intercalados.
    void render(float* interleaved, int frames) noexcept;

    // Consulta el estado y reinicia los picos. Pensado para un único lector.
    EngineStatus takeStatus(bool resetPeaks = true);

private:
    void dispatch(MidiMessage message);
    void releaseControls();

    struct SettingsDeleter { void operator()(_fluid_hashtable_t* p) const; };
    struct SynthDeleter { void operator()(_fluid_synth_t* p) const; };
    std::unique_ptr<_fluid_hashtable_t, SettingsDeleter> settings_;
    std::unique_ptr<_fluid_synth_t, SynthDeleter> synth_;

    // Serializa MIDI y controles. render() nunca lo toma.
    const bool singleChannel_;
    std::mutex controlMutex_;
    MidiParser parser_;
    std::bitset<kChannels * 128> held_;
    std::bitset<kChannels> sustain_;
    int soundFontId_ = -1;
    uint64_t midiMessages_ = 0;
    uint64_t noteOns_ = 0;
    uint64_t noteOffs_ = 0;

    std::atomic<uint64_t> framesRendered_{0};
    std::atomic<uint64_t> renderErrors_{0};
    bool outputActive_ = true;  // Protegido por controlMutex_.
    std::atomic<float> peakLeft_{0.0f};
    std::atomic<float> peakRight_{0.0f};
};

}  // namespace livekeys
