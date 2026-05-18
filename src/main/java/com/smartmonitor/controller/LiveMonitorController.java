package com.smartmonitor.controller;

import com.smartmonitor.component.VideoGrid;
import com.smartmonitor.entity.MonCamera;
import com.smartmonitor.service.*;
import com.smartmonitor.util.WatermarkRenderer;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.URL;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LiveMonitorController implements Initializable {

    private static final Logger log = LoggerFactory.getLogger(LiveMonitorController.class);

    @FXML private VideoGrid videoGrid;
    @FXML private ComboBox<MonCamera> cameraSelectBox;
    @FXML private Label streamStatusLabel;

    @Autowired private CameraService cameraService;
    @Autowired private VideoStreamService videoStreamService;
    @Autowired private SnapshotService snapshotService;
    @Autowired private RecordingService recordingService;
    @Autowired private WatermarkRenderer watermarkRenderer;
    @Autowired private SystemConfigService configService;


    /** 视频任务映射: cameraId → task */
    private final Map<Integer, VideoStreamTask> streamTasks = new ConcurrentHashMap<>();

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setupVideoGrid();
        loadCameras();
        updateStatus();
    }

    private void setupVideoGrid() {
        log.info("LiveMonitorController 设置视频网格服务");
        log.info("SnapshotService: {}", snapshotService != null ? "已注入" : "null");
        log.info("RecordingService: {}", recordingService != null ? "已注入" : "null");
        log.info("WatermarkRenderer: {}", watermarkRenderer != null ? "已注入" : "null");
        log.info("SystemConfigService: {}", configService != null ? "已注入" : "null");

        videoGrid.setSnapshotService(snapshotService);
        videoGrid.setRecordingService(recordingService);
        videoGrid.setWatermarkRenderer(watermarkRenderer);
        videoGrid.setConfigService(configService);

        videoGrid.setOnVideoPanelClose(panel -> {
            VideoStreamTask task = panel.getStreamTask();
            if (task != null) {
                videoStreamService.stopStream(task.getCamera().getId());
                streamTasks.remove(task.getCamera().getId());
                updateStatus();
            }
        });
    }

    private void loadCameras() {
        List<MonCamera> cameras = cameraService.getEnabledCameras();
        ObservableList<MonCamera> items = FXCollections.observableArrayList(cameras);
        cameraSelectBox.setItems(items);
        cameraSelectBox.setConverter(new javafx.util.StringConverter<MonCamera>() {
            @Override
            public String toString(MonCamera camera) {
                return camera != null ? camera.getCameraName() : "";
            }

            @Override
            public MonCamera fromString(String string) {
                return null;
            }
        });
    }

    @FXML
    private void onAddCamera() {
        MonCamera camera = cameraSelectBox.getValue();
        if (camera == null) return;

        // 检查是否已经在监控中
        if (streamTasks.containsKey(camera.getId())) {
            log.info("摄像头已在监控中: {}", camera.getCameraName());
            return;
        }

        // 启动视频流
        VideoStreamTask task = videoStreamService.startStream(camera);
        streamTasks.put(camera.getId(), task);

        // 添加到视频网格
        videoGrid.addVideoPanel(task);
        updateStatus();

        log.info("添加摄像头到监控: {}", camera.getCameraName());
    }

    @FXML
    private void onClearAll() {
        // 停止所有视频流
        streamTasks.keySet().forEach(videoStreamService::stopStream);
        streamTasks.clear();

        // 清空视频网格
        videoGrid.clear();
        updateStatus();

        log.info("已清空所有监控视频");
    }

    @FXML
    private void onLayout1x1() {
        videoGrid.setLayoutType(VideoGrid.LayoutType.LAYOUT_1x1);
    }

    @FXML
    private void onLayout2x2() {
        videoGrid.setLayoutType(VideoGrid.LayoutType.LAYOUT_2x2);
    }

    @FXML
    private void onLayout3x3() {
        videoGrid.setLayoutType(VideoGrid.LayoutType.LAYOUT_3x3);
    }

    @FXML
    private void onLayout4x4() {
        videoGrid.setLayoutType(VideoGrid.LayoutType.LAYOUT_4x4);
    }

    @FXML
    private void onStartAll() {
        List<MonCamera> cameras = cameraService.getEnabledCameras();
        for (MonCamera camera : cameras) {
            if (!streamTasks.containsKey(camera.getId())) {
                VideoStreamTask task = videoStreamService.startStream(camera);
                streamTasks.put(camera.getId(), task);
                videoGrid.addVideoPanel(task);
            }
        }
        updateStatus();
        log.info("已启动所有摄像头");
    }

    @FXML
    private void onStopAll() {
        onClearAll();
    }

    @FXML
    private void onRefresh() {
        loadCameras();
        updateStatus();
        log.info("已刷新摄像头列表");
    }

    private void updateStatus() {
        int onlineCount = videoStreamService.getActiveCount();
        int totalCount = cameraService.getEnabledCameras().size();
        streamStatusLabel.setText(String.format("在线: %d/%d", onlineCount, totalCount));
    }

    /**
     * 清理资源
     */
    public void destroy() {
        onClearAll();
        log.info("实时监控控制器资源已释放");
    }

    /**
     * 由于切换菜单栏, 导致视频网格布局丢失, 需要重新设置
     */
    public void resetVideoGridLayout() {
        if (streamTasks == null || streamTasks.isEmpty()) {
            return;
        }

        List<VideoStreamTask> list = new ArrayList<>(streamTasks.values());

        // 倒序遍历
        for (int i = list.size() - 1; i >= 0; i--) {
            VideoStreamTask task = list.get(i);
            videoGrid.addVideoPanel(task);
            updateStatus();

            log.info("添加摄像头到监控: {}", task.getCamera().getCameraName());
        }
        // 根据streamTasks的大小设置布局
        // 布局有1X1, 2X2, 3X3, 4X4四种选择
        int size = streamTasks.size();
        if (size <= 1) videoGrid.setLayoutType(VideoGrid.LayoutType.LAYOUT_1x1);
        else if (size <= 4) videoGrid.setLayoutType(VideoGrid.LayoutType.LAYOUT_2x2);
        else if (size <= 9) videoGrid.setLayoutType(VideoGrid.LayoutType.LAYOUT_3x3);
        else if (size <= 16) videoGrid.setLayoutType(VideoGrid.LayoutType.LAYOUT_4x4);
        else videoGrid.setLayoutType(VideoGrid.LayoutType.LAYOUT_1x1); // 默认布局
    }
}