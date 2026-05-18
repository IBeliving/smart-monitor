package com.smartmonitor.service;

import com.smartmonitor.entity.MonCamera;
import com.smartmonitor.entity.MonRecording;
import com.smartmonitor.mapper.MonRecordingMapper;
import com.smartmonitor.util.DateTimeUtil;
import org.bytedeco.ffmpeg.global.avcodec;
import org.bytedeco.ffmpeg.global.avutil;
import org.bytedeco.javacv.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.*;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.bytedeco.ffmpeg.global.avcodec.AV_CODEC_ID_H264;
import static org.bytedeco.ffmpeg.global.avcodec.AV_CODEC_ID_MPEG4;
import static org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_YUV420P;

/**
 * 录像后台任务
 * 复用 {@link VideoStreamTask} 的 grabber，避免重复连接摄像头
 */
public class RecordingTask implements Runnable {

    private static final Logger log = LoggerFactory.getLogger(RecordingTask.class);
    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final MonCamera camera;
    private final String saveDir;
    private final String format;
    private final int recordType;
    private final MonRecordingMapper recordingMapper;
    private final VideoStreamTask streamTask;
    private final AudioService audioService;
    private final AtomicBoolean running = new AtomicBoolean(true);

    private FFmpegFrameRecorder recorder;
    private String filePath;
    private MonRecording recordingEntity;
    private int targetFps;

    public RecordingTask(MonCamera camera, String saveDir, String format,
                         int recordType, MonRecordingMapper recordingMapper,
                         VideoStreamTask streamTask, AudioService audioService) {
        this.camera = camera;
        this.saveDir = saveDir;
        this.format = format;
        this.recordType = recordType;
        this.recordingMapper = recordingMapper;
        this.streamTask = streamTask;
        this.audioService = audioService;
        this.targetFps = camera.getFps() != null ? camera.getFps() : 25;
    }

    @Override
    public void run() {
        try {
            init();
            record();
        } catch (Exception e) {
            log.error("录像异常 [{}]", camera.getCameraName(), e);
            updateRecordStatus(2);
        } finally {
            streamTask.stopRecording();
            release();
        }
    }

    private void init() throws Exception {
        // 准备目录和文件名
        String dateDir = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        File dir = new File(saveDir, camera.getCameraCode() + "/" + dateDir);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("无法创建录像目录: " + dir);
        }

        String fileName = camera.getCameraCode() + "_" +
                DateTimeUtil.nowCompact() + "." + format;
        filePath = new File(dir, fileName).getAbsolutePath();

        // 获取视频参数
        FrameGrabber grabber = waitForGrabber(5000);
        int width = 1280, height = 720;
        if (grabber != null) {
            int w = grabber.getImageWidth();
            int h = grabber.getImageHeight();
            if (w > 0 && h > 0) { width = w; height = h; }
        }

        log.info("初始化录像: {}x{} @{}fps [{}] → {}",
                width, height, targetFps,
                streamTask.isHasAudio() ? "含音频" : "无音频", filePath);

        // 初始化录像器（音频通道由audioService决定）
        recorder = new FFmpegFrameRecorder(filePath, width, height);
        recorder.setFormat(format);
        recorder.setVideoCodec(AV_CODEC_ID_H264);
        recorder.setPixelFormat(avutil.AV_PIX_FMT_YUV420P); // JavaFX 只支持 YUV420P

        recorder.setFrameRate(targetFps);
        recorder.setVideoBitrate(2_000_000);
        recorder.setVideoOption("preset", "ultrafast");
        recorder.setVideoOption("tune", "zerolatency");
        recorder.setVideoOption("crf", "23");
        recorder.setOption("movflags", "faststart");

        audioService.configure(recorder, streamTask);
        recorder.start();

        // ★ 记录录制开始的系统时间（微秒），作为统一时钟基准
        long recordingStartTimeUs = System.nanoTime() / 1000;

