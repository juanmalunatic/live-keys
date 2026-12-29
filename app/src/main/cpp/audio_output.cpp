#include "audio_output.h"

#include <time.h>
#include <unistd.h>

#include <algorithm>
#include <fstream>
#include <string>
#include <vector>

namespace livekeys {
namespace {

int64_t nanos(clockid_t clock) {
    timespec t{};
    clock_gettime(clock, &t);
    return t.tv_sec * 1000000000LL + t.tv_nsec;
}

// En milésimas, limitado a 16 bits.
uint64_t permille(int64_t used, int64_t available) {
    return static_cast<uint64_t>(std::clamp<int64_t>(used * 1000 / available, 0, 0xFFFF));
}

// Sirve para cualquier modelo: compara la frecuencia máxima de cada núcleo. Vacío si son iguales o no se puede leer.
cpu_set_t findFastCores() {
    cpu_set_t fast;
    CPU_ZERO(&fast);
    std::vector<long> speeds;
    for (long core = 0, count = sysconf(_SC_NPROCESSORS_CONF); core < count && core < CPU_SETSIZE; ++core) {
        long speed = 0;
        std::ifstream("/sys/devices/system/cpu/cpu" + std::to_string(core) + "/cpufreq/cpuinfo_max_freq") >> speed;
        if (speed <= 0) return fast;
        speeds.push_back(speed);
    }
    if (speeds.empty()) return fast;
    const long slowest = *std::min_element(speeds.begin(), speeds.end());
    for (size_t core = 0; core < speeds.size(); ++core) {
        if (speeds[core] > slowest) CPU_SET(core, &fast);
    }
    return fast;
}

}  // namespace

bool AudioOutput::start(int sampleRate, int deviceId) {
    stop();
    if (deviceId == kNoDevice) {
        std::lock_guard<std::mutex> lock(mutex_);
        error_ = "la salida elegida no está conectada";
        return false;
    }
    engine_.outputStarting();
    fastCores_ = findFastCores();
    corePending_ = CPU_COUNT(&fastCores_) > 0;
    std::shared_ptr<oboe::AudioStream> stream;
    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::Float)
        ->setFormatConversionAllowed(true)
        ->setChannelCount(2)
        ->setChannelConversionAllowed(true)
        ->setDeviceId(deviceId)
        ->setSampleRate(sampleRate)
        ->setSampleRateConversionQuality(oboe::SampleRateConversionQuality::Medium)
        ->setUsage(oboe::Usage::Media)
        ->setContentType(oboe::ContentType::Music)
        ->setDataCallback(this)
        ->setErrorCallback(this);

    oboe::Result result = builder.openStream(stream);
    if (result == oboe::Result::OK) {
        {
            std::lock_guard<std::mutex> lock(mutex_);
            stream->setBufferSizeInFrames(stream->getFramesPerBurst() * bufferBursts_);
        }
        // Pide a Android que ajuste la CPU a la duración del callback, si el equipo lo admite.
        stream->setPerformanceHintEnabled(true);
        result = stream->requestStart();
        if (result != oboe::Result::OK) stream->close();
    }
    std::lock_guard<std::mutex> lock(mutex_);
    error_ = result == oboe::Result::OK ? "" : oboe::convertToText(result);
    if (result == oboe::Result::OK) stream_ = stream;
    return result == oboe::Result::OK;
}

void AudioOutput::stop() {
    std::shared_ptr<oboe::AudioStream> stream;
    {
        std::lock_guard<std::mutex> lock(mutex_);
        stream.swap(stream_);
    }
    // Fuera del lock: close() puede esperar a un callback de error en curso.
    if (stream) {
        stream->stop();
        stream->close();
    }
}

oboe::DataCallbackResult AudioOutput::onAudioReady(oboe::AudioStream* stream, void* data, int32_t frames) {
    // Una vez por stream. Si Android no lo permite, el audio sigue en los núcleos que él elija.
    if (corePending_.exchange(false, std::memory_order_acquire)) {
        sched_setaffinity(0, sizeof(fastCores_), &fastCores_);
    }
    const int64_t start = nanos(CLOCK_MONOTONIC);
    const int64_t cpuStart = nanos(CLOCK_THREAD_CPUTIME_ID);
    engine_.render(static_cast<float*>(data), frames);
    const int64_t cpuUsed = nanos(CLOCK_THREAD_CPUTIME_ID) - cpuStart;
    const int64_t used = nanos(CLOCK_MONOTONIC) - start;
    const int64_t available = std::max<int64_t>(1, frames * 1000000000LL / stream->getSampleRate());
    const uint64_t load = permille(used, available) << 48 | permille(cpuUsed, available) << 32 |
                          static_cast<uint64_t>(std::clamp(frames, 0, 0xFFFF)) << 16 |
                          static_cast<uint64_t>(std::max(0, sched_getcpu()) & 0xFFFF);
    for (auto& slot : load_) {
        uint64_t worst = slot.load(std::memory_order_relaxed);
        while (load > worst && !slot.compare_exchange_weak(worst, load, std::memory_order_relaxed)) {
        }
    }
    return oboe::DataCallbackResult::Continue;
}

AudioOutput::Load AudioOutput::takeLoad(Reader reader) {
    const uint64_t v = load_[reader].exchange(0, std::memory_order_relaxed);
    Load load;
    load.wall = static_cast<float>(v >> 48) / 1000.0f;
    load.cpu = static_cast<float>(v >> 32 & 0xFFFF) / 1000.0f;
    load.frames = static_cast<int>(v >> 16 & 0xFFFF);
    load.core = static_cast<int>(v & 0xFFFF);
    return load;
}

void AudioOutput::onErrorAfterClose(oboe::AudioStream* stream, oboe::Result error) {
    std::lock_guard<std::mutex> lock(mutex_);
    if (stream_.get() != stream) return;  // Un stream anterior, ya reemplazado.
    error_ = oboe::convertToText(error);
    stream_.reset();
}

void AudioOutput::setBufferBursts(int bursts) {
    std::lock_guard<std::mutex> lock(mutex_);
    bufferBursts_ = bursts;
    if (stream_) stream_->setBufferSizeInFrames(stream_->getFramesPerBurst() * bursts);
}

OutputStatus AudioOutput::status() {
    std::lock_guard<std::mutex> lock(mutex_);
    OutputStatus s;
    s.error = error_;
    if (!stream_) return s;
    s.running = stream_->getState() == oboe::StreamState::Started ||
                stream_->getState() == oboe::StreamState::Starting;
    s.deviceId = stream_->getDeviceId();
    s.sampleRate = stream_->getSampleRate();
    s.framesPerBurst = stream_->getFramesPerBurst();
    s.bufferFrames = stream_->getBufferSizeInFrames();
    s.lowLatency = stream_->getPerformanceMode() == oboe::PerformanceMode::LowLatency;
    s.exclusive = stream_->getSharingMode() == oboe::SharingMode::Exclusive;
    const auto xruns = stream_->getXRunCount();
    if (xruns) s.xruns = xruns.value();
    return s;
}

AudioOutput::Playback AudioOutput::playback() {
    std::lock_guard<std::mutex> lock(mutex_);
    Playback p;
    if (!stream_) return p;
    if (const auto stamp = stream_->getTimestamp(CLOCK_MONOTONIC)) p.frames = stamp.value().position;
    if (const auto latency = stream_->calculateLatencyMillis()) p.latencyMs = latency.value();
    return p;
}

}  // namespace livekeys
