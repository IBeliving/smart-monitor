package com.smartmonitor.util;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.springframework.stereotype.Component;

/**
 * 水印渲染器
 */
@Component
public class WatermarkRenderer {

    /**
     * 在Canvas上绘制水印
     */
    public void renderWatermark(Canvas canvas, WatermarkConfig config) {
        if (!config.isEnabled() || config.getText() == null || config.getText().isEmpty()) {
            return;
        }

        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.save();

        // 设置字体和颜色
        gc.setFont(Font.font("Microsoft YaHei", FontWeight.NORMAL, config.getFontSize()));
        Color color = config.getColor().deriveColor(0, 1, 1, config.getOpacity() / 100.0);
        gc.setFill(color);
        gc.setTextAlign(TextAlignment.CENTER);

        String[] lines = config.getText().split("\n");
        double canvasWidth = canvas.getWidth();
        double canvasHeight = canvas.getHeight();

        switch (config.getPosition()) {
            case "全屏平铺" -> renderTiledWatermark(gc, lines, config, canvasWidth, canvasHeight);
            case "中心" -> renderCenterWatermark(gc, lines, config, canvasWidth, canvasHeight);
            case "左上角" -> renderCornerWatermark(gc, lines, config, 0.2, 0.2);
            case "右上角" -> renderCornerWatermark(gc, lines, config, 0.8, 0.2);
            case "左下角" -> renderCornerWatermark(gc, lines, config, 0.2, 0.8);
            case "右下角" -> renderCornerWatermark(gc, lines, config, 0.8, 0.8);
        }

        gc.restore();
    }

    /**
     * 平铺水印
     */
    private void renderTiledWatermark(GraphicsContext gc, String[] lines, WatermarkConfig config,
                                      double canvasWidth, double canvasHeight) {
        // 根据密度计算间距
        int density = config.getDensity();
        double baseSpacing = 300;
        double spacing = baseSpacing / (density / 3.0);

        // 计算需要绘制的行列数
        int cols = (int) Math.ceil(canvasWidth / spacing) + 2;
        int rows = (int) Math.ceil(canvasHeight / spacing) + 2;

        for (int row = -1; row < rows; row++) {
            for (int col = -1; col < cols; col++) {
                double x = col * spacing;
                double y = row * spacing;
                drawRotatedText(gc, lines, config.getRotation(), x, y, config.getFontSize());
            }
        }
    }

    /**
     * 中心水印
     */
    private void renderCenterWatermark(GraphicsContext gc, String[] lines, WatermarkConfig config,
                                       double canvasWidth, double canvasHeight) {
        double x = canvasWidth / 2;
        double y = canvasHeight / 2;
        drawRotatedText(gc, lines, config.getRotation(), x, y, config.getFontSize());
    }

    /**
     * 角落水印
     */
    private void renderCornerWatermark(GraphicsContext gc, String[] lines, WatermarkConfig config,
                                       double xRatio, double yRatio) {
        double x = gc.getCanvas().getWidth() * xRatio;
        double y = gc.getCanvas().getHeight() * yRatio;
        drawRotatedText(gc, lines, config.getRotation(), x, y, config.getFontSize());
    }

    /**
     * 绘制旋转文本
     */
    private void drawRotatedText(GraphicsContext gc, String[] lines, double rotation,
                                 double x, double y, double fontSize) {
        gc.save();
        
        // 移动到绘制位置
        gc.translate(x, y);
        
        // 旋转
        gc.rotate(rotation);

        // 绘制多行文本
        double lineHeight = fontSize * 1.5;
        double totalHeight = lines.length * lineHeight;
        double startY = -totalHeight / 2;

        for (int i = 0; i < lines.length; i++) {
            double lineY = startY + i * lineHeight;
            gc.fillText(lines[i], 0, lineY);
        }

        gc.restore();
    }

    /**
     * 水印配置类
     */
    public static class WatermarkConfig {
        private boolean enabled;
        private String text;
        private Color color;
        private int opacity;
        private int fontSize;
        private double rotation;
        private int density;
        private String position;

        // Getters and Setters
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }

        public String getText() { return text; }
        public void setText(String text) { this.text = text; }

        public Color getColor() { return color; }
        public void setColor(Color color) { this.color = color; }

        public int getOpacity() { return opacity; }
        public void setOpacity(int opacity) { this.opacity = opacity; }

        public int getFontSize() { return fontSize; }
        public void setFontSize(int fontSize) { this.fontSize = fontSize; }

        public double getRotation() { return rotation; }
        public void setRotation(double rotation) { this.rotation = rotation; }

        public int getDensity() { return density; }
        public void setDensity(int density) { this.density = density; }

        public String getPosition() { return position; }
        public void setPosition(String position) { this.position = position; }
    }
}