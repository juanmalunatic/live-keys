#pragma once
#include <string>

namespace livekeys {

// Escribe un SF2 pequeño de origen propio (ondas sintéticas, A4 = 440 Hz), para
// pruebas y para que la app suene antes de elegir un banco. Banco 0, programas:
// 0 seno, 1 seno solo izquierda, 2 seno solo derecha, 3 órgano, 4 sierra, 5 cuadrada.
bool writeDemoSoundFont(const std::string& path);

}  // namespace livekeys
