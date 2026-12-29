#include "midi_input.h"

#include <sys/resource.h>

#include <chrono>

namespace livekeys {

bool MidiInput::open(AMidiDevice* device, int portNumber) {
    close();
    device_ = device;
    if (AMidiOutputPort_open(device_, portNumber, &port_) != AMEDIA_OK) {
        port_ = nullptr;
        close();
        return false;
    }
    running_ = true;
    thread_ = std::thread([this] { run(); });
    return true;
}

void MidiInput::close() {
    running_ = false;
    if (thread_.joinable()) thread_.join();
    if (port_) AMidiOutputPort_close(port_);
    if (device_) AMidiDevice_release(device_);
    port_ = nullptr;
    device_ = nullptr;
    engine_.releaseAll();
}

void MidiInput::run() {
    // Prioridad de audio: por defecto hereda la de la pantalla. Si se niega, sigue igual.
    setpriority(PRIO_PROCESS, 0, -19);
    uint8_t buffer[1024];
    while (running_) {
        int32_t opcode = 0;
        size_t size = 0;
        int64_t timestamp = 0;
        const ssize_t count =
            AMidiOutputPort_receive(port_, &opcode, buffer, sizeof(buffer), &size, &timestamp);
        if (count < 0) {  // El dispositivo desapareció.
            running_ = false;
            engine_.releaseAll();
        } else if (count == 0) {
            // AMidi no ofrece espera bloqueante; suma hasta ~1 ms de demora.
            std::this_thread::sleep_for(std::chrono::milliseconds(1));
        } else if (opcode == AMIDI_OPCODE_DATA) {
            engine_.handleMidi(buffer, size);
        } else if (opcode == AMIDI_OPCODE_FLUSH) {
            engine_.releaseAll();
        }
    }
}

}  // namespace livekeys
