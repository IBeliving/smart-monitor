package com.smartmonitor.service;

import com.smartmonitor.entity.MonCamera;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;

/**
 * 视频流管理服务
 * 管理所有摄像头视频流的生命周期
 */
@Service
public class VideoStreamService {

    private static final Logger log = LoggerFactory.getLogger(VideoStreamService.class);

    private final ExecutorService videoExecutor;
    private final CameraService cameraService;

    /** 活跃的视频流任务: cameraId → task */
    private final Map<Integer, VideoStreamTask> activeTasks = new ConcurrentHashMap<>();

    @Autowired
    public VideoStreamService(@Qualifier("videoExecutor") ExecutorService videoExecutor,
                              CameraService cameraService) {
        this.videoExecutor = videoExecutor;
        this.cameraService = cameraService;
    }

    /**
     * 启动摄像头视频流
     */
    public VideoStreamTask startStream(MonCamera camera) {
        Integer cameraId = camera.getId();

        // 如果已经在运行，先停止
        stopStream(cameraId);

        VideoStreamTask task = new VideoStreamTask(camera);

        // 连接成功回调
        task.setOnConnected(() -> {
            cameraService.updateCameraStatus(cameraId, 1);
            log.info("摄像头上线: {}", camera.getCameraName());
        });

        // 断开回调
        task.setOnDisconnected(() -> {
            cameraService.updateCameraStatus(cameraId, 0);
            activeTasks.remove(cameraId);
            log.info("摄像头离线: {}", camera.getCameraName());
        });

        activeTasks.put(cameraId, task);
        videoExecutor.submit(task);

        log.info("视频流已启动: {} (id={})", camera.getCameraName(), cameraId);
        return task;
    }

    /**
     * 停止摄像头视频流
     */
    public void stopStream(Integer cameraId) {
        VideoStreamTask task = activeTasks.remove(cameraId);
        if (task != null) {
            task.stop();
            cameraService.updateCameraStatus(cameraId, 0);
            log.info("视频流已停止: id={}", cameraId);
        }
    }

    /**
     * 获取活跃任务
     */
    public VideoStreamTask getActiveTask(Integer cameraId) {
        return activeTasks.get(cameraId);
    }

    /**
     * 获取所有活跃任务
     */
    public Collection<VideoStreamTask> getAllActiveTasks() {
        return activeTasks.values();
    }

    /**
     * 是否有活跃流
     */
    public boolean isStreaming(Integer cameraId) {
        VideoStreamTask task = activeTasks.get(cameraId);
        return task != null && task.isRunning();
    }

    /**
     * 活跃流数量
     */
    public int getActiveCount() {
        return activeTasks.size();
    }

    /**
     * 停止所有流
     */
    @PreDestroy
    public void stopAll() {
        log.info("正在停止所有视频流...");
        activeTasks.values().forEach(VideoStreamTask::stop);
        activeTasks.clear();
    }
}