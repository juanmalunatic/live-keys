#include "livekeys/engine.h"

#include <fluidsynth.h>

#include <algorithm>
#include <cmath>
#include <stdexcept>

namespace livekeys {
namespace {

constexpr int kVoiceQueueHeadroom = 8;

void raisePeak(std::atomic<float>& peak, float value) noexcept {
    float current = peak.load(std::memory_order_relaxed);
    while (value > current &&
           !peak.compare_exchange_weak(current, value, std::memory_order_relaxed)) {
    }
}

}  // namespace

void Engine::SettingsDeleter::operator()(fluid_settings_t* p) const { delete_fluid_settings(p); }
void Engine::SynthDeleter::operator()(fluid_synth_t* p) const { delete_fluid_synth(p); }

Engine::Engine(const EngineConfig& config) 
    : settings_(new_fluid_settings()), singleChannel_(config.singleChannel) {
    volume_.fill(100);  // Valor inicial de FluidSynth.
    if (!settings_) throw std::runtime_error("FluidSynth: no se pudo crear la configuración");
    fluid_settings_t* s = settings_.get();
    fluid_settings_setnum(s, "synth.sample-rate", config.sampleRate);
    // La cola interna de voces terminadas se dimensiona al crear el sintetizador. Si se
    // llena, FluidSynth 2.6.4 pierde voces para siempre; se crea con holgura y el límite
    // real se aplica después. Lo cubre la prueba `threads`.
    fluid_settings_setint(s, "synth.polyphony", config.polyphony * kVoiceQueueHeadroom);
    fluid_settings_setnum(s, "synth.gain", config.gain);
    fluid_settings_setint(s, "synth.cpu-cores", 1);
    fluid_settings_setint(s, "synth.dynamic-sample-loading", 0);
    fluid_settings_setint(s, "synth.reverb.active", 0);
    fluid_settings_setint(s, "synth.chorus.active", 0);
    synth_.reset(new_fluid_synth(s));
    if (!synth_) throw std::runtime_error("FluidSynth: no se pudo crear el sintetizador");
    fluid_synth_set_polyphony(synth_.get(), config.polyphony);
}

Engine::~Engine() = default;

bool Engine::loadSoundFont(const std::string& path, std::string& error) {
    std::lock_guard<std::mutex> lock(controlMutex_);
    // fluid_synth_sfload no distingue el motivo; se separa el caso más común.
    if (!fluid_is_soundfont(path.c_str())) {
        error = "El archivo no existe o no es un SoundFont: " + path;
        return false;
    }
    const int id = fluid_synth_sfload(synth_.get(), path.c_str(), 1);
    if (id == FLUID_FAILED) {
        error = "FluidSynth no pudo cargar: " + path;
        return false;
    }
    if (soundFontId_ >= 0) {
        releaseControls();
        fluid_synth_all_sounds_off(synth_.get(), -1);
        fluid_synth_sfunload(synth_.get(), soundFontId_, 1);
    }
    soundFontId_ = id;
    error.clear();
    return true;
}

void Engine::handleMidi(const uint8_t* bytes, size_t size) {
    std::lock_guard<std::mutex> lock(controlMutex_);
    MidiMessage message;
    for (size_t i = 0; i < size; ++i) {
        if (parser_.push(bytes[i], message)) dispatch(message);
    }
}

void Engine::dispatch(MidiMessage m) {
    ++midiMessages_;
    if (singleChannel_) {
        m.status = m.type();
        const bool bankSelect = m.type() == 0xB0 && (m.data1 == 0 || m.data1 == 32);
        if (m.type() == 0xC0 || bankSelect) return;
    }
    const int channel = m.channel();
    const size_t note = static_cast<size_t>(channel) * 128 + m.data1;
    const bool noteOn = m.type() == 0x90 && m.data2 > 0;  // Con velocidad 0 equivale a Note Off.
    const bool noteOff = m.type() == 0x80 || (m.type() == 0x90 && m.data2 == 0);

    if (noteOn) {
        ++noteOns_;
        // Tecla repetida sin soltar: si quedó en otro tono, nadie más la soltaría.
        if (singleChannel_ && held_.test(note) && noteChannel_[m.data1] != current_) {
            fluid_synth_noteoff(synth_.get(), noteChannel_[m.data1], m.data1);
        }
        held_.set(note);
        noteChannel_[m.data1] = static_cast<uint8_t>(current_);
    } else if (noteOff) {
        ++noteOffs_;
        held_.reset(note);
    } else if (m.type() == 0xB0) {
        if (m.data1 == 64) sustain_.set(channel, m.data2 >= 64);
        if (m.data1 == 121) sustain_.reset(channel);  // Reset All Controllers.
        if (m.data1 == 120 || m.data1 >= 123) {       // All Sound/Notes Off.
            for (size_t k = 0; k < 128; ++k) held_.reset(static_cast<size_t>(channel) * 128 + k);
        }
    }

    if (!singleChannel_) {
        send(channel, m);
    } else if (noteOn || noteOff || m.type() == 0xA0) {
        send(noteChannel_[m.data1], m);
    } else {
        // Pedales y ruedas valen para lo que suena y para el próximo tono.
        for (int c = 0; c < kChannels; ++c) send(c, m);
    }
}

void Engine::send(int channel, const MidiMessage& m) {
    fluid_synth_t* synth = synth_.get();
    switch (m.type()) {
        case 0x80: fluid_synth_noteoff(synth, channel, m.data1); break;
        case 0x90:
            if (m.data2 > 0) fluid_synth_noteon(synth, channel, m.data1, m.data2);
            else fluid_synth_noteoff(synth, channel, m.data1);
            break;
        case 0xA0: fluid_synth_key_pressure(synth, channel, m.data1, m.data2); break;
        case 0xB0: fluid_synth_cc(synth, channel, m.data1, m.data2); break;
        case 0xC0: fluid_synth_program_change(synth, channel, m.data1); break;
        case 0xD0: fluid_synth_channel_pressure(synth, channel, m.data1); break;
        case 0xE0: fluid_synth_pitch_bend(synth, channel, m.data1 | (m.data2 << 7)); break;
        default: break;
    }
}

// El que hace más tiempo que no se usa y no tiene teclas pulsadas: así las colas y lo
// sostenido con el pedal conservan su volumen durante muchos cambios.
int Engine::freeChannel() const {
    constexpr int kDrums = 9;  // FluidSynth lo trata como batería.
    int fallback = current_;
    for (int step = 1; step < kChannels; ++step) {
        const int channel = (current_ + step) % kChannels;
        if (channel == kDrums) continue;
        if (fallback == current_) fallback = channel;
        bool busy = false;
        for (size_t k = 0; k < 128 && !busy; ++k) busy = held_.test(k) && noteChannel_[k] == channel;
        if (!busy) return channel;
    }
    return fallback;
}

bool Engine::selectTone(int bank, int program, int volume) {
    std::lock_guard<std::mutex> lock(controlMutex_);
    if (soundFontId_ < 0) return false;
    const int channel = freeChannel();
    if (fluid_synth_program_select(synth_.get(), channel, soundFontId_, bank, program) != FLUID_OK) return false;
    setVolume(channel, volume);
    current_ = channel;
    return true;
}

void Engine::setToneVolume(int volume) {
    std::lock_guard<std::mutex> lock(controlMutex_);
    setVolume(current_, volume);
}

void Engine::setVolume(int channel, int volume) {
    int& saved = volume_[static_cast<size_t>(channel)];
    saved = std::clamp(volume, 0, 127);
    fluid_synth_cc(synth_.get(), channel, 7, saved);
}

bool Engine::selectProgram(int channel, int bank, int program) {
    std::lock_guard<std::mutex> lock(controlMutex_);
    if (soundFontId_ < 0) return false;
    return fluid_synth_program_select(synth_.get(), channel, soundFontId_, bank, program) == FLUID_OK;
}

std::vector<PresetInfo> Engine::presets() {
    std::lock_guard<std::mutex> lock(controlMutex_);
    std::vector<PresetInfo> result;
    fluid_sfont_t* font = soundFontId_ < 0 ? nullptr : fluid_synth_get_sfont_by_id(synth_.get(), soundFontId_);
    if (!font) return result;
    fluid_sfont_iteration_start(font);
    while (fluid_preset_t* p = fluid_sfont_iteration_next(font)) {
        const char* name = fluid_preset_get_name(p);
        result.push_back({fluid_preset_get_banknum(p), fluid_preset_get_num(p), name ? name : ""});
    }
    return result;
}

void Engine::setChannelVolume(int channel, int volume) {
    std::lock_guard<std::mutex> lock(controlMutex_);
    setVolume(channel, volume);
}

void Engine::testNote(int key, int velocity) {
    std::lock_guard<std::mutex> lock(controlMutex_);
    if (velocity > 0) {
        testChannel_ = current_;  // Se suelta donde empezó, aunque cambie el tono.
        fluid_synth_noteon(synth_.get(), testChannel_, key, velocity);
    } else {
        fluid_synth_noteoff(synth_.get(), testChannel_, key);
    }
}

void Engine::setGain(float gain) {
    std::lock_guard<std::mutex> lock(controlMutex_);
    fluid_synth_set_gain(synth_.get(), std::clamp(gain, 0.0f, 10.0f));
}

void Engine::releaseControls() {
    for (int channel = 0; channel < kChannels; ++channel) {
        fluid_synth_cc(synth_.get(), channel, 64, 0);  // Sustain.
        fluid_synth_cc(synth_.get(), channel, 66, 0);  // Sostenuto.
        // Expresión, modulación, aftertouch y pitch. Por norma no toca volumen ni panorama.
        fluid_synth_cc(synth_.get(), channel, 121, 0);
        fluid_synth_cc(synth_.get(), channel, 7, volume_[static_cast<size_t>(channel)]);
        fluid_synth_cc(synth_.get(), channel, 10, 64);
    }
    held_.reset();
    sustain_.reset();
    parser_.reset();
}

void Engine::releaseAll() {
    std::lock_guard<std::mutex> lock(controlMutex_);
    releaseControls();
    fluid_synth_all_notes_off(synth_.get(), -1);
}

void Engine::panic() {
    std::lock_guard<std::mutex> lock(controlMutex_);
    releaseControls();
    fluid_synth_all_sounds_off(synth_.get(), -1);
}

void Engine::outputStarting() {
    panic();
    float discarded[2 * 256];
    render(discarded, 256);
}

void Engine::render(float* out, int frames) noexcept {
    if (fluid_synth_write_float(synth_.get(), frames, out, 0, 2, out, 1, 2) != FLUID_OK) {
        std::fill(out, out + frames * 2, 0.0f);
        renderErrors_.fetch_add(1, std::memory_order_relaxed);
        return;  // Los frames no avanzan: el supervisor lo verá como falla.
    }
    float left = 0.0f;
    float right = 0.0f;
    for (int i = 0; i < frames; ++i) {
        left = std::max(left, std::fabs(out[2 * i]));
        right = std::max(right, std::fabs(out[2 * i + 1]));
    }
    raisePeak(peakLeft_, left);
    raisePeak(peakRight_, right);
    framesRendered_.fetch_add(static_cast<uint64_t>(frames), std::memory_order_relaxed);
}

EngineStatus Engine::takeStatus(bool resetPeaks) {
    EngineStatus status;
    {
        std::lock_guard<std::mutex> lock(controlMutex_);
        status.midiMessages = midiMessages_;
        status.noteOns = noteOns_;
        status.noteOffs = noteOffs_;
        status.heldNotes = static_cast<int>(held_.count());
        status.sustainDown = sustain_.any();
        fluid_synth_get_cc(synth_.get(), current_, 7, &status.volume);
        fluid_synth_get_cc(synth_.get(), current_, 11, &status.expression);
        status.soundFontLoaded = soundFontId_ >= 0;
        status.activeVoices = fluid_synth_get_active_voice_count(synth_.get());
    }
    status.framesRendered = framesRendered_.load(std::memory_order_relaxed);
    status.renderErrors = renderErrors_.load(std::memory_order_relaxed);
    if (resetPeaks) {
        status.peakLeft = peakLeft_.exchange(0.0f, std::memory_order_relaxed);
        status.peakRight = peakRight_.exchange(0.0f, std::memory_order_relaxed);
    }
    return status;
}

}  // namespace livekeys
