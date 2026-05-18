package com.smartmonitor.service;

import com.smartmonitor.entity.MonCamera;
import com.smartmonitor.util.FrameConverter;
import javafx.application.Platform;
import javafx.beans.property.*;
import javafx.scene.image.WritableImage;
import org.bytedeco.ffmpeg.global.avutil;
import org.bytedeco.javacv.FFmpegFrameGrabber;
import org.bytedeco.javacv.Frame;
import org.bytedeco.javacv.FrameGrabber;
import org.bytedeco.javacv.OpenCVFrameGrabber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 单路视频流拉取任务
 * 每个摄像头对应一个实例，运行在独立线程中
 */
public class VideoStreamTask implements Runnable {

    private static final Logger log = LoggerFactory.getLogger(VideoStreamTask.class);

    private final MonCamera camera;
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final FrameConverter frameConverter = new FrameConverter();

    // ---- 可观察属性 ----
    private final ObjectProperty<WritableImage> currentFrame = new SimpleObjectProperty<>();
    private final BooleanProperty connected = new SimpleBooleanProperty(false);
    private final StringProperty statusMessage = new SimpleStringProperty("未连接");
    private final IntegerProperty fpsProperty = new SimpleIntegerProperty(0);

    // ---- 录制队列：分离音视频 ----
    private final BlockingQueue<Frame> videoFrameQueue = new LinkedBlockingQueue<>(300);  // ~12秒@25fps
    private final BlockingQueue<Frame> audioFrameQueue = new LinkedBlockingQueue<>(2000); // 音频帧更多

    private FrameGrabber grabber;
    private volatile Frame lastVideoFrame;
    private WritableImage reusableImage;

    // 帧率控制
    private final int targetFps;
    private final long frameIntervalMs;

    // 流是否包含音频
    private volatile boolean hasAudio = false;
    private volatile boolean hasVideo = false;

    // 录制状态
    private volatile boolean recording = false;

    // 时间戳管理（录制用）
    private final AtomicLong recordingVideoTimestamp = new AtomicLong(0);
    private final AtomicLong recordingStartPts = new AtomicLong(-1);
    private volatile long recordingStartTimeUs = -1;  // 录制开始时间（系统nanoTime/1000）

    // 重连
    private int reconnectCount = 0;
    private static final int MAX_RECONNECT = 5;
    private static final long RECONNECT_DELAY_MS = 5000;

    // 回调
    private Runnable onConnected;
    private Runnable onDisconnected;

    public VideoStreamTask(MonCamera camera) {
        this.camera = camera;
        this.targetFps = camera.getFps() != null ? camera.getFps() : 25;
        this.frameIntervalMs = 1000L / targetFps;
    }

