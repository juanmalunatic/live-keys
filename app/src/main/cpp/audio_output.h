#pragma once
#include <oboe/Oboe.h>

#include <atomic>
#include <memory>
#include <mutex>
#include <string>

#include "livekeys/engine.h"

namespace livekeys {

// Lo que el sistema concedió, no lo que se pidió.
struct OutputStatus {
    bool running = false;
    int deviceId = 0;
    int sampleRate = 0;
    int framesPerBurst = 0;
    int bufferFrames = 0;
    int xruns = -1;  // -1: el dispositivo no lo informa.
    bool lowLatency = false;
    bool exclusive = false;
    std::string error;
};

// Stream de salida propio. No se reabre solo: si se corta, lo informa.
class AudioOutput : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    explicit AudioOutput(Engine& engine) : engine_(engine) {}
    ~AudioOutput() override { stop(); }

    // Sin salida posible: start() falla en vez de dejar que Android elija otra.
    static constexpr int kNoDevice = -1;
    // `deviceId`: id de AudioDeviceInfo.
    bool start(int sampleRate, int deviceId);
    void stop();
    // Menos ráfagas: menos latencia y más riesgo de cortes. Se aplica sin detener el audio.
    void setBufferBursts(int bursts);
    OutputStatus status();
    // Lo que Android dice haber entregado ya al dispositivo. -1: no lo informa.
    struct Playback {
        int64_t frames = -1;
        double latencyMs = -1;
    };
    Playback playback();
    // Peor callback desde la lectura anterior del mismo lector: tiempo usado / disponible. Cerca de 1 hay cortes.
    enum Reader { kScreen, kLog, kReaders };
    float takeLoad(Reader reader) { return load_[reader].exchange(0.0f, std::memory_order_relaxed); }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream*, void* data, int32_t frames) override;
    void onErrorAfterClose(oboe::AudioStream* stream, oboe::Result error) override;

private:
    Engine& engine_;
    std::mutex mutex_;  // Nunca se toma en onAudioReady.
    std::shared_ptr<oboe::AudioStream> stream_;
    std::string error_;
    int bufferBursts_ = 2;
    std::atomic<float> load_[kReaders]{};
};

}  // namespace livekeys
