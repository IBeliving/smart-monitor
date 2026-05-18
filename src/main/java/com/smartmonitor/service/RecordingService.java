package com.smartmonitor.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartmonitor.common.Result;
import com.smartmonitor.config.AppConfig;
import com.smartmonitor.entity.MonCamera;
import com.smartmonitor.entity.MonRecording;
import com.smartmonitor.mapper.MonRecordingMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;

/**
 * 录像管理服务
 */
@Service
public class RecordingService {

    private static final Logger log = LoggerFactory.getLogger(RecordingService.class);

    private final ExecutorService recordingExecutor;
    private final MonRecordingMapper recordingMapper;
    private final CameraService cameraService;
    private final AudioService audioService;
    private final AppConfig appConfig;

    /** 活跃录像任务: cameraId → task */
    private final Map<Integer, RecordingTask> activeTasks = new ConcurrentHashMap<>();

    @Autowired
    public RecordingService(@Qualifier("recordingExecutor") ExecutorService recordingExecutor,
                            MonRecordingMapper recordingMapper,
                            CameraService cameraService,
                            AudioService audioService,
                            AppConfig appConfig) {
        this.recordingExecutor = recordingExecutor;
        this.recordingMapper = recordingMapper;
        this.audioService = audioService;
        this.cameraService = cameraService;
        this.appConfig = appConfig;
    }

    /**
     * 开始录像
     */
    public Result<Void> startRecording(MonCamera camera, int recordType, VideoStreamTask streamTask) {
        Integer cameraId = camera.getId();

        if (activeTasks.containsKey(cameraId)) {
            return Result.fail("该摄像头正在录像中");
        }

        if (streamTask == null) {
            return Result.fail("视频流任务未启动，无法录像");
        }

        // 设置标志位
        camera.setRecording(1);

        RecordingTask task = new RecordingTask(
                camera,
                appConfig.getRecording().getSaveDir(),
                appConfig.getRecording().getFormat(),
                recordType,
                recordingMapper,
                streamTask,
                audioService
        );

        activeTasks.put(cameraId, task);
        recordingExecutor.submit(task);
        cameraService.updateRecordingStatus(cameraId, 1);

        log.info("录像已开始: {}", camera.getCameraName());
        return Result.ok();
    }

    /**
     * 停止录像
     */
    public Result<Void> stopRecording(Integer cameraId) {
        RecordingTask task = activeTasks.remove(cameraId);
        if (task == null) {
            return Result.fail("该摄像头未在录像");
        }

        task.stop();
        cameraService.updateRecordingStatus(cameraId, 0);

        log.info("录像已停止: {}", task.getCamera().getCameraName());
        return Result.ok();
    }

    /**
     * 是否正在录像
     */
    public boolean isRecording(Integer cameraId) {
        RecordingTask task = activeTasks.get(cameraId);
        return task != null && task.isRunning();
    }

    /**
     * 分页查询录像列表
     */
    public IPage<MonRecording> getRecordingPage(int pageNum, int pageSize,
                                                Integer cameraId,
                                                String startDate, String endDate) {
        Page<MonRecording> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<MonRecording> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MonRecording::getDeleted, 0);

        if (cameraId != null) {
            wrapper.eq(MonRecording::getCameraId, cameraId);
        }
        if (startDate != null && !startDate.isEmpty()) {
            wrapper.ge(MonRecording::getStartTime, startDate + " 00:00:00");
        }
        if (endDate != null && !endDate.isEmpty()) {
            wrapper.le(MonRecording::getStartTime, endDate + " 23:59:59");
        }

        wrapper.orderByDesc(MonRecording::getCreatedAt);
        return recordingMapper.selectPage(page, wrapper);
    }

    /**
     * 删除录像记录
     */
    public Result<Void> deleteRecording(Integer id) {
        MonRecording recording = recordingMapper.selectById(id);
        if (recording == null) return Result.fail("记录不存在");

        // 删除文件
        if (recording.getFilePath() != null) {
            File file = new File(recording.getFilePath());
            if (file.exists()) file.delete();
        }

        recordingMapper.deleteById(id);
        return Result.ok();
    }

    /**
     * 获取所有录像文件
     */
    public List<MonRecording> getAllRecordings() {
        LambdaQueryWrapper<MonRecording> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MonRecording::getDeleted, 0)
                .orderByDesc(MonRecording::getCreatedAt);
        return recordingMapper.selectList(wrapper);
    }

    @PreDestroy
    public void stopAll() {
        activeTasks.values().forEach(RecordingTask::stop);
        activeTasks.clear();
    }
}