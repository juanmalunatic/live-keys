#include "audio_output.h"

#include <chrono>

namespace livekeys {

bool AudioOutput::start(int sampleRate) {
    stop();
    std::shared_ptr<oboe::AudioStream> stream;
    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::Float)
        ->setFormatConversionAllowed(true)
        ->setChannelCount(2)
        ->setChannelConversionAllowed(true)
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
    const auto start = std::chrono::steady_clock::now();
    engine_.render(static_cast<float*>(data), frames);
    const std::chrono::duration<float> used = std::chrono::steady_clock::now() - start;
    const float load = used.count() * static_cast<float>(stream->getSampleRate()) / static_cast<float>(frames);
    float worst = load_.load(std::memory_order_relaxed);
    while (load > worst && !load_.compare_exchange_weak(worst, load, std::memory_order_relaxed)) {
    }
    return oboe::DataCallbackResult::Continue;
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
    s.load = load_.exchange(0.0f, std::memory_order_relaxed);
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

}  // namespace livekeys
