package com.smartmonitor;

import com.smartmonitor.config.AppConfig;
import com.smartmonitor.config.SpringFXMLLoader;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.Objects;

/**
 * 监听 StageReadyEvent，初始化主界面
 * 这是 Spring 容器中的 Bean，可以注入任何 Spring 组件
 */
@Component
public class StageInitializer implements ApplicationListener<StageReadyEvent> {

    private static final Logger log = LoggerFactory.getLogger(StageInitializer.class);

    private final SpringFXMLLoader fxmlLoader;
    private final AppConfig appConfig;

    /** 保存主舞台引用，供其他组件使用 */
    private static Stage primaryStage;

    @Autowired
    public StageInitializer(SpringFXMLLoader fxmlLoader, AppConfig appConfig) {
        this.fxmlLoader = fxmlLoader;
        this.appConfig = appConfig;
    }

    @Override
    public void onApplicationEvent(StageReadyEvent event) {
        try {
            primaryStage = event.getStage();
            initStage(primaryStage);
            log.info("主界面初始化完成");
        } catch (Exception e) {
            log.error("主界面初始化失败", e);
            throw new RuntimeException("无法启动应用界面", e);
        }
    }

    /**
     * 初始化主舞台
     */
    private void initStage(Stage stage) throws Exception {
        // 加载主界面FXML
        Parent root = fxmlLoader.load("/fxml/login.fxml");

        // 获取配置的窗口尺寸
        double width = appConfig.getWindow().getWidth();
        double height = appConfig.getWindow().getHeight();
        
        log.info("窗口配置尺寸: {}x{}", width, height);

        // 创建场景
        Scene scene = new Scene(root, width, height);

        // 加载CSS主题
        String cssPath = Objects.requireNonNull(
                getClass().getResource("/css/dark-tech.css")).toExternalForm();
        scene.getStylesheets().add(cssPath);

        // 配置舞台
        stage.setTitle(appConfig.getWindow().getTitle());
        stage.setMinWidth(appConfig.getWindow().getMinWidth());
        stage.setMinHeight(appConfig.getWindow().getMinHeight());
        stage.setWidth(width);
        stage.setHeight(height);
        stage.setMaximized(appConfig.getWindow().isMaximized());
        stage.setScene(scene);
        
        // 设置窗口居中显示
        stage.centerOnScreen();

        // 设置应用图标
        loadAppIcon(stage);

        // 关闭窗口时退出应用
        stage.setOnCloseRequest(e -> {
            log.info("用户关闭窗口");
            // 这里可以弹出确认对话框
            Platform.exit();
        });

        // 显示窗口
        stage.show();

        log.info("窗口已显示: 实际尺寸={}x{}, 最大化={}", 
                stage.getWidth(), stage.getHeight(), stage.isMaximized());
    }

    /**
     * 加载应用图标
     */
    private void loadAppIcon(Stage stage) {
        try {
            InputStream iconStream = getClass().getResourceAsStream("/images/logo.png");
            if (iconStream != null) {
                stage.getIcons().add(new Image(iconStream));
            }
        } catch (Exception e) {
            log.warn("加载应用图标失败: {}", e.getMessage());
        }
    }

    /**
     * 获取主舞台（供其他组件使用，如弹出对话框）
     */
    public static Stage getPrimaryStage() {
        return primaryStage;
    }
}
