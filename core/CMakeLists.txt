cmake_minimum_required(VERSION 3.22)
project(livekeys_core CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

# Quien incluya este proyecto puede definir antes el target `fluidsynth` (Android).
if(NOT TARGET fluidsynth)
    set(FLUIDSYNTH_ROOT "" CACHE PATH "Raíz de FluidSynth para Windows")
    add_library(fluidsynth SHARED IMPORTED)
    set_target_properties(fluidsynth PROPERTIES
        IMPORTED_IMPLIB "${FLUIDSYNTH_ROOT}/lib/libfluidsynth-3.lib"
        IMPORTED_LOCATION "${FLUIDSYNTH_ROOT}/bin/libfluidsynth-3.dll"
        INTERFACE_INCLUDE_DIRECTORIES "${FLUIDSYNTH_ROOT}/include")
endif()

add_library(livekeys_core STATIC src/demo_soundfont.cpp src/engine.cpp src/midi_parser.cpp)
target_include_directories(livekeys_core PUBLIC include)
target_link_libraries(livekeys_core PRIVATE fluidsynth)
target_compile_options(livekeys_core PRIVATE -Wall -Wextra -Werror)

if(CMAKE_SOURCE_DIR STREQUAL CMAKE_CURRENT_SOURCE_DIR)
    enable_testing()
    add_executable(core_tests tests/core_tests.cpp)
    target_link_libraries(core_tests PRIVATE livekeys_core)
    target_compile_options(core_tests PRIVATE -Wall -Wextra -Werror)
    target_link_options(core_tests PRIVATE -static)
    file(GLOB FLUIDSYNTH_DLLS "${FLUIDSYNTH_ROOT}/bin/*.dll")
    add_custom_command(TARGET core_tests POST_BUILD COMMAND ${CMAKE_COMMAND} -E copy_if_different
        ${FLUIDSYNTH_DLLS} $<TARGET_FILE_DIR:core_tests>)
    foreach(case parser silence note output_lost pitch sustain stereo change_while_held midi_disconnect
                 panic stuck_controls bad_soundfont stress_changes threads single_channel presets_and_volume
                 tone_change tone_change_controls stress_tones)
        add_test(NAME ${case} COMMAND core_tests ${case})
        set_tests_properties(${case} PROPERTIES TIMEOUT 60)
    endforeach()
endif()
