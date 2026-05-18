package com.smartmonitor;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * JavaFX Application 启动类
 * 整合 Spring Boot 与 JavaFX 的生命周期
 */
public class JavaFXApplication extends Application {

    private static final Logger log = LoggerFactory.getLogger(JavaFXApplication.class);

    private ConfigurableApplicationContext springContext;

    @Override
    public void init() throws Exception {
        log.info("正在启动 Spring Boot 容器...");

        String[] args = getParameters().getRaw().toArray(new String[0]);

        springContext = new SpringApplicationBuilder(SmartMonitorApplication.class)
                .headless(false)
                .run(args);

        log.info("Spring Boot 容器启动完成");
    }

    @Override
    public void start(Stage primaryStage) {
        log.info("JavaFX Stage 就绪");

        // 通过 Spring 事件机制通知 StageInitializer
        springContext.publishEvent(new StageReadyEvent(primaryStage));
    }

    @Override
    public void stop() throws Exception {
        log.info("应用正在关闭...");

        if (springContext != null) {
            springContext.close();
        }

        Platform.exit();
        log.info("应用已关闭");
    }
}
