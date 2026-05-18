package com.smartmonitor;

import javafx.stage.Stage;
import org.springframework.context.ApplicationEvent;

/**
 * 自定义 Spring 事件：JavaFX Stage 已就绪
 * 当 JavaFX 的 start() 方法被调用后，通过 Spring 事件机制通知
 */
public class StageReadyEvent extends ApplicationEvent {

    private final Stage stage;

    public StageReadyEvent(Stage stage) {
        super(stage);
        this.stage = stage;
    }

    public Stage getStage() {
        return stage;
    }
}