    @Override
    public void run() {
        avutil.av_log_set_level(avutil.AV_LOG_QUIET);

        while (running.get() && reconnectCount < MAX_RECONNECT) {
            try {
                initGrabber();
                grabFrames();
            } catch (Exception e) {
                log.error("视频流异常 [{}]: {}", camera.getCameraName(), e.getMessage());
                updateStatus("连接异常: " + e.getMessage(), false);
            } finally {
                releaseGrabber();
            }

            if (running.get()) {
                reconnectCount++;
                updateStatus(String.format("重连中 (%d/%d)...", reconnectCount, MAX_RECONNECT), false);
                try {
                    Thread.sleep(RECONNECT_DELAY_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        updateStatus("已断开", false);
        if (onDisconnected != null) Platform.runLater(onDisconnected);
        frameConverter.close();
        log.info("视频流任务结束: {}", camera.getCameraName());
    }

    private void initGrabber() throws Exception {
        updateStatus("正在连接...", false);

        int cameraType = camera.getCameraType() != null ? camera.getCameraType() : 0;

        if (cameraType == 0) {
            grabber = new FFmpegFrameGrabber(camera.getUrl().trim());
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) grabber.setFormat("dshow");
            else if (os.contains("linux")) grabber.setFormat("v4l2");
            else grabber.setFormat("avfoundation");
        } else if (cameraType == 4) {
            grabber = new OpenCVFrameGrabber(0);
        } else {
            grabber = new FFmpegFrameGrabber(camera.getUrl());
            grabber.setOption("timeout", String.valueOf(RECONNECT_DELAY_MS * 1000));
            if (cameraType == 1) {
                grabber.setOption("rtsp_transport", "tcp");
                grabber.setOption("stimeout", "5000000");
            }
            grabber.setOption("analyzeduration", "2000000");
            grabber.setOption("probesize", "2000000");
        }

        // 分辨率
        int width = 1280, height = 720;
        if (camera.getResolution() != null && camera.getResolution().contains("x")) {
            String[] parts = camera.getResolution().split("x");
            try {
                width = Integer.parseInt(parts[0]);
                height = Integer.parseInt(parts[1]);
            } catch (NumberFormatException ignored) {}
        }
        grabber.setImageWidth(width);
        grabber.setImageHeight(height);

        log.info("正在连接摄像头: {} ({})", camera.getCameraName(), camera.getUrl());
        grabber.start();

        // 检测流是否包含音频
        hasAudio = grabber.getAudioChannels() > 0 && grabber.getSampleRate() > 0;
        hasVideo = grabber.getImageWidth() > 0 || grabber.getImageHeight() > 0;

        log.info("摄像头流信息 [{}]: 视频={} 音频={} (通道={} 采样率={})",
                camera.getCameraName(), hasVideo, hasAudio,
                grabber.getAudioChannels(), grabber.getSampleRate());

        reconnectCount = 0;
        updateStatus("已连接", true);
        if (onConnected != null) Platform.runLater(onConnected);
    }

    private void grabFrames() throws Exception {
        // ---- UI渲染帧率控制 ----
        long lastRenderTimeMs  = 0;

        // ---- FPS统计 ----
        long fpsCountStartMs = System.currentTimeMillis();
        int  fpsCount        = 0;
        while (running.get()) {
            Frame frame = grabber.grab();
            if (frame == null) { Thread.sleep(5); continue; }

            if (frame.image != null) {
                lastVideoFrame = frame.clone();
                long nowMs = System.currentTimeMillis();

                // 视频帧
                if (recording && recordingStartTimeUs > 0) {
                    Frame recordFrame = frame.clone();

                    // ★ 基于统一时钟计算相对时间戳
                    long nowUs = System.nanoTime() / 1000;
                    long relativeTimestampUs = nowUs - recordingStartTimeUs;

                    // 保证时间戳非负且单调递增
                    relativeTimestampUs = Math.max(0, relativeTimestampUs);
                    recordFrame.timestamp = relativeTimestampUs;

                    if (!videoFrameQueue.offer(recordFrame)) {
                        Frame dropped = videoFrameQueue.poll();
                        if (dropped != null) dropped.close();
                        videoFrameQueue.offer(recordFrame);
                    }
                }

                // ---- UI渲染（按targetFps限速，避免UI线程过载） ----
                if (nowMs - lastRenderTimeMs >= frameIntervalMs) {
                    // frameToFxImage 复用 reusableImage 对象，减少内存分配
                    WritableImage fxImage = frameConverter.frameToFxImage(frame, reusableImage);
                    if (fxImage != null) {
                        reusableImage = fxImage;
                        // 必须在JavaFX线程更新属性
                        final WritableImage imageToSet = fxImage;
                        Platform.runLater(() -> currentFrame.set(imageToSet));
                    }
                    lastRenderTimeMs = nowMs;
                }

                // ---- FPS统计（每秒更新一次） ----
                fpsCount++;
                if (nowMs - fpsCountStartMs >= 1000) {
                    final int currentFps = fpsCount;
                    Platform.runLater(() -> fpsProperty.set(currentFps));
                    fpsCount        = 0;
                    fpsCountStartMs = nowMs;
                }
            } else if (frame.samples != null) {
                // 音频帧
                if (recording && hasAudio && recordingStartTimeUs > 0) {
                    Frame audioFrame = frame.clone();

                    // ★ 同样基于统一时钟
                    long nowUs = System.nanoTime() / 1000;
                    audioFrame.timestamp = Math.max(0, nowUs - recordingStartTimeUs);

                    if (!audioFrameQueue.offer(audioFrame)) {
                        Frame dropped = audioFrameQueue.poll();
                        if (dropped != null) dropped.close();
                        audioFrameQueue.offer(audioFrame);
                    }
                }
            }
        }
    }

    private void releaseGrabber() {
        try {
            if (grabber != null) {
                grabber.stop();
                grabber.release();
                grabber = null;
            }
        } catch (Exception e) {
            log.debug("释放抓取器异常: {}", e.getMessage());
        }
    }

    // ---- 录制控制 ----

    /**
     * 开始录制，传入统一时钟基准
     */
    public void startRecording(long recordingStartTimeUs) {
        this.recordingStartTimeUs = recordingStartTimeUs;
        videoFrameQueue.clear();
        audioFrameQueue.clear();
        recording = true;
    }

    public void stopRecording() {
        recording = false;
        recordingStartTimeUs = -1;
        videoFrameQueue.offer(PoisonFrame.VIDEO);
        audioFrameQueue.offer(PoisonFrame.AUDIO);
    }

    /**
     * 获取视频帧（带超时）
     */
    public Frame pollVideoFrame(long timeoutMs) throws InterruptedException {
        return videoFrameQueue.poll(timeoutMs, TimeUnit.MILLISECONDS);
    }

    /**
     * 获取音频帧（带超时）
     */
    public Frame pollAudioFrame(long timeoutMs) throws InterruptedException {
        return audioFrameQueue.poll(timeoutMs, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        running.set(false);
        stopRecording();
    }

    public boolean isHasAudio() { return hasAudio; }
    public boolean isHasVideo() { return hasVideo; }
    public boolean isRunning() { return running.get(); }

    public String captureSnapshot(String saveDir) {
        Frame f = lastVideoFrame;
        return f != null ? frameConverter.saveSnapshot(f, saveDir, camera.getCameraCode()) : null;
    }

    private void updateStatus(String msg, boolean isConnected) {
        Platform.runLater(() -> {
            statusMessage.set(msg);
            connected.set(isConnected);
        });
    }

    public FrameGrabber getGrabber() { return grabber; }
    public ObjectProperty<WritableImage> currentFrameProperty() { return currentFrame; }
    public BooleanProperty connectedProperty() { return connected; }
    public StringProperty statusMessageProperty() { return statusMessage; }
    public IntegerProperty fpsProperty() { return fpsProperty; }
    public MonCamera getCamera() { return camera; }
    public void setOnConnected(Runnable cb) { this.onConnected = cb; }
    public void setOnDisconnected(Runnable cb) { this.onDisconnected = cb; }

    /**
     * 用于停止阻塞的消费者
     */
    public static class PoisonFrame extends Frame {
        public static final PoisonFrame VIDEO = new PoisonFrame();
        public static final PoisonFrame AUDIO = new PoisonFrame();
    }
}