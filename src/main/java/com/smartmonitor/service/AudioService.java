package com.smartmonitor.service;

import lombok.extern.slf4j.Slf4j;
import org.bytedeco.ffmpeg.global.avcodec;
import org.bytedeco.javacv.FFmpegFrameRecorder;
import org.bytedeco.javacv.Frame;
import org.bytedeco.javacv.FrameGrabber;
import org.bytedeco.javacv.FrameRecorder;
import org.springframework.stereotype.Service;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.TargetDataLine;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 音频服务 - 支持从视频流或麦克风采集音频
 *
 * 优先级：视频流音频 > 系统麦克风
 */
@Slf4j
@Service
public class AudioService {

    private static final int MIC_SAMPLE_RATE = 44100;
    private static final int MIC_CHANNELS = 2;
    // 每次固定采集的采样点数 1024/44100 ≈ 23ms
    private static final int SAMPLES_PER_FRAME = 1024;

    public enum AudioSource {
        STREAM, MICROPHONE, NONE
    }

    private FFmpegFrameRecorder recorder;
    private AudioSource audioSource = AudioSource.NONE;
    private VideoStreamTask streamTask;

    // 麦克风
    private TargetDataLine micLine;
    private Thread micThread;
    private volatile boolean micRunning = false;
    private byte[] micBuffer;

    // 视频流音频
    private Thread streamAudioThread;
    private volatile boolean streamAudioRunning = false;

    // ★ 统一时钟：由RecordingTask注入，音视频共享同一基准
    private volatile long recordingStartTimeUs = -1;

    // ★ 已写入的音频采样点数（每个声道），用于精确计算音频时间戳
    private final AtomicLong writtenSamplesPerChannel = new AtomicLong(0);

    // ★ 当前视频时间戳（微秒），由RecordingTask实时更新
    private final AtomicLong currentVideoTimestampUs = new AtomicLong(0);

    // ★ 录制结束标志，stop()后不再写入任何音频
    private volatile boolean stopped = false;

    /**
     * 配置录制器音频参数
     */
    public void configure(FFmpegFrameRecorder recorder,
                          VideoStreamTask streamTask) throws Exception {
        this.recorder = recorder;
        this.streamTask = streamTask;
        this.writtenSamplesPerChannel.set(0);
        this.currentVideoTimestampUs.set(0);
        this.stopped = false;

        if (streamTask != null && streamTask.isHasAudio()) {
            configureStreamAudio(recorder, streamTask);
            this.audioSource = AudioSource.STREAM;
            log.info("音频源: 视频流");
        } else if (isMicrophoneAvailable()) {
            configureMicAudio(recorder);
            this.audioSource = AudioSource.MICROPHONE;
            log.info("音频源: 系统麦克风");
        } else {
            this.audioSource = AudioSource.NONE;
            log.info("音频源: 无");
        }
    }

    private void configureStreamAudio(FFmpegFrameRecorder recorder,
                                      VideoStreamTask streamTask) throws Exception {
        FrameGrabber grabber = streamTask.getGrabber();
        int channels   = grabber.getAudioChannels();
        int sampleRate = grabber.getSampleRate();
        recorder.setAudioChannels(channels > 0 ? channels : 1);
        recorder.setSampleRate(sampleRate > 0 ? sampleRate : 44100);
        recorder.setAudioCodec(avcodec.AV_CODEC_ID_AAC);
        recorder.setAudioBitrate(128000);
        recorder.setAudioQuality(0);
    }

    private void configureMicAudio(FFmpegFrameRecorder recorder) throws Exception {
        recorder.setAudioChannels(MIC_CHANNELS);
        recorder.setSampleRate(MIC_SAMPLE_RATE);
        recorder.setAudioCodec(avcodec.AV_CODEC_ID_AAC);
        recorder.setAudioBitrate(192000);
        recorder.setAudioQuality(0);
    }

