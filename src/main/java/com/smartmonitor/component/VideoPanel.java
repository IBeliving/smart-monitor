package com.smartmonitor.component;

import com.smartmonitor.common.Toast;
import com.smartmonitor.entity.MonCamera;
import com.smartmonitor.service.RecordingService;
import com.smartmonitor.service.SnapshotService;
import com.smartmonitor.service.SystemConfigService;
import com.smartmonitor.service.VideoStreamTask;
import com.smartmonitor.util.WatermarkRenderer;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 单路视频面板组件
 * 显示单个摄像头的视频画面和控制按钮
 */
public class VideoPanel extends VBox {

    private static final Logger log = LoggerFactory.getLogger(VideoPanel.class);

    /** 水印层 - 透明Canvas叠加在视频之上 */
    private final Canvas watermarkLayer;

    /** 视频画面 */
    private final ImageView videoView;
    private final StackPane videoContainer;

    /** 摄像头信息 */
    private final Label cameraNameLabel;
    private final Label statusLabel;
    private final Label fpsLabel;

    /** 控制按钮 */
    private final HBox controlBox;
    private final Button snapshotBtn;
    private final Button recordBtn;
    private final Button fullscreenBtn;
    private final Button closeBtn;

    /** 视频任务 */
    private final ObjectProperty<VideoStreamTask> streamTask = new SimpleObjectProperty<>();

    /** 录像状态 */
    private final SimpleBooleanProperty recording = new SimpleBooleanProperty(false);

    /** 摄像头信息 */
    private MonCamera camera;

    /** 截图服务 */
    private SnapshotService snapshotService;

    /** 录像服务 */
    private RecordingService recordingService;

    /** 系统配置服务 */
    private SystemConfigService configService;
    /** 水印渲染器 */
    private WatermarkRenderer watermarkRenderer;

    /** 水印配置缓存 */
    private WatermarkRenderer.WatermarkConfig watermarkConfig;
    private long lastConfigLoadTime = 0;
    private static final long CONFIG_CACHE_TIME = 5000; // 5秒缓存

    /** 回调 */
    private Runnable onClose;
    private Runnable onFullscreen;

    // ---- 在 VideoPanel 中新增常量（与 VideoGrid 保持一致）----
    public static final double INFO_BAR_H    = 30;
    public static final double CONTROL_BAR_H = 36;
    private static final double NON_VIDEO_H   = INFO_BAR_H + CONTROL_BAR_H;

