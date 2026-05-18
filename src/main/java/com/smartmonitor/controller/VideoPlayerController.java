package com.smartmonitor.controller;

import com.smartmonitor.entity.MonRecording;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;

public class VideoPlayerController {

    private static final Logger log = LoggerFactory.getLogger(VideoPlayerController.class);

    private MediaView        mediaView;
    private StackPane        mediaPane;
    private Slider           progressSlider;
    private Slider           volumeSlider;
    private Button           playPauseBtn;
    private Button           stopBtn;
    private Button           forwardBtn;
    private Button           backwardBtn;
    private ComboBox<String> speedComboBox;
    private Label            currentTimeLabel;
    private Label            totalTimeLabel;
    private Label            statusLabel;
    private Label            bufferingLabel;

    private MediaPlayer  mediaPlayer;
    private Stage        playerStage;
    private MonRecording currentRecording;

    private boolean isUserDragging = false;

    private ChangeListener<Duration>          progressListener;
    private ChangeListener<MediaPlayer.Status> statusListener;

    // ══════════════════════════════════════════════
    // 入口
    // ══════════════════════════════════════════════

    public static void show(MonRecording recording) {
        Platform.runLater(() -> new VideoPlayerController().initAndShow(recording));
    }

    private void initAndShow(MonRecording recording) {
        this.currentRecording = recording;

        playerStage = new Stage();
        playerStage.setTitle("录像播放 - " + recording.getFileName());
        playerStage.setResizable(true);
        playerStage.setMinWidth(640);
        playerStage.setMinHeight(480);
        playerStage.setOnCloseRequest(e -> {
            e.consume();
            cleanup();
        });

        Scene scene = new Scene(buildUI(), 960, 660);
        try {
            String css = getClass()
                    .getResource("/css/dark-tech.css")
                    .toExternalForm();
            scene.getStylesheets().add(css);
        } catch (Exception ignore) {
            log.debug("未找到 dark-tech.css，使用内联样式");
        }

        playerStage.setScene(scene);
        playerStage.show();

        initMediaPlayer(recording.getFilePath());
    }

    // ══════════════════════════════════════════════
    // UI 构建
    // ══════════════════════════════════════════════

    private BorderPane buildUI() {
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #0d1117;");
        root.setCenter(buildMediaPane());
        root.setBottom(buildControlPanel());
        return root;
    }