        // 将时钟基准传给音频服务
        audioService.start(recordingStartTimeUs);

        // 通知VideoStreamTask开始推帧，同时传入时间基准
        streamTask.startRecording(recordingStartTimeUs);

        saveRecordEntity(width, height, fileName);

        log.info("录像初始化完成: {}", camera.getCameraName());
    }

    private void record() throws Exception {
        long startTime   = System.currentTimeMillis();
        long frameCount  = 0;

        while (running.get()) {
            Frame frame = streamTask.pollVideoFrame(500);
            if (frame == null) {
                if (!running.get()) break;
                continue;
            }
            if (frame instanceof VideoStreamTask.PoisonFrame) break;
            if (frame.image == null) continue;

            try {
                long videoTimestampUs = frame.timestamp;

                recorder.setTimestamp(videoTimestampUs);
                recorder.record(frame);
                frameCount++;

                // ★ 每录一帧视频，通知AudioService当前视频进度
                // 音频写入时会与此时间戳对比，防止音频超出视频范围
                audioService.updateVideoTimestamp(videoTimestampUs);

            } catch (Exception e) {
                log.warn("录制帧失败: {}", e.getMessage());
            }
        }

        long duration = (System.currentTimeMillis() - startTime) / 1000;
        updateRecordFinish(duration, new File(filePath).length());
    }

    private void release() {
        // ★ 正确的关闭顺序
        // 1. 先停止音频（阻止新音频写入）
        audioService.stop();

        // 2. 再关闭recorder（flush缓冲区，写入文件尾）
        try {
            if (recorder != null) {
                recorder.stop();
                recorder.release();
                recorder = null;
            }
        } catch (Exception e) {
            log.warn("关闭录像器异常: {}", e.getMessage());
        }

        log.info("录像资源释放完成: {}", camera.getCameraName());
    }

    private FrameGrabber waitForGrabber(long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            FrameGrabber g = streamTask.getGrabber();
            if (g != null) return g;
            try { Thread.sleep(100); } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        log.warn("等待Grabber超时");
        return null;
    }

    private void saveRecordEntity(int width, int height, String fileName) {
        String now = LocalDateTime.now().format(DATETIME_FMT);
        recordingEntity = new MonRecording();
        recordingEntity.setCameraId(camera.getId());
        recordingEntity.setCameraName(camera.getCameraName());
        recordingEntity.setFileName(fileName);
        recordingEntity.setFilePath(filePath);
        recordingEntity.setFormat(format);
        recordingEntity.setWidth(width);
        recordingEntity.setHeight(height);
        recordingEntity.setRecordType(recordType);
        recordingEntity.setStartTime(now);
        recordingEntity.setStatus(0);
        recordingEntity.setFileSize(0L);
        recordingEntity.setDuration(0);
        recordingEntity.setDeleted(0);
        recordingEntity.setCreatedAt(now);
        recordingMapper.insert(recordingEntity);
    }

    private void updateRecordFinish(long duration, long fileSize) {
        if (recordingEntity.getId() == null) return;
        recordingEntity.setEndTime(LocalDateTime.now().format(DATETIME_FMT));
        recordingEntity.setDuration((int) duration);
        recordingEntity.setFileSize(fileSize);
        recordingEntity.setStatus(1);
        try { recordingMapper.updateById(recordingEntity); }
        catch (Exception e) { log.warn("更新录像记录失败: {}", e.getMessage()); }
    }

    private void updateRecordStatus(int status) {
        if (recordingEntity.getId() == null) return;
        recordingEntity.setStatus(status);
        try { recordingMapper.updateById(recordingEntity); }
        catch (Exception e) { log.warn("更新录像状态失败: {}", e.getMessage()); }
    }

    public void stop() {
        running.set(false);
        streamTask.stopRecording(); // 确保队列消费者被唤醒
    }

    public boolean isRunning() { return running.get(); }
    public String getFilePath() { return filePath; }
    public MonCamera getCamera() { return camera; }
}