    public VideoPanel() {
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        // 视频显示区域
        videoView = new ImageView();
        videoView.setPreserveRatio(true); // 保持视频源自身宽高比，不拉伸
        videoView.setFitWidth(320);
        videoView.setFitHeight(180);

        // 水印层 - 透明Canvas
        watermarkLayer = new Canvas(320, 180);
        watermarkLayer.setMouseTransparent(true); // 鼠标事件穿透，不阻挡视频交互

        videoContainer = new StackPane();
        videoContainer.getChildren().addAll(videoView, watermarkLayer);
        videoContainer.setStyle("-fx-background-color: #000000;");
        videoContainer.setMaxWidth(Double.MAX_VALUE);   // 允许无限宽
        videoContainer.setMinWidth(0);                  // 允许收缩
        VBox.setVgrow(videoContainer, Priority.ALWAYS); // 垂直方向占满剩余空间

        // ✅ videoView 控制容器大小
        videoContainer.widthProperty().addListener((obs, oldW, newW) -> {
            videoView.setFitWidth(newW.doubleValue());
        });

        videoContainer.heightProperty().addListener((obs, oldH, newH) -> {
            videoView.setFitHeight(newH.doubleValue());
        });

        // ✅ 水印层监听 videoView 的实际尺寸，而不是容器尺寸
        videoView.boundsInParentProperty().addListener((obs, oldBounds, newBounds) -> {
            double width = newBounds.getWidth();
            double height = newBounds.getHeight();
            double x = newBounds.getMinX();
            double y = newBounds.getMinY();

            if (width > 0 && height > 0) {
                // 设置 Canvas 的位置和尺寸，与 videoView 完全重叠
                watermarkLayer.setLayoutX(x);
                watermarkLayer.setLayoutY(y);
                watermarkLayer.setWidth(width);
                watermarkLayer.setHeight(height);

                // 延迟重绘，避免频繁触发
                Platform.runLater(this::redrawWatermark);
            }
        });

        // ---- 信息栏：固定高度 ----
        HBox infoBox = new HBox(10);
        infoBox.setAlignment(Pos.CENTER_LEFT);
        infoBox.setPadding(new Insets(4, 12, 4, 12));
        infoBox.setMinHeight(INFO_BAR_H);
        infoBox.setPrefHeight(INFO_BAR_H);
        infoBox.setMaxHeight(INFO_BAR_H);
        VBox.setVgrow(infoBox, Priority.NEVER);
        infoBox.setStyle(
                "-fx-background-color: rgba(16,24,48,0.85); " +
                        "-fx-border-color: rgba(0,200,255,0.2); " +
                        "-fx-border-width: 1 1 0 1;"
        );

        cameraNameLabel = new Label("未连接");
        cameraNameLabel.setStyle(
                "-fx-text-fill: #ffffff; -fx-font-size: 13px; -fx-font-weight: bold;");

        statusLabel = new Label("离线");
        statusLabel.setStyle("-fx-text-fill: #666666; -fx-font-size: 11px;");

        fpsLabel = new Label("0 FPS");
        fpsLabel.setStyle("-fx-text-fill: #888888; -fx-font-size: 11px;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        infoBox.getChildren().addAll(cameraNameLabel, spacer, statusLabel, fpsLabel);

        // ---- 控制栏：固定高度 ----
        controlBox = new HBox(6);
        controlBox.setAlignment(Pos.CENTER);
        controlBox.setPadding(new Insets(8, 12, 8, 12));
        controlBox.setMinHeight(CONTROL_BAR_H);
        controlBox.setPrefHeight(CONTROL_BAR_H);
        controlBox.setMaxHeight(CONTROL_BAR_H);
        VBox.setVgrow(controlBox, Priority.NEVER);
        controlBox.setStyle(
                "-fx-background-color: rgba(16,24,48,0.85); " +
                        "-fx-border-color: rgba(0,200,255,0.2); " +
                        "-fx-border-width: 0 1 1 1;"
        );

        snapshotBtn   = createControlButton("📷", "截图");
        recordBtn     = createControlButton("🎬", "开始录像");
        fullscreenBtn = createControlButton("⛶",  "全屏");
        closeBtn      = createControlButton("❌", "关闭");
        controlBox.getChildren().addAll(snapshotBtn, recordBtn, fullscreenBtn, closeBtn);

        setStyle(
                "-fx-border-color: rgba(0,200,255,0.3); " +
                        "-fx-border-width: 1; " +
                        "-fx-background-color: #0a0e1a;"
        );
        getChildren().addAll(videoContainer, infoBox, controlBox);

        setupBindings();
    }

    private Button createControlButton(String icon, String tooltip) {
        Button btn = new Button(icon);
        btn.setPrefWidth(36);
        btn.setPrefHeight(36);
        btn.setStyle("-fx-background-color: rgba(255, 255, 255, 0.1); -fx-text-fill: #ffffff; -fx-font-size: 14px; -fx-background-radius: 4;");
        btn.setTooltip(new javafx.scene.control.Tooltip(tooltip));
        btn.setCursor(javafx.scene.Cursor.HAND);

        btn.setOnMouseEntered(e -> btn.setStyle("-fx-background-color: rgba(0, 200, 255, 0.3); -fx-text-fill: #ffffff; -fx-font-size: 14px; -fx-background-radius: 4;"));
        btn.setOnMouseExited(e -> btn.setStyle("-fx-background-color: rgba(255, 255, 255, 0.1); -fx-text-fill: #ffffff; -fx-font-size: 14px; -fx-background-radius: 4;"));

        return btn;
    }

    private void setupBindings() {
        // 视频流任务绑定
        streamTask.addListener((obs, oldTask, newTask) -> {
            if (oldTask != null) {
                // 解绑旧任务
                videoView.imageProperty().unbind();
                statusLabel.textProperty().unbind();
                fpsLabel.textProperty().unbind();
            }

            if (newTask != null) {
                // 绑定新任务
                videoView.imageProperty().bind(newTask.currentFrameProperty());
                statusLabel.textProperty().bind(newTask.statusMessageProperty());
                fpsLabel.textProperty().bind(newTask.fpsProperty().asString("%d FPS"));

                // 更新摄像头信息
                camera = newTask.getCamera();
                if (camera != null) {
                    cameraNameLabel.setText(camera.getCameraName());
                }
            }
        });

        // 录像状态绑定
        recording.addListener((obs, oldVal, newVal) -> {
            if (newVal) {
                recordBtn.setText("⏹️");
                recordBtn.setTooltip(new javafx.scene.control.Tooltip("停止录像"));
                recordBtn.setStyle("-fx-background-color: rgba(255, 68, 68, 0.3); -fx-text-fill: #ff4444; -fx-font-size: 14px; -fx-background-radius: 4;");
            } else {
                recordBtn.setText("🎬");
                recordBtn.setTooltip(new javafx.scene.control.Tooltip("开始录像"));
                recordBtn.setStyle("-fx-background-color: rgba(255, 255, 255, 0.1); -fx-text-fill: #ffffff; -fx-font-size: 14px; -fx-background-radius: 4;");
            }
        });

        // 按钮事件
        snapshotBtn.setOnAction(e -> captureSnapshot());
        recordBtn.setOnAction(e -> toggleRecording());
        fullscreenBtn.setOnAction(e -> {
            if (onFullscreen != null) onFullscreen.run();
        });
        closeBtn.setOnAction(e -> {
            if (onClose != null) onClose.run();
        });
    }

    /**
     * 截图
     */
    private void captureSnapshot() {
        log.info("开始截图...");
        if (streamTask.get() != null && snapshotService != null) {
            if (shouldDrawWatermark()) { // 是否需要绘制水印
                try {
                    // 对整个videoContainer进行快照（包含视频和水印层）
                    WritableImage snapshot = videoContainer.snapshot(null, null);

                    String path = snapshotService.captureWithImage(camera.getId(), snapshot);
                    if (path != null) {
                        log.info("截图成功: {}", path);
                        Toast.show("截图成功", 2000, this.getScene().getWindow());
                    } else {
                        Toast.show("截图失败", 2000, this.getScene().getWindow());
                    }
                } catch (Exception e) {
                    log.error("截图失败", e);
                    Toast.show("截图失败: " + e.getMessage(), 2000, this.getScene().getWindow());
                }
            } else {
                String path = snapshotService.capture(camera.getId());
                if (path != null) {
                    log.info("截图成功: {}", path);
                    Toast.show("截图成功", 2000, this.getScene().getWindow());
                }
            }
        }
    }

    /**
     * 切换录像状态
     */
    private void toggleRecording() {
        if (recordingService == null) {
            recording.set(false);
            return;
        }

        recording.set(!recording.get());
        log.info("录像状态: {}", recording.get());
        if (recording.get() && streamTask.get() != null) {
            // 传递 streamTask 给 RecordingService
            recordingService.startRecording(camera, 0, streamTask.get());
        } else {
            recordingService.stopRecording(camera.getId());
        }
    }

    // ---- 公共方法 ----

    /**
     * 设置视频流任务
     */
    public void setStreamTask(VideoStreamTask task) {
        streamTask.set(task);
    }

    /**
     * 获取视频流任务
     */
    public VideoStreamTask getStreamTask() {
        return streamTask.get();
    }

    /**
     * 视频流任务属性
     */
    public ObjectProperty<VideoStreamTask> streamTaskProperty() {
        return streamTask;
    }

    /**
     * 设置摄像头
     */
    public void setCamera(MonCamera camera) {
        this.camera = camera;
        if (camera != null) {
            cameraNameLabel.setText(camera.getCameraName());
        }
    }

    /**
     * 获取摄像头
     */
    public MonCamera getCamera() {
        return camera;
    }

    /**
     * 设置截图服务
     */
    public void setSnapshotService(SnapshotService snapshotService) {
        this.snapshotService = snapshotService;
    }

    /**
     * 设置录像服务
     */
    public void setRecordingService(RecordingService recordingService) {
        this.recordingService = recordingService;
        log.debug("VideoPanel 设置录像服务: {}", recordingService != null ? "已注入" : "null");
    }

    public void setConfigService(SystemConfigService configService) {
        this.configService = configService;
        log.debug("VideoPanel 设置配置服务: {}", configService != null ? "已注入" : "null");
    }

    public void setWatermarkRenderer(WatermarkRenderer watermarkRenderer) {
        this.watermarkRenderer = watermarkRenderer;
        log.debug("VideoPanel 设置水印渲染器: {}", watermarkRenderer != null ? "已注入" : "null");

        // 设置后立即绘制一次水印
        if (watermarkRenderer != null) {
            Platform.runLater(this::redrawWatermark);
        }
    }

    /**
     * 设置关闭回调
     */
    public void setOnClose(Runnable onClose) {
        this.onClose = onClose;
    }

    /**
     * 设置全屏回调
     */
    public void setOnFullscreen(Runnable onFullscreen) {
        this.onFullscreen = onFullscreen;
    }

    /**
     * 设置是否正在录像
     */
    public void setRecording(boolean recording) {
        this.recording.set(recording);
    }

    /**
     * 是否正在录像
     */
    public boolean isRecording() {
        return recording.get();
    }

    /**
     * 录像状态属性
     */
    public SimpleBooleanProperty recordingProperty() {
        return recording;
    }

    /**
     * 清除视频
     */
    public void clear() {
        videoView.setImage(null);
        cameraNameLabel.setText("未连接");
        statusLabel.setText("离线");
        fpsLabel.setText("0 FPS");
        streamTask.set(null);
        recording.set(false);
    }

    /**
     * 由 VideoGrid 调用，设置视频区域的精确尺寸
     * videoAreaW × videoAreaH 是纯视频画面区域，不含信息栏和控制栏
     *
     * @param videoAreaW 视频区域宽度（= 面板宽）
     * @param videoAreaH 视频区域高度（= 面板高 - 信息栏高 - 控制栏高）
     */
    public void setVideoAreaSize(double videoAreaW, double videoAreaH) {
        // 直接设置 videoView 的约束尺寸
        // videoContainer 的监听器后续也会同步跟随容器实际尺寸
        videoView.setFitWidth(videoAreaW);
        videoView.setFitHeight(videoAreaH);
    }


    /**
     * 设置视频大小
     */
    public void setVideoSize(double width, double height) {
        videoView.setFitWidth(width);
        videoView.setFitHeight(height);
    }

    /**
     * 获取视频视图
     */
    public ImageView getVideoView() {
        return videoView;
    }

    /**
     * 获取摄像头名称标签
     */
    public Label getCameraNameLabel() {
        return cameraNameLabel;
    }

    /**
     * 获取状态标签
     */
    public Label getStatusLabel() {
        return statusLabel;
    }

    /**
     * 获取FPS标签
     */
    public Label getFpsLabel() {
        return fpsLabel;
    }

    /**
     * 获取控制按钮
     */
    public Button getSnapshotBtn() { return snapshotBtn; }
    public Button getRecordBtn() { return recordBtn; }
    public Button getFullscreenBtn() { return fullscreenBtn; }
    public Button getCloseBtn() { return closeBtn; }

    /**
     * 重绘水印层
     */
    private void redrawWatermark() {
        if (!shouldDrawWatermark()) {
            // 清空水印层
            clearWatermark();
            return;
        }

        try {
            // 获取水印配置
            WatermarkRenderer.WatermarkConfig config = getWatermarkConfig();

            if (config != null && config.isEnabled() && watermarkRenderer != null) {
                // 先清空
                clearWatermark();

                // 绘制水印
                watermarkRenderer.renderWatermark(watermarkLayer, config);
            }
        } catch (Exception e) {
            log.error("绘制水印失败", e);
        }
    }

    /**
     * 清空水印层
     */
    private void clearWatermark() {
        var gc = watermarkLayer.getGraphicsContext2D();
        gc.clearRect(0, 0, watermarkLayer.getWidth(), watermarkLayer.getHeight());
    }

    /**
     * 是否应该绘制水印
     */
    private boolean shouldDrawWatermark() {
        if (configService == null || watermarkRenderer == null) {
            return false;
        }
        return configService.getBoolConfig("watermark.enabled", false);
    }

    /**
     * 获取水印配置（带缓存）
     */
    private WatermarkRenderer.WatermarkConfig getWatermarkConfig() {
        long currentTime = System.currentTimeMillis();

        // 如果缓存有效，直接返回
        if (watermarkConfig != null &&
                (currentTime - lastConfigLoadTime) < CONFIG_CACHE_TIME) {
            return watermarkConfig;
        }

        // 重新加载配置
        if (configService != null) {
            watermarkConfig = loadWatermarkConfigFromService();
            lastConfigLoadTime = currentTime;
        }

        return watermarkConfig;
    }

    /**
     * 从配置服务加载水印配置
     */
    private WatermarkRenderer.WatermarkConfig loadWatermarkConfigFromService() {
        WatermarkRenderer.WatermarkConfig config = new WatermarkRenderer.WatermarkConfig();

        config.setEnabled(configService.getBoolConfig("watermark.enabled", false));
        config.setText(configService.getConfig("watermark.text",
                "智能监控系统\n机密资料 请勿外传\nConfidential"));

        // 加载颜色
        String colorHex = configService.getConfig("watermark.color", "#808080");
        try {
            config.setColor(Color.web(colorHex));
        } catch (Exception e) {
            config.setColor(Color.GRAY);
            log.warn("加载水印颜色失败，使用默认颜色", e);
        }

        config.setOpacity(configService.getIntConfig("watermark.opacity", 15));
        config.setFontSize(configService.getIntConfig("watermark.font.size", 20));
        config.setRotation(configService.getIntConfig("watermark.rotation", -30));
        config.setDensity(configService.getIntConfig("watermark.density", 3));
        config.setPosition(configService.getConfig("watermark.position", "全屏平铺"));

        return config;
    }

    /**
     * 刷新水印配置（配置更改后调用）
     */
    public void refreshWatermarkConfig() {
        watermarkConfig = null;
        lastConfigLoadTime = 0;
        redrawWatermark();
        log.debug("水印配置已刷新");
    }
}