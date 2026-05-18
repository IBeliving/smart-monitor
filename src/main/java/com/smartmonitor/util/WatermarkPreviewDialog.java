package com.smartmonitor.util;

import com.smartmonitor.util.WatermarkRenderer.WatermarkConfig;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;

/**
 * 水印预览对话框
 */
public class WatermarkPreviewDialog {

    /**
     * 显示水印预览窗口
     */
    public static void show(WatermarkConfig config, WatermarkRenderer renderer) {
        Stage previewStage = new Stage();
        previewStage.initModality(Modality.APPLICATION_MODAL);
        previewStage.setTitle("水印预览");

        // 创建预览画布
        Canvas canvas = new Canvas(800, 600);
        
        // 绘制背景（模拟视频画面）
        drawBackgroundPattern(canvas);

        // 渲染水印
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
        canvasPane.setStyle("-fx-background-color: #1e2127;");
        root.setCenter(canvasPane);

        // 底部按钮
        HBox buttonBox = new HBox(10);
        buttonBox.setAlignment(Pos.CENTER);
        buttonBox.setPadding(new Insets(15));
        
        Button closeBtn = new Button("✓ 关闭");
        closeBtn.setStyle("-fx-background-color: #61dafb; -fx-text-fill: #282c34; " +
                         "-fx-font-size: 14px; -fx-padding: 8px 30px; -fx-cursor: hand; " +
                         "-fx-background-radius: 4px;");
        closeBtn.setOnAction(e -> previewStage.close());
        closeBtn.setOnMouseEntered(e -> closeBtn.setStyle(
                "-fx-background-color: #4fa8c5; -fx-text-fill: #282c34; " +
                "-fx-font-size: 14px; -fx-padding: 8px 30px; -fx-cursor: hand; " +
                "-fx-background-radius: 4px;"));
        closeBtn.setOnMouseExited(e -> closeBtn.setStyle(
                "-fx-background-color: #61dafb; -fx-text-fill: #282c34; " +
                "-fx-font-size: 14px; -fx-padding: 8px 30px; -fx-cursor: hand; " +
                "-fx-background-radius: 4px;"));
        
        buttonBox.getChildren().add(closeBtn);
        root.setBottom(buttonBox);

        Scene scene = new Scene(root, 850, 720);
        previewStage.setScene(scene);
        previewStage.setResizable(false);
        previewStage.showAndWait();
    }

    /**
     * 绘制背景图案（模拟视频内容）
     */
    private static void drawBackgroundPattern(Canvas canvas) {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        double width = canvas.getWidth();
        double height = canvas.getHeight();
        
        // 背景色 - 深灰色
        gc.setFill(Color.rgb(40, 44, 52));
        gc.fillRect(0, 0, width, height);
        
        // 绘制网格 - 使用稍亮的灰色
        gc.setStroke(Color.rgb(60, 64, 72));
        gc.setLineWidth(1);
        for (int i = 0; i < width; i += 50) {
            gc.strokeLine(i, 0, i, height);
        }
        for (int i = 0; i < height; i += 50) {
            gc.strokeLine(0, i, width, i);
        }

        // 添加一些模拟内容 - 使用rgba或rgb方式
        gc.setFill(Color.rgb(150, 150, 150));
        gc.setFont(javafx.scene.text.Font.font("Microsoft YaHei", 16));
        gc.fillText("📹 视频监控画面预览区域", 280, 280);
        
        gc.setFill(Color.rgb(100, 100, 100));
        gc.setFont(javafx.scene.text.Font.font("Microsoft YaHei", 12));
        gc.fillText("这里是摄像头实际拍摄的内容", 310, 310);
        gc.fillText("水印将叠加在视频画面之上", 310, 330);
        
        // 绘制一个模拟的监控画面框 - 透明度使用0-1范围
        gc.setStroke(Color.rgb(97, 218, 251, 0.5)); // 50% 透明度
        gc.setLineWidth(2);
        gc.strokeRect(50, 50, width - 100, height - 100);
        
        // 四个角的装饰 - 完全不透明
        gc.setStroke(Color.rgb(97, 218, 251));
        gc.setLineWidth(3);
        // 左上
        gc.strokeLine(50, 50, 80, 50);
        gc.strokeLine(50, 50, 50, 80);
        // 右上
        gc.strokeLine(width - 50, 50, width - 80, 50);
        gc.strokeLine(width - 50, 50, width - 50, 80);
        // 左下
        gc.strokeLine(50, height - 50, 80, height - 50);
        gc.strokeLine(50, height - 50, 50, height - 80);
        // 右下
        gc.strokeLine(width - 50, height - 50, width - 80, height - 50);
        gc.strokeLine(width - 50, height - 50, width - 50, height - 80);
        
        // 添加时间戳模拟 - 使用rgba方式设置透明度
        gc.setFill(Color.rgb(255, 255, 255, 0.78)); // 78% 不透明度
        gc.setFont(javafx.scene.text.Font.font("Consolas", 14));
        gc.fillText("2024-01-15 14:30:25", 60, height - 60);
        
        // 添加更多装饰元素
        drawCameraInfo(gc, width, height);
        drawStatusIndicator(gc);
    }

    /**
     * 绘制摄像头信息
     */
    private static void drawCameraInfo(GraphicsContext gc, double width, double height) {
        gc.setFill(Color.rgb(97, 218, 251, 0.8)); // 80% 不透明度
        gc.setFont(javafx.scene.text.Font.font("Microsoft YaHei", 12));
        
        // 左上角信息
        gc.fillText("📷 前门摄像头 #01", 60, 70);
        
        // 右上角信息
        gc.setTextAlign(javafx.scene.text.TextAlignment.RIGHT);
        gc.fillText("● REC", width - 60, 70);
        gc.setTextAlign(javafx.scene.text.TextAlignment.LEFT);
    }

    /**
     * 绘制状态指示器
     */
    private static void drawStatusIndicator(GraphicsContext gc) {
        // 录制指示灯（红色闪烁效果）
        gc.setFill(Color.rgb(255, 68, 68, 0.9)); // 90% 不透明度
        gc.fillOval(720, 55, 12, 12);
        
        // 外圈光晕
        gc.setStroke(Color.rgb(255, 68, 68, 0.3)); // 30% 不透明度
        gc.setLineWidth(2);
        gc.strokeOval(717, 52, 18, 18);
    }
}