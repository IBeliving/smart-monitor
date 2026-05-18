package com.smartmonitor.component;

import com.smartmonitor.service.RecordingService;
import com.smartmonitor.service.SnapshotService;
import com.smartmonitor.service.SystemConfigService;
import com.smartmonitor.service.VideoStreamTask;
import com.smartmonitor.util.WatermarkRenderer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 视频宫格布局组件
 * 管理多个视频面板的布局和显示
 */
public class VideoGrid extends ScrollPane {

    private static final Logger log = LoggerFactory.getLogger(VideoGrid.class);

    /** 内部真正的 GridPane */
    private final GridPane gridPane = new GridPane();

    /** 视频面板列表 */
    private final List<VideoPanel> videoPanels = new ArrayList<>();

    /** 当前布局 */
    private LayoutType layoutType = LayoutType.LAYOUT_1x1;

    /** 截图服务 */
    private SnapshotService snapshotService;

    /** 录像服务 */
    private RecordingService recordingService;

    /** 系统配置服务 */
    private SystemConfigService configService;

    /** 水印渲染器 */
    private WatermarkRenderer watermarkRenderer;

    /** 回调 */
    private OnVideoPanelClose onVideoPanelClose;

    /** 防止重复更新布局的标志 */
    private boolean updatingLayout = false;

    /** 视频标准宽高比 16:9 */
    private static final double VIDEO_ASPECT_RATIO = 16.0 / 9.0;

    /**
     * 信息栏固定高度（与 VideoPanel 中保持一致）
     */
    public static final double INFO_BAR_H    = 30;

    /**
     * 控制栏固定高度（与 VideoPanel 中保持一致）
     */
    public static final double CONTROL_BAR_H = 36;

    /**
     * 非视频区域总高度 = 信息栏 + 控制栏
     */
    public static final double NON_VIDEO_H   = INFO_BAR_H + CONTROL_BAR_H;


