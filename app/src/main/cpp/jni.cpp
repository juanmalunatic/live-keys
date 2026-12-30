#include <jni.h>

#include <atomic>
#include <mutex>
#include <string>

#include "audio_output.h"
#include "livekeys/demo_soundfont.h"
#include "livekeys/engine.h"
#include "midi_input.h"

using namespace livekeys;

namespace {

EngineConfig engineConfig(int sampleRate) {
    EngineConfig config;
    config.sampleRate = sampleRate;
    config.singleChannel = true;
    return config;
}

// Vive lo que vive el proceso. El orden importa: audio y MIDI mueren antes que el motor.
struct Session {
    explicit Session(int rate) : sampleRate(rate), engine(engineConfig(rate)) {}
    const int sampleRate;
    Engine engine;
    AudioOutput audio{engine};
    MidiInput midi{engine};
    // Tomado durante toda la carga de un banco, que puede tardar segundos.
    std::mutex loading;
    std::atomic<int> outputDevice{oboe::kUnspecified};
};

Session* session = nullptr;

std::string toString(JNIEnv* env, jstring value) {
    const char* chars = env->GetStringUTFChars(value, nullptr);
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

}  // namespace

#define JNI_METHOD(type, name) extern "C" JNIEXPORT type JNICALL Java_com_livekeys_app_NativeEngine_##name

JNI_METHOD(void, create)(JNIEnv*, jobject, jint sampleRate) {
    if (!session) session = new Session(sampleRate);
}

JNI_METHOD(jboolean, startAudio)(JNIEnv*, jobject) { return session->audio.start(session->sampleRate, session->outputDevice); }
// Se usa desde el próximo inicio. -1: ninguno disponible.
JNI_METHOD(void, setOutputDevice)(JNIEnv*, jobject, jint id) { session->outputDevice = id; }
JNI_METHOD(void, stopAudio)(JNIEnv*, jobject) { session->audio.stop(); }
JNI_METHOD(void, setBufferBursts)(JNIEnv*, jobject, jint bursts) { session->audio.setBufferBursts(bursts); }

// Devuelve null si cargó, o el motivo. Detiene el audio durante la carga y lo reinicia.
JNI_METHOD(jstring, loadSoundFont)(JNIEnv* env, jobject, jstring path) {
    std::lock_guard<std::mutex> lock(session->loading);
    std::string error;
    session->audio.stop();
    session->engine.loadSoundFont(toString(env, path), error);
    session->audio.start(session->sampleRate, session->outputDevice);
    return error.empty() ? nullptr : env->NewStringUTF(error.c_str());
}

JNI_METHOD(jboolean, writeDemoSoundFont)(JNIEnv* env, jobject, jstring path) {
    return writeDemoSoundFont(toString(env, path));
}

// Cada elemento: "banco:programa:nombre".
JNI_METHOD(jobjectArray, presets)(JNIEnv* env, jobject) {
    const auto list = session->engine.presets();
    jobjectArray result = env->NewObjectArray(static_cast<jsize>(list.size()),
                                              env->FindClass("java/lang/String"), nullptr);
    for (size_t i = 0; i < list.size(); ++i) {
        std::string text = std::to_string(list[i].bank) + ":" + std::to_string(list[i].program) + ":";
        // Los nombres SF2 no garantizan UTF-8 válido y NewStringUTF aborta si no lo es.
        for (char c : list[i].name) text += static_cast<unsigned char>(c) < 128 ? c : '?';
        jstring item = env->NewStringUTF(text.c_str());
        env->SetObjectArrayElement(result, static_cast<jsize>(i), item);
        env->DeleteLocalRef(item);
    }
    return result;
}

JNI_METHOD(jboolean, selectTone)(JNIEnv*, jobject, jint bank, jint program, jint volume) {
    return session->engine.selectTone(bank, program, volume);
}
JNI_METHOD(void, setToneVolume)(JNIEnv*, jobject, jint volume) { session->engine.setToneVolume(volume); }
JNI_METHOD(void, setGain)(JNIEnv*, jobject, jfloat gain) { session->engine.setGain(gain); }
JNI_METHOD(void, testNote)(JNIEnv*, jobject, jint key, jint velocity) {
    session->engine.testNote(key, velocity);
}
JNI_METHOD(void, panic)(JNIEnv*, jobject) { session->engine.panic(); }

JNI_METHOD(jboolean, openMidi)(JNIEnv* env, jobject, jobject midiDevice, jint port) {
    AMidiDevice* device = nullptr;
    if (AMidiDevice_fromJava(env, midiDevice, &device) != AMEDIA_OK) return false;
    return session->midi.open(device, port);
}
JNI_METHOD(void, closeMidi)(JNIEnv*, jobject) { session->midi.close(); }

// `forLog`: lectura del historial, que no consume los picos que muestra la pantalla.
// Null mientras se carga un banco. El orden coincide con NativeEngine.Status.
JNI_METHOD(jdoubleArray, status)(JNIEnv* env, jobject, jboolean forLog) {
    std::unique_lock<std::mutex> lock(session->loading, std::try_to_lock);
    if (!lock) return nullptr;
    const EngineStatus e = session->engine.takeStatus(!forLog);
    const OutputStatus o = session->audio.status();
    const AudioOutput::Playback p = forLog ? session->audio.playback() : AudioOutput::Playback{};
    const AudioOutput::Load load = session->audio.takeLoad(forLog ? AudioOutput::kLog : AudioOutput::kScreen);
    const jdouble values[] = {
        static_cast<jdouble>(e.midiMessages), static_cast<jdouble>(e.noteOns),
        static_cast<jdouble>(e.heldNotes), e.sustainDown ? 1.0 : 0.0,
        session->midi.isOpen() ? 1.0 : 0.0, e.soundFontLoaded ? 1.0 : 0.0,
        static_cast<jdouble>(e.activeVoices), static_cast<jdouble>(e.framesRendered),
        static_cast<jdouble>(e.renderErrors), e.peakLeft, e.peakRight,
        o.running ? 1.0 : 0.0, static_cast<jdouble>(o.deviceId), static_cast<jdouble>(o.sampleRate),
        static_cast<jdouble>(o.framesPerBurst), static_cast<jdouble>(o.bufferFrames),
        static_cast<jdouble>(o.xruns), o.lowLatency ? 1.0 : 0.0, o.exclusive ? 1.0 : 0.0,
        load.wall, static_cast<jdouble>(p.frames), p.latencyMs,
        load.cpu, static_cast<jdouble>(load.frames), static_cast<jdouble>(load.core),
        static_cast<jdouble>(e.volume), static_cast<jdouble>(e.expression)};
    const jsize count = static_cast<jsize>(sizeof(values) / sizeof(values[0]));
    jdoubleArray result = env->NewDoubleArray(count);
    env->SetDoubleArrayRegion(result, 0, count, values);
    return result;
}

JNI_METHOD(jstring, audioError)(JNIEnv* env, jobject) {
    return env->NewStringUTF(session->audio.status().error.c_str());
}
