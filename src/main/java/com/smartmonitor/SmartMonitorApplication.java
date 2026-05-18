package com.smartmonitor;

import javafx.application.Application;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot 启动入口
 * 不直接调用 SpringApplication.run()，而是通过 JavaFX Application 启动 Spring 容器
 */
@SpringBootApplication
public class SmartMonitorApplication {

    public static void main(String[] args) {
        // 启动 JavaFX，由 JavaFX 的 init() 方法中启动 Spring Boot
        Application.launch(JavaFXApplication.class, args);
    }
}