    /**
     * 启动音频采集
     *
     * @param recordingStartTimeUs 录制开始的系统时间（System.nanoTime()/1000）
     */
    public void start(long recordingStartTimeUs) throws Exception {
        this.recordingStartTimeUs = recordingStartTimeUs;
        this.writtenSamplesPerChannel.set(0);
        this.stopped = false;

        switch (audioSource) {
            case STREAM     -> startStreamAudio();
            case MICROPHONE -> startMicAudio();
            case NONE       -> log.info("无音频源，跳过");
        }
    }

    /**
     * ★ 由RecordingTask每录制一帧视频后调用，更新当前视频时间戳
     * 音频写入时会与此时间戳对比，防止音频超前于视频
     */
    public void updateVideoTimestamp(long videoTimestampUs) {
        currentVideoTimestampUs.set(videoTimestampUs);
    }

    // ================================================================
    //  视频流音频
    // ================================================================

    private void startStreamAudio() {
        streamAudioRunning = true;
        streamAudioThread  = new Thread(() -> {
            log.info("视频流音频转发线程启动");
            while (streamAudioRunning && !stopped) {
                try {
                    Frame audioFrame = streamTask.pollAudioFrame(200);
                    if (audioFrame == null) continue;
                    if (audioFrame instanceof VideoStreamTask.PoisonFrame) break;

                    writeAudioFrameSafely(audioFrame);

                } catch (Exception e) {
                    if (streamAudioRunning) {
                        log.warn("视频流音频转发异常: {}", e.getMessage());
                    }
                }
            }
            log.info("视频流音频转发线程结束");
        }, "stream-audio-recorder");
        streamAudioThread.setDaemon(true);
        streamAudioThread.start();
    }

    /**
     * 安全写入音频帧：时间戳不能超过当前视频时间戳
     */
    private void writeAudioFrameSafely(Frame audioFrame) throws Exception {
        if (stopped || recorder == null) return;

        long videoTs = currentVideoTimestampUs.get();
        long audioTs = audioFrame.timestamp;

        // 音频时间戳超前视频超过500ms，丢弃（等视频追上来）
        if (audioTs > videoTs + 500_000L) {
            log.debug("丢弃超前音频帧: audioTs={}us videoTs={}us diff={}ms",
                    audioTs, videoTs, (audioTs - videoTs) / 1000);
            return;
        }

        synchronized (recorder) {
            if (!stopped && recorder != null) {
                recorder.setTimestamp(audioTs);
                recorder.record(audioFrame);
            }
        }
    }

    // ================================================================
    //  麦克风音频
    // ================================================================

    private void startMicAudio() throws Exception {
        AudioFormat format = new AudioFormat(
                MIC_SAMPLE_RATE, 16, MIC_CHANNELS, true, false);
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);

        micLine = (TargetDataLine) AudioSystem.getLine(info);
        // 缓冲区设为0.1秒，减少积压
        int bufferSize = MIC_SAMPLE_RATE * MIC_CHANNELS * 2 / 10;
        micLine.open(format, bufferSize);
        micLine.start();

        // ★ 关键：flush掉录制开始前积压的历史数据
        micLine.flush();

        // 固定大小buffer
        micBuffer = new byte[SAMPLES_PER_FRAME * 2 * MIC_CHANNELS];

        micRunning = true;
        micThread  = new Thread(this::micCaptureLoop, "mic-audio-recorder");
        micThread.setDaemon(true);
        micThread.start();

