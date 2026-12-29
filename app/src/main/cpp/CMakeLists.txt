cmake_minimum_required(VERSION 3.22)
project(livekeys CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(fluidsynth SHARED IMPORTED)
set_target_properties(fluidsynth PROPERTIES
    IMPORTED_LOCATION "${FLUIDSYNTH_ANDROID}/lib/${ANDROID_ABI}/libfluidsynth.so"
    INTERFACE_INCLUDE_DIRECTORIES "${FLUIDSYNTH_ANDROID}/include")

# Oboe propio y estático. FluidSynth trae otro para su driver, que no usamos.
add_subdirectory("${OBOE_ROOT}" oboe EXCLUDE_FROM_ALL)
add_subdirectory("${CMAKE_CURRENT_SOURCE_DIR}/../../../../core" core)
set_target_properties(livekeys_core PROPERTIES POSITION_INDEPENDENT_CODE ON)

add_library(livekeys SHARED audio_output.cpp midi_input.cpp jni.cpp)
target_compile_options(livekeys PRIVATE -Wall -Wextra -Werror)
target_link_options(livekeys PRIVATE -Wl,--exclude-libs,ALL)
target_link_libraries(livekeys PRIVATE livekeys_core oboe amidi log)
