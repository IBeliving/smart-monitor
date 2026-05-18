package com.smartmonitor.common;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import javafx.util.Duration;

public class Toast {
    
    /** 显示自动消失的轻提示 */
    public static void show(String message, int durationMs, Window owner) {
        Stage toastStage = new Stage(StageStyle.TRANSPARENT);
        
        // 内容样式
        Label label = new Label(message);
        label.setStyle("""
            -fx-background-color: rgba(30,30,30,0.95);
            -fx-text-fill: white;
            -fx-padding: 12 24 12 24;
            -fx-background-radius: 8;
            -fx-font-size: 14px;
            -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.3), 10, 0, 0, 4);
            """);
        
        Scene scene = new Scene(new StackPane(label), Color.TRANSPARENT);
        toastStage.setScene(scene);
        toastStage.setAlwaysOnTop(true);
        toastStage.setResizable(false);
        
        // 🔥 定位：窗口右下角
        if (owner != null && owner.getScene() != null) {
            Window window = owner.getScene().getWindow();
            toastStage.initOwner(window);
            
            // 计算位置（距离右下角 20px）
            toastStage.show();  // 先显示，获取实际尺寸
            double x = window.getX() + window.getWidth() - toastStage.getWidth() - 20;
            double y = window.getY() + window.getHeight() - toastStage.getHeight() - 60;
            toastStage.setX(x);
            toastStage.setY(y);
        } else {
            toastStage.show();  // 无所有者时居中
            toastStage.centerOnScreen();
        }
        
        // 🔥 自动关闭 + 淡出动画
        PauseTransition delay = new PauseTransition(Duration.millis(durationMs));
        delay.setOnFinished(e -> {
            // 淡出动画（可选）
            FadeTransition fade = new FadeTransition(Duration.millis(200), label);
            fade.setFromValue(1.0);
            fade.setToValue(0.0);
            fade.setOnFinished(ev -> toastStage.close());
            fade.play();
        });
        delay.play();
    }
    
    /** 便捷重载：默认 2 秒 */
    public static void show(String message, Window owner) {
        show(message, 2000, owner);
    }
}