package com.smartmonitor.util;

import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.DirectoryChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.File;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

/**
 * JavaFX 工具类
 */
public final class FXUtils {

    private FXUtils() {}

    /**
     * 确保在 FX 线程执行
     * 如果当前已在 FX 线程，直接执行；否则 Platform.runLater
     */
    public static void runOnFxThread(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }

    /**
     * 在 FX 线程执行并等待完成（同步方式）
     * 注意：不可在 FX 线程中调用此方法，否则会死锁
     */
    public static void runOnFxThreadAndWait(Runnable action) throws InterruptedException {
        if (Platform.isFxApplicationThread()) {
            action.run();
            return;
        }

        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                action.run();
            } finally {
                latch.countDown();
            }
        });
        latch.await();
    }

    /**
     * 在 FX 线程执行并返回结果
     */
    public static <T> T runOnFxThreadAndReturn(java.util.function.Supplier<T> supplier)
            throws InterruptedException {
        if (Platform.isFxApplicationThread()) {
            return supplier.get();
        }

        AtomicReference<T> result = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                result.set(supplier.get());
            } finally {
                latch.countDown();
            }
        });
        latch.await();
        return result.get();
    }

    /**
     * 淡入动画
     */
    public static void fadeIn(Node node, double durationMs) {
        FadeTransition ft = new FadeTransition(Duration.millis(durationMs), node);
        ft.setFromValue(0.0);
        ft.setToValue(1.0);
        ft.play();
    }

    /**
     * 淡出动画
     */
    public static void fadeOut(Node node, double durationMs, Runnable onFinished) {
        FadeTransition ft = new FadeTransition(Duration.millis(durationMs), node);
        ft.setFromValue(1.0);
        ft.setToValue(0.0);
        if (onFinished != null) {
            ft.setOnFinished(e -> onFinished.run());
        }
        ft.play();
    }

    /**
     * 滑入动画（从左）
     */
    public static void slideInFromLeft(Node node, double durationMs) {
        TranslateTransition tt = new TranslateTransition(
                Duration.millis(durationMs), node);
        tt.setFromX(-node.getBoundsInParent().getWidth());
        tt.setToX(0);
        tt.setInterpolator(Interpolator.EASE_OUT);
        tt.play();
    }

    /**
     * 脉冲闪烁动画（用于告警提示）
     */
    public static Timeline createPulseAnimation(Node node) {
        Timeline timeline = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(node.opacityProperty(), 1.0)),
                new KeyFrame(Duration.millis(500),
                        new KeyValue(node.opacityProperty(), 0.3)),
                new KeyFrame(Duration.millis(1000),
                        new KeyValue(node.opacityProperty(), 1.0))
        );
        timeline.setCycleCount(Animation.INDEFINITE);
        return timeline;
    }

    /**
     * 设置表格列自动调整宽度
     */
    public static void autoFitTableColumns(TableView<?> table) {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
    }

    /**
     * 为节点添加工具提示
     */
    public static void setTooltip(Node node, String text) {
        Tooltip tooltip = new Tooltip(text);
        tooltip.setShowDelay(Duration.millis(300));
        Tooltip.install(node, tooltip);
    }

    /**
     * 限制TextField只能输入数字
     */
    public static void numbersOnly(TextField textField) {
        textField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && !newVal.matches("\\d*")) {
                textField.setText(newVal.replaceAll("[^\\d]", ""));
            }
        });
    }

    /**
     * 显示确认对话框并返回结果
     */
    public static boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    /**
     * 显示输入对话框
     */
    public static Optional<String> inputDialog(String title, String prompt,
                                                String defaultValue) {
        TextInputDialog dialog = new TextInputDialog(defaultValue);
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        dialog.setContentText(prompt);
        return dialog.showAndWait();
    }

    /**
     * 显示信息对话框
     */
    public static void showInfo(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("提示");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * 显示错误对话框
     */
    public static void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("错误");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * 选择目录
     */
    public static File selectDirectory(String title) {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle(title);
        return chooser.showDialog(null);
    }

    /**
     * 显示水印预览窗口
     */
    public static void showWatermarkPreview(String text, Color color, int opacity,
                                            int fontSize, int rotation, int density, String position) {
        Stage previewStage = new Stage();
        previewStage.initModality(Modality.APPLICATION_MODAL);
        previewStage.setTitle("水印预览");

        // 创建预览画布
        Canvas canvas = new Canvas(800, 600);

        // 绘制背景（模拟视频画面）
        var gc = canvas.getGraphicsContext2D();
        gc.setFill(Color.rgb(40, 44, 52));
        gc.fillRect(0, 0, 800, 600);

        // 添加网格线模拟视频内容
        gc.setStroke(Color.rgb(60, 64, 72));
        gc.setLineWidth(1);
        for (int i = 0; i < 800; i += 50) {
            gc.strokeLine(i, 0, i, 600);
        }
        for (int i = 0; i < 600; i += 50) {
            gc.strokeLine(0, i, 800, i);
        }

        // 添加示例文本
        gc.setFill(Color.rgb(200, 200, 200));
        gc.fillText("这是视频预览区域", 350, 290);

        // 渲染水印
        WatermarkRenderer.WatermarkConfig config = new WatermarkRenderer.WatermarkConfig();
        config.setEnabled(true);
        config.setText(text);
        config.setColor(color);
        config.setOpacity(opacity);
        config.setFontSize(fontSize);
        config.setRotation(rotation);
        config.setDensity(density);
        config.setPosition(position);

        WatermarkRenderer renderer = new WatermarkRenderer();
        renderer.renderWatermark(canvas, config);

        // 布局
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #282c34;");

        // 顶部提示
        Label tipLabel = new Label("💡 这是水印的实际显示效果预览");
        tipLabel.setStyle("-fx-text-fill: #61dafb; -fx-font-size: 14px; -fx-padding: 10px;");
        root.setTop(tipLabel);

        // 中间画布
        StackPane canvasPane = new StackPane(canvas);
        canvasPane.setAlignment(Pos.CENTER);
        canvasPane.setPadding(new Insets(20));
        root.setCenter(canvasPane);

        // 底部按钮
        HBox buttonBox = new HBox(10);
        buttonBox.setAlignment(Pos.CENTER);
        buttonBox.setPadding(new Insets(10));

        Button closeBtn = new Button("关闭");
        closeBtn.setStyle("-fx-background-color: #61dafb; -fx-text-fill: #282c34; " +
                "-fx-font-size: 14px; -fx-padding: 8px 20px; -fx-cursor: hand;");
        closeBtn.setOnAction(e -> previewStage.close());

        buttonBox.getChildren().add(closeBtn);
        root.setBottom(buttonBox);

        Scene scene = new Scene(root, 850, 700);
        previewStage.setScene(scene);
        previewStage.showAndWait();
    }
}
