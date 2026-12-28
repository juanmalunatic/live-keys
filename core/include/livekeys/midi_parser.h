#pragma once
#include <cstddef>
#include <cstdint>

namespace livekeys {

struct MidiMessage {
    uint8_t status;  // Incluye el canal en los 4 bits bajos.
    uint8_t data1;
    uint8_t data2;
    uint8_t type() const { return status & 0xF0; }
    uint8_t channel() const { return status & 0x0F; }
};

// Convierte un flujo de bytes MIDI en mensajes de canal. Admite running status,
// mensajes partidos entre lecturas y bytes de tiempo real intercalados.
// Ignora SysEx y mensajes de sistema. No asigna memoria.
class MidiParser {
public:
    // Devuelve true si el byte completa un mensaje, que queda en `out`.
    bool push(uint8_t byte, MidiMessage& out);
    void reset();

private:
    uint8_t status_ = 0;
    uint8_t data_[2] = {0, 0};
    uint8_t count_ = 0;
};

}  // namespace livekeys