    private StackPane buildMediaPane() {
        mediaView = new MediaView();
        // ★ 修复核心：保持宽高比时，只绑定宽度 OR 高度之一
        //   同时绑定宽高会导致渲染引擎计算死循环，画面冻结
        mediaView.setPreserveRatio(true);
        mediaView.setSmooth(true);

        bufferingLabel = new Label("缓冲中...");
        bufferingLabel.setStyle("""
                -fx-text-fill: white;
                -fx-font-size: 18px;
                -fx-background-color: rgba(0,0,0,0.6);
                -fx-padding: 8 16 8 16;
                -fx-background-radius: 4;
                """);
        bufferingLabel.setVisible(false);

        mediaPane = new StackPane(mediaView, bufferingLabel);
        mediaPane.setStyle("-fx-background-color: black;");

        // ★ 修复：仅绑定宽度，高度由宽高比自动推算
        //   避免宽高同时绑定导致 MediaView 渲染失败
        mediaView.fitWidthProperty().bind(mediaPane.widthProperty());
        // mediaView.fitHeightProperty().bind(mediaPane.heightProperty()); // ← 删除此行！

        // 若需要视频完全铺满（不保留黑边），改用如下方式：
        // mediaView.setPreserveRatio(false);
        // mediaView.fitWidthProperty().bind(mediaPane.widthProperty());
        // mediaView.fitHeightProperty().bind(mediaPane.heightProperty());

        mediaPane.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                playerStage.setFullScreen(!playerStage.isFullScreen());
            }
        });

        return mediaPane;
    }

    private VBox buildControlPanel() {
        VBox box = new VBox(10);
        box.setStyle("-fx-background-color: #161b22; -fx-padding: 12 16 12 16;");
        box.getChildren().addAll(
                buildProgressRow(),
                buildButtonRow()
        );
        return box;
    }

    private HBox buildProgressRow() {
        currentTimeLabel = new Label("00:00:00");
        currentTimeLabel.setStyle(
            "-fx-text-fill: #c9d1d9; -fx-font-size: 12px; -fx-min-width: 65;");

        progressSlider = new Slider(0, 1, 0);
        progressSlider.setStyle("-fx-accent: #58a6ff;");
        progressSlider.setTooltip(new Tooltip("拖动跳转进度"));
        HBox.setHgrow(progressSlider, Priority.ALWAYS);

        totalTimeLabel = new Label("00:00:00");
        totalTimeLabel.setStyle(
            "-fx-text-fill: #c9d1d9; -fx-font-size: 12px; -fx-min-width: 65;");

        progressSlider.setOnMousePressed(e -> {
            isUserDragging = true;
            updateCurrentTimeLabel(progressSlider.getValue() * getTotalSeconds());
        });

        progressSlider.setOnMouseDragged(e ->
                updateCurrentTimeLabel(progressSlider.getValue() * getTotalSeconds()));

        progressSlider.setOnMouseReleased(e -> {
            doSeek(progressSlider.getValue() * getTotalSeconds());
            isUserDragging = false;
        });

        progressSlider.setOnKeyPressed(e -> {
            switch (e.getCode()) {
                case LEFT  -> seekRelativeSeconds(-5);
                case RIGHT -> seekRelativeSeconds(5);
                default    -> {}
            }
        });

        HBox row = new HBox(8, currentTimeLabel, progressSlider, totalTimeLabel);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private HBox buildButtonRow() {
        backwardBtn  = createBtn("⏪ -5s");
        playPauseBtn = createBtn("▶ 播放");
        stopBtn      = createBtn("⏹ 停止");
        forwardBtn   = createBtn("⏩ +5s");

        backwardBtn .setOnAction(e -> seekRelativeSeconds(-5));
        playPauseBtn.setOnAction(e -> togglePlayPause());
        stopBtn     .setOnAction(e -> stopPlayback());
        forwardBtn  .setOnAction(e -> seekRelativeSeconds(5));

        Label speedLabel = new Label("倍速:");
        speedLabel.setStyle("-fx-text-fill: #8b949e; -fx-font-size: 12px;");

        speedComboBox = new ComboBox<>();
        speedComboBox.getItems().addAll(
                "0.25x","0.5x","0.75x","1.0x","1.25x","1.5x","2.0x","4.0x");
        speedComboBox.setValue("1.0x");
        speedComboBox.setPrefWidth(80);
        speedComboBox.setStyle("""
                -fx-background-color: #21262d;
                -fx-text-fill: #ffffff;
                -fx-border-color: #30363d;
                """);
        speedComboBox.setOnAction(e -> changeSpeed(speedComboBox.getValue()));

        Label volumeLabel = new Label("🔊");
        volumeLabel.setStyle("-fx-text-fill: #c9d1d9; -fx-font-size: 14px;");

        volumeSlider = new Slider(0, 1, 0.8);
        volumeSlider.setPrefWidth(100);
        volumeSlider.setStyle("-fx-accent: #58a6ff;");
        volumeSlider.setTooltip(new Tooltip("音量调节"));

        Button muteBtn = new Button("🔇");
        muteBtn.setStyle("""
                -fx-background-color: transparent;
                -fx-text-fill: #8b949e;
                -fx-cursor: hand;
                -fx-font-size: 14px;
                """);
        muteBtn.setOnAction(e -> toggleMute(muteBtn));

        statusLabel = new Label("准备就绪");
        statusLabel.setStyle("-fx-text-fill: #6e7681; -fx-font-size: 11px;");
        HBox.setHgrow(statusLabel, Priority.ALWAYS);

        HBox row = new HBox(10,
                backwardBtn, playPauseBtn, stopBtn, forwardBtn,
                sep(),
                speedLabel, speedComboBox,
                sep(),
                volumeLabel, volumeSlider, muteBtn,
                sep(),
                statusLabel);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private Separator sep() {
        Separator s = new Separator(Orientation.VERTICAL);
        s.setStyle("-fx-background-color: #30363d;");
        return s;
    }

    private Button createBtn(String text) {
        Button b = new Button(text);
        b.setPrefWidth(88);
        b.setPrefHeight(32);
        String normal = """
                -fx-background-color: #21262d;
                -fx-text-fill: #c9d1d9;
                -fx-background-radius: 6;
                -fx-border-color: #30363d;
                -fx-border-radius: 6;
                -fx-cursor: hand;
                -fx-font-size: 12px;
                """;
        String hover = """
                -fx-background-color: #30363d;
                -fx-text-fill: #58a6ff;
                -fx-background-radius: 6;
                -fx-border-color: #58a6ff;
                -fx-border-radius: 6;
                -fx-cursor: hand;
                -fx-font-size: 12px;
                """;
        b.setStyle(normal);
        b.setOnMouseEntered(e -> b.setStyle(hover));
        b.setOnMouseExited (e -> b.setStyle(normal));
        return b;
    }

    // ══════════════════════════════════════════════
    // MediaPlayer 初始化
    // ══════════════════════════════════════════════

    private void initMediaPlayer(String filePath) {
        updateStatus("正在加载...");
        try {
            File file = new File(filePath);
            if (!file.exists()) {
                updateStatus("文件不存在: " + filePath);
                showErrorAlert("文件不存在: " + filePath);
                return;
            }

            String uri   = file.toURI().toString();
            Media  media = new Media(uri);

            mediaPlayer = new MediaPlayer(media);
            mediaView.setMediaPlayer(mediaPlayer);

            // ── 加载就绪 ──
            mediaPlayer.setOnReady(() -> Platform.runLater(() -> {
                Duration total = mediaPlayer.getTotalDuration();
                totalTimeLabel.setText(formatDuration(total));
                progressSlider.setValue(0);
                updateCurrentTimeLabel(0);
                updateStatus("就绪，开始播放");
                // 音量先设置，再绑定（避免绑定后立刻被覆盖）
                mediaPlayer.setVolume(volumeSlider.getValue());
                mediaPlayer.play();
            }));

            // ★ 修复：进度监听确保在 FX 线程更新 UI
            progressListener = (obs, oldTime, newTime) -> {
                if (newTime == null) return;
                Platform.runLater(() -> {
                    if (isUserDragging || mediaPlayer == null) return;
                    Duration total = mediaPlayer.getTotalDuration();
                    if (total == null || total.isUnknown() || total.toSeconds() <= 0) return;

                    double progress = newTime.toSeconds() / total.toSeconds();
                    // ★ 修复：clamp 防止超出 [0,1] 导致进度条异常
                    progressSlider.setValue(Math.min(1.0, Math.max(0.0, progress)));
                    updateCurrentTimeLabel(newTime.toSeconds());
                });
            };
            mediaPlayer.currentTimeProperty().addListener(progressListener);

            // ── 状态监听 ──
            statusListener = (obs, oldStatus, newStatus) -> {
                if (newStatus == null) return;
                Platform.runLater(() -> {
                    switch (newStatus) {
                        case PLAYING -> {
                            playPauseBtn.setText("⏸ 暂停");
                            updateStatus("正在播放");
                            bufferingLabel.setVisible(false);
                        }
                        case PAUSED  -> {
                            playPauseBtn.setText("▶ 继续");
                            updateStatus("已暂停");
                        }
                        case STOPPED -> {
                            playPauseBtn.setText("▶ 播放");
                            updateStatus("已停止");
                        }
                        case STALLED -> {
                            bufferingLabel.setVisible(true);
                            updateStatus("缓冲中...");
                        }
                        case READY   -> updateStatus("就绪");
                        case HALTED  -> updateStatus("播放器错误");
                        default      -> {}
                    }
                });
            };
            mediaPlayer.statusProperty().addListener(statusListener);

            // ★ 修复：播放完毕不要再 seek + pause（会触发进度条异常）
            //   直接更新 UI 状态即可
            mediaPlayer.setOnEndOfMedia(() -> Platform.runLater(() -> {
                playPauseBtn.setText("▶ 重播");
                updateStatus("播放完毕");
                progressSlider.setValue(1.0);
                updateCurrentTimeLabel(getTotalSeconds());
                // 停在最后一帧：pause 即可，不需要额外 seek
                mediaPlayer.pause();
            }));

            mediaPlayer.setOnStalled (() -> Platform.runLater(()
                    -> bufferingLabel.setVisible(true)));
            mediaPlayer.setOnPlaying (() -> Platform.runLater(()
                    -> bufferingLabel.setVisible(false)));

            // ── 错误处理 ──
            mediaPlayer.setOnError(() -> {
                MediaException err = mediaPlayer.getError();
                String msg = err != null ? err.getMessage() : "未知错误";
                log.error("MediaPlayer 错误: {}", msg, err);
                updateStatus("错误: " + msg);
                showErrorAlert(msg);
            });

            // ★ 修复：音量绑定放在 setOnReady 之后（见上方）
            //   这里改为单向监听，避免双向绑定与 setVolume 冲突
            volumeSlider.valueProperty().addListener((obs, ov, nv) -> {
                if (mediaPlayer != null) {
                    mediaPlayer.setVolume(nv.doubleValue());
                }
            });

            log.info("MediaPlayer 初始化成功: {}", filePath);

        } catch (Exception e) {
            log.error("MediaPlayer 初始化失败", e);
            updateStatus("初始化失败: " + e.getMessage());
            showErrorAlert(e.getMessage());
        }
    }

    // ══════════════════════════════════════════════
    // 播放控制
    // ══════════════════════════════════════════════

    private void togglePlayPause() {
        if (mediaPlayer == null) return;

        switch (mediaPlayer.getStatus()) {
            case PLAYING -> mediaPlayer.pause();

            case PAUSED, READY, STOPPED -> {
                // 播放完毕后从头开始
                Duration total   = mediaPlayer.getTotalDuration();
                Duration current = mediaPlayer.getCurrentTime();
                if (total != null && current != null
                        && current.greaterThanOrEqualTo(
                                total.subtract(Duration.millis(500)))) {
                    mediaPlayer.seek(Duration.ZERO);
                    progressSlider.setValue(0);
                }
                mediaPlayer.play();
            }
            case HALTED -> updateStatus("播放器出现错误，请重新打开");
            default     -> mediaPlayer.play();
        }
    }

    private void stopPlayback() {
        if (mediaPlayer == null) return;
        mediaPlayer.stop();
        mediaPlayer.seek(Duration.ZERO);
        progressSlider.setValue(0);
        updateCurrentTimeLabel(0);
        playPauseBtn.setText("▶ 播放");
    }

    private void seekRelativeSeconds(double seconds) {
        if (mediaPlayer == null) return;
        Duration current = mediaPlayer.getCurrentTime();
        Duration total   = mediaPlayer.getTotalDuration();
        if (current == null || total == null) return;

        double targetSec = Math.max(0,
                Math.min(total.toSeconds(), current.toSeconds() + seconds));
        doSeek(targetSec);
    }

    private void doSeek(double targetSeconds) {
        if (mediaPlayer == null) return;
        Duration total = mediaPlayer.getTotalDuration();
        if (total == null || total.isUnknown()) return;

        double clamped  = Math.max(0, Math.min(total.toSeconds(), targetSeconds));
        mediaPlayer.seek(Duration.seconds(clamped));

        double progress = (total.toSeconds() > 0) ? clamped / total.toSeconds() : 0;
        progressSlider.setValue(progress);
        updateCurrentTimeLabel(clamped);
    }

    private void changeSpeed(String speedStr) {
        if (mediaPlayer == null) return;
        try {
            double rate = Double.parseDouble(speedStr.replace("x", ""));
            mediaPlayer.setRate(rate);
            updateStatus("速度: " + speedStr);
        } catch (NumberFormatException e) {
            log.warn("倍速解析失败: {}", speedStr);
        }
    }

    private void toggleMute(Button muteBtn) {
        if (mediaPlayer == null) return;
        boolean muted = !mediaPlayer.isMute();
        mediaPlayer.setMute(muted);
        muteBtn.setText(muted ? "🔈" : "🔇");
        volumeSlider.setDisable(muted);
    }

    // ══════════════════════════════════════════════
    // 工具方法
    // ══════════════════════════════════════════════

    private double getTotalSeconds() {
        if (mediaPlayer == null) return 0;
        Duration total = mediaPlayer.getTotalDuration();
        if (total == null || total.isUnknown() || total.isIndefinite()) return 0;
        return total.toSeconds();
    }

    private void updateCurrentTimeLabel(double seconds) {
        Platform.runLater(() -> currentTimeLabel.setText(formatSeconds(seconds)));
    }

    private void updateStatus(String msg) {
        if (Platform.isFxApplicationThread()) {
            statusLabel.setText(msg);
        } else {
            Platform.runLater(() -> statusLabel.setText(msg));
        }
    }

    private String formatDuration(Duration d) {
        if (d == null || d.isUnknown() || d.isIndefinite()) return "00:00:00";
        return formatSeconds(d.toSeconds());
    }

    private String formatSeconds(double totalSec) {
        if (totalSec < 0) totalSec = 0;
        long s = (long) totalSec;
        return String.format("%02d:%02d:%02d",
                s / 3600, (s % 3600) / 60, s % 60);
    }

    private void showErrorAlert(String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("播放错误");
            alert.setHeaderText("无法播放该文件");
            alert.setContentText(message != null ? message : "未知错误");
            alert.initOwner(playerStage);
            alert.showAndWait();
        });
    }

    // ══════════════════════════════════════════════
    // 资源释放
    // ══════════════════════════════════════════════

    private void cleanup() {
        try {
            if (mediaPlayer != null) {
                if (progressListener != null) {
                    mediaPlayer.currentTimeProperty()
                            .removeListener(progressListener);
                }
                if (statusListener != null) {
                    mediaPlayer.statusProperty()
                            .removeListener(statusListener);
                }
                // ★ 修复：改用单向监听后，cleanup 无需 unbindBidirectional
                mediaPlayer.stop();
                mediaPlayer.dispose();
                mediaPlayer = null;
                log.info("MediaPlayer 已释放");
            }
        } catch (Exception e) {
            log.warn("释放 MediaPlayer 异常: {}", e.getMessage());
        } finally {
            Platform.runLater(playerStage::close);
        }
    }
}