        log.info("麦克风采集启动: {}Hz {}ch SAMPLES_PER_FRAME={}",
                MIC_SAMPLE_RATE, MIC_CHANNELS, SAMPLES_PER_FRAME);
    }

    /**
     * 麦克风采集主循环
     * 用独立线程+阻塞读取，比定时任务更精准
     */
    private void micCaptureLoop() {
        log.info("麦克风采集线程启动");

        while (micRunning && !stopped) {
            try {
                // ★ 阻塞读取固定字节数，不依赖available()
                int bytesToRead = micBuffer.length;
                int totalRead   = 0;

                while (totalRead < bytesToRead && micRunning && !stopped) {
                    int read = micLine.read(
                            micBuffer, totalRead, bytesToRead - totalRead);
                    if (read > 0) totalRead += read;
                }

                if (!micRunning || stopped || totalRead <= 0) break;

                // byte[] → short[]
                int    samplesTotal = totalRead / 2;
                short[] samples     = new short[samplesTotal];
                ByteBuffer.wrap(micBuffer, 0, totalRead)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .asShortBuffer()
                        .get(samples);

                // ★ 基于已写入采样点数精确计算时间戳（不依赖系统时钟）
                long samplesPerChannelBefore = writtenSamplesPerChannel.get();
                // 时间戳(微秒) = 已写入采样点数 / 采样率
                long audioTimestampUs = (long)
                        (samplesPerChannelBefore * 1_000_000.0 / MIC_SAMPLE_RATE);

                // ★ 检查是否超过当前视频时间戳，超过则丢弃
                long videoTs = currentVideoTimestampUs.get();
                if (audioTimestampUs > videoTs + 500_000L) {
                    log.debug("丢弃超前麦克风帧: audioTs={}ms videoTs={}ms",
                            audioTimestampUs / 1000, videoTs / 1000);
                    // 不更新writtenSamplesPerChannel，相当于这批数据被丢弃
                    continue;
                }

                // 累加本次写入的每声道采样点数
                int samplesPerChannel = samplesTotal / MIC_CHANNELS;
                writtenSamplesPerChannel.addAndGet(samplesPerChannel);

                ShortBuffer sbuf = ShortBuffer.wrap(samples, 0, samplesTotal);

                synchronized (recorder) {
                    if (!stopped && recorder != null) {
                        recorder.setTimestamp(audioTimestampUs);
                        recorder.recordSamples(MIC_SAMPLE_RATE, MIC_CHANNELS, sbuf);
                    }
                }

            } catch (Exception e) {
                if (micRunning && !stopped) {
                    log.warn("麦克风采样异常: {}", e.getMessage());
                }
            }
        }

        log.info("麦克风采集线程结束，总写入采样点数(每声道): {}",
                writtenSamplesPerChannel.get());
    }

    // ================================================================
    //  停止
    // ================================================================

    /**
     * 停止音频采集
     * ★ 必须在recorder.stop()之前调用
     */
    public void stop() {
        log.info("AudioService 停止中...");

        // ★ 先设置stopped，阻止任何新的音频写入
        stopped = true;

        // 停止视频流音频线程
        streamAudioRunning = false;
        if (streamAudioThread != null) {
            streamAudioThread.interrupt();
            try { streamAudioThread.join(2000); }
            catch (InterruptedException ignored) {}
            streamAudioThread = null;
        }

        // 停止麦克风线程
        micRunning = false;
        if (micLine != null) {
            // flush + stop 使阻塞的read()立即返回
            micLine.flush();
            micLine.stop();
        }
        if (micThread != null) {
            micThread.interrupt();
            try { micThread.join(2000); }
            catch (InterruptedException ignored) {}
            micThread = null;
        }
        if (micLine != null) {
            micLine.close();
            micLine = null;
        }

        recorder = null;
        log.info("AudioService 已停止，音频总时长: {}ms",
                (long)(writtenSamplesPerChannel.get() * 1000.0 / MIC_SAMPLE_RATE));
    }

    public boolean isMicrophoneAvailable() {
        try {
            AudioFormat fmt  = new AudioFormat(MIC_SAMPLE_RATE, 16, MIC_CHANNELS, true, false);
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, fmt);
            return AudioSystem.isLineSupported(info);
        } catch (Exception e) {
            return false;
        }
    }

    public AudioSource getAudioSource() { return audioSource; }
}