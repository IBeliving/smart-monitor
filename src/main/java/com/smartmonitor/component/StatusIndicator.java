package com.smartmonitor.component;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

/**
 * 状态指示器组件
 * 显示一个小圆点 + 状态文字，支持在线/离线/警告等状态
 */
public class StatusIndicator extends HBox {

    private final Circle dot;
    private final Label textLabel;
    private Timeline blinkTimeline;

    public enum Status {
        ONLINE("#00ff88", "在线"),
        OFFLINE("#666677", "离线"),
        WARNING("#ffaa00", "警告"),
        ERROR("#ff4444", "异常"),
        CONNECTING("#00aaff", "连接中");

        final String color;
        final String text;

        Status(String color, String text) {
            this.color = color;
            this.text = text;
        }
    }

    public StatusIndicator() {
        this(Status.OFFLINE);
    }

    public StatusIndicator(Status status) {
        dot = new Circle(5);
        textLabel = new Label();
        textLabel.getStyleClass().add("status-indicator-text");

        setAlignment(Pos.CENTER_LEFT);
        setSpacing(6);
        getChildren().addAll(dot, textLabel);

        setStatus(status);
    }

    /**
     * 设置状态
     */
    public void setStatus(Status status) {
        stopBlink();

        dot.setFill(Color.web(status.color));
        textLabel.setText(status.text);
        textLabel.setStyle("-fx-text-fill: " + status.color + ";");

        // 连接中状态闪烁
        if (status == Status.CONNECTING) {
            startBlink();
        }
    }

    /**
     * 设置自定义文本
     */
    public void setStatusText(String text) {
        textLabel.setText(text);
    }

    /**
     * 开始闪烁
     */
    private void startBlink() {
        blinkTimeline = new Timeline(
                new KeyFrame(Duration.ZERO, e -> dot.setOpacity(1.0)),
                new KeyFrame(Duration.millis(500), e -> dot.setOpacity(0.2)),
                new KeyFrame(Duration.millis(1000), e -> dot.setOpacity(1.0))
        );
        blinkTimeline.setCycleCount(Animation.INDEFINITE);
        blinkTimeline.play();
    }

    /**
     * 停止闪烁
     */
    private void stopBlink() {
        if (blinkTimeline != null) {
            blinkTimeline.stop();
            blinkTimeline = null;
        }
        dot.setOpacity(1.0);
    }
}