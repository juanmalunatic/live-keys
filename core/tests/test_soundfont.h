#pragma once
#include <string>

// Escribe un SF2 mínimo de origen propio: una senoidal en bucle, A4 = 440 Hz.
// Banco 0: programa 0 centrado, 1 solo izquierda, 2 solo derecha.
bool writeTestSoundFont(const std::string& path);
