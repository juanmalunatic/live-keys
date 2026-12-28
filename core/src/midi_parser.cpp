#include "livekeys/midi_parser.h"

namespace livekeys {

void MidiParser::reset() {
    status_ = 0;
    count_ = 0;
}

bool MidiParser::push(uint8_t byte, MidiMessage& out) {
    if (byte >= 0xF8) return false;  // Tiempo real: no altera el mensaje en curso.
    if (byte >= 0xF0) {              // SysEx y sistema común cancelan running status.
        reset();
        return false;
    }
    if (byte & 0x80) {
        status_ = byte;
        count_ = 0;
        return false;
    }
    if (status_ == 0) return false;  // Datos sin estado: SysEx o flujo empezado a medias.

    data_[count_++] = byte;
    const uint8_t type = status_ & 0xF0;
    const uint8_t needed = (type == 0xC0 || type == 0xD0) ? 1 : 2;
    if (count_ < needed) return false;

    out = {status_, data_[0], needed == 2 ? data_[1] : uint8_t{0}};
    count_ = 0;
    return true;
}

}  // namespace livekeys