    public VideoGrid() {
        // ---- ScrollPane 配置 ----
        setFitToWidth(true);        // 宽度填满，不横向滚动
        setFitToHeight(false);      // 高度不强制填满，允许纵向滚动
        setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);   // 禁用横向滚动条
        setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED); // 需要时显示纵向滚动条
        setStyle("-fx-background: #0a0e1a; -fx-background-color: #0a0e1a;");

        // ---- 内部 GridPane 配置 ----
        gridPane.setHgap(8);
        gridPane.setVgap(8);
        gridPane.setPadding(new Insets(8));
        gridPane.setAlignment(Pos.TOP_LEFT);
        gridPane.setStyle("-fx-background-color: #0a0e1a;");
        gridPane.setMaxWidth(Double.MAX_VALUE);

        setContent(gridPane);

        // 监听 ScrollPane 可视宽度变化，重新计算布局
        viewportBoundsProperty().addListener((obs, oldBounds, newBounds) -> {
            if (!updatingLayout && newBounds.getWidth() > 0) {
                updateLayout();
            }
        });
    }


    /**
     * 布局类型
     */
    public enum LayoutType {
        LAYOUT_1x1(1, 1),
        LAYOUT_2x2(2, 2),
        LAYOUT_3x3(3, 3),
        LAYOUT_4x4(4, 4),
        LAYOUT_2x1(2, 1),
        LAYOUT_1x2(1, 2);

        final int rows;
        final int cols;

        LayoutType(int rows, int cols) {
            this.rows = rows;
            this.cols = cols;
        }

        public int getRows() { return rows; }
        public int getCols() { return cols; }
        public int getTotalSlots() { return rows * cols; }
    }

    /**
     * 切换布局
     */
    public void setLayoutType(LayoutType type) {
        this.layoutType = type;
        updateLayout();
    }

    /**
     * 获取当前布局
     */
    public LayoutType getLayoutType() {
        return layoutType;
    }

    /**
     * 添加视频面板
     */
    public VideoPanel addVideoPanel(VideoStreamTask streamTask) {
        VideoPanel panel = new VideoPanel();
        panel.setStreamTask(streamTask);
        panel.setSnapshotService(snapshotService);
        panel.setRecordingService(recordingService);
        panel.setConfigService(configService);
        panel.setWatermarkRenderer(watermarkRenderer);

        panel.setOnClose(() -> removeVideoPanel(panel));
        panel.setOnFullscreen(() -> handleFullscreen(panel));

        videoPanels.add(panel);
        updateLayout();

        return panel;
    }

    /**
     * 移除视频面板
     */
    public void removeVideoPanel(VideoPanel panel) {
        if (videoPanels.remove(panel)) {
            getChildren().remove(panel);
            updateLayout();
            if (onVideoPanelClose != null) {
                onVideoPanelClose.onClose(panel);
            }
        }
    }

    /**
     * 清空所有视频面板
     */
    public void clear() {
        videoPanels.clear();
        getChildren().clear();
    }

    /**
     * 更新布局
     */
    private void updateLayout() {
        if (updatingLayout) return;
        updatingLayout = true;

        try {
            gridPane.getChildren().clear();
            gridPane.getColumnConstraints().clear();
            gridPane.getRowConstraints().clear();

            int rows = layoutType.getRows();
            int cols = layoutType.getCols();
            int totalSlots = rows * cols;

            // ---- 1. 获取视口可用宽度 ----
            double viewportW = (getViewportBounds() != null && getViewportBounds().getWidth() > 0)
                    ? getViewportBounds().getWidth()
                    : Math.max(getWidth(), 800);

            double hgap    = gridPane.getHgap();
            double vgap    = gridPane.getVgap();
            double padH    = gridPane.getPadding().getLeft() + gridPane.getPadding().getRight();
            double padV    = gridPane.getPadding().getTop()  + gridPane.getPadding().getBottom();

            // ---- 2. 计算每个面板的宽度 ----
            // 面板宽 = (视口宽 - 左右内边距 - 列间隙总和) / 列数
            double panelW = (viewportW - padH - hgap * (cols - 1)) / cols;
            panelW = Math.max(panelW, 160); // 最小宽度兜底

            // ---- 3. 计算每个面板的高度 ----
            // 【关键】面板高 = 视频区域高（16:9 + 信息栏高 + 控制栏高
            // 视频区域宽 = 面板宽（面板没有额外内边距占用视频区域）
            // 视频区域高 = 面板宽 / (16/9)
            double videoAreaH = panelW / VIDEO_ASPECT_RATIO;
            double panelH     = videoAreaH + NON_VIDEO_H;  // 视频高 + 固定栏高

            // ---- 4. 列约束：固定宽度 ----
            for (int c = 0; c < cols; c++) {
                ColumnConstraints cc = new ColumnConstraints();
                cc.setPrefWidth(panelW);
                cc.setMinWidth(panelW);
                cc.setMaxWidth(panelW);
                cc.setHgrow(Priority.NEVER);
                gridPane.getColumnConstraints().add(cc);
            }

            // ---- 5. 行约束：固定高度 ----
            for (int r = 0; r < rows; r++) {
                RowConstraints rc = new RowConstraints();
                rc.setPrefHeight(panelH);
                rc.setMinHeight(panelH);
                rc.setMaxHeight(panelH);
                rc.setVgrow(Priority.NEVER);
                gridPane.getRowConstraints().add(rc);
            }

            // ---- 6. 设置 GridPane 总高度（让 ScrollPane 知道内容高度）----
            double totalGridH = panelH * rows + vgap * (rows - 1) + padV;
            gridPane.setPrefHeight(totalGridH);
            gridPane.setMinHeight(totalGridH);

            // ---- 7. 放置视频面板 ----
            int active = Math.min(videoPanels.size(), totalSlots);
            for (int i = 0; i < active; i++) {
                VideoPanel panel = videoPanels.get(i);
                int row = i / cols;
                int col = i % cols;
                applyPanelSize(panel, panelW, panelH);
                gridPane.add(panel, col, row);
            }

            // ---- 8. 占位空面板 ----
//            for (int i = active; i < totalSlots; i++) {
//                VideoPanel empty = createEmptyPanel(panelW, panelH);
//                int row = i / cols;
//                int col = i % cols;
//                gridPane.add(empty, col, row);
//            }

            log.debug("布局更新: {}x{}, 视口宽={}, 面板宽={}, 视频高={}, 面板高={}",
                    rows, cols, viewportW, panelW, videoAreaH, panelH);

        } finally {
            updatingLayout = false;
        }
    }

    /**
     * 设置面板固定尺寸，并通知面板内部视频区域的高度
     *
     * @param w 面板总宽
     * @param h 面板总高（含信息栏和控制栏）
     */
    private void applyPanelSize(VideoPanel panel, double w, double h) {
        panel.setPrefSize(w, h);
        panel.setMinSize(w, h);
        panel.setMaxSize(w, h);
        GridPane.setHgrow(panel, Priority.NEVER);
        GridPane.setVgrow(panel, Priority.NEVER);
        GridPane.setFillWidth(panel, false);
        GridPane.setFillHeight(panel, false);

        // 通知面板：视频区域高度 = 面板总高 - 信息栏 - 控制栏
        double videoAreaH = h - NON_VIDEO_H;
        panel.setVideoAreaSize(w, videoAreaH);
    }

    /**
     * 创建空占位面板
     */
    private VideoPanel createEmptyPanel(double w, double h) {
        VideoPanel panel = new VideoPanel();
        panel.setPrefSize(w, h);
        panel.setMinSize(w, h);
        panel.setMaxSize(w, h);
        panel.setStyle(
                "-fx-border-color: rgba(0,200,255,0.15); " +
                        "-fx-border-width: 1; " +
                        "-fx-border-style: dashed; " +
                        "-fx-background-color: rgba(16,24,48,0.5);"
        );
        return panel;
    }

    /**
     * 处理全屏
     */
    private void handleFullscreen(VideoPanel panel) {
        // 切换到1x1布局并显示该面板
        setLayoutType(LayoutType.LAYOUT_1x1);
        videoPanels.remove(panel);
        videoPanels.add(0, panel);
        updateLayout();
    }

    /**
     * 设置截图服务
     */
    public void setSnapshotService(SnapshotService snapshotService) {
        this.snapshotService = snapshotService;
        videoPanels.forEach(panel -> panel.setSnapshotService(snapshotService));
    }

    /**
     * 设置录像服务
     */
    public void setRecordingService(RecordingService recordingService) {
        this.recordingService = recordingService;
        log.info("VideoGrid 设置录像服务: {}", recordingService != null ? "已注入" : "null");
        videoPanels.forEach(panel -> panel.setRecordingService(recordingService));
    }

    /**
     * 设置系统配置服务
     */
    public void setConfigService(SystemConfigService configService) {
        this.configService = configService;
        videoPanels.forEach(panel -> panel.setConfigService(configService));
    }

    /**
     * 设置水印渲染器
     */
    public void setWatermarkRenderer(WatermarkRenderer watermarkRenderer) {
        this.watermarkRenderer = watermarkRenderer;
        videoPanels.forEach(panel -> panel.setWatermarkRenderer(watermarkRenderer));
    }

    /**
     * 设置视频面板关闭回调
     */
    public void setOnVideoPanelClose(OnVideoPanelClose onVideoPanelClose) {
        this.onVideoPanelClose = onVideoPanelClose;
    }

    /**
     * 获取视频面板列表
     */
    public List<VideoPanel> getVideoPanels() {
        return videoPanels;
    }

    /**
     * 视频面板关闭回调
     */
    @FunctionalInterface
    public interface OnVideoPanelClose {
        void onClose(VideoPanel panel);
    }
}