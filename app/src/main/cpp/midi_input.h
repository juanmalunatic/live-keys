#pragma once
#include <amidi/AMidi.h>

#include <atomic>
#include <thread>

#include "livekeys/engine.h"

namespace livekeys {

// Lee un puerto MIDI en un hilo propio y entrega los bytes al motor.
class MidiInput {
public:
    explicit MidiInput(Engine& engine) : engine_(engine) {}
    ~MidiInput() { close(); }

    // Toma posesión de `device`, también si falla.
    bool open(AMidiDevice* device, int portNumber);
    // Detiene la lectura y suelta notas y pedal para que nada quede colgado.
    void close();
    bool isOpen() const { return running_.load(); }

private:
    void run();

    Engine& engine_;
    AMidiDevice* device_ = nullptr;
    AMidiOutputPort* port_ = nullptr;
    std::atomic<bool> running_{false};
    std::thread thread_;
};

}  // namespace livekeys
