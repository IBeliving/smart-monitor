package com.smartmonitor.config;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * 自定义 FXML 加载器
 * 使用 Spring 的 ApplicationContext 作为 Controller 工厂
 * 这样 FXML 中声明的 Controller 会由 Spring 容器创建，支持依赖注入
 *
 * 用法:
 *   Parent root = springFXMLLoader.load("/fxml/main.fxml");
 */
@Component
public class SpringFXMLLoader {

    private final ApplicationContext applicationContext;

    @Autowired
    public SpringFXMLLoader(ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    /**
     * 加载FXML并返回根节点
     *
     * @param fxmlPath FXML文件路径（classpath相对路径，如 "/fxml/main.fxml"）
     * @return FXML根节点
     */
    public Parent load(String fxmlPath) throws IOException {
        FXMLLoader loader = createLoader(fxmlPath);
        return loader.load();
    }

    /**
     * 加载FXML并返回FXMLLoader（需要同时获取Controller时使用）
     *
     * @param fxmlPath FXML文件路径
     * @return FXMLLoader实例（调用load()后可getController()）
     */
    public FXMLLoader createLoader(String fxmlPath) {
        URL resource = getClass().getResource(fxmlPath);
        if (resource == null) {
            throw new IllegalArgumentException("FXML文件不存在: " + fxmlPath);
        }

        FXMLLoader loader = new FXMLLoader(resource);
        loader.setCharset(StandardCharsets.UTF_8);

        // 关键：使用Spring容器作为Controller工厂
        // 当FXML中声明了 fx:controller="com.xxx.XxxController"
        // JavaFX会调用此工厂方法来创建Controller实例
        // 这样Controller就是Spring Bean，可以使用@Autowired等注解
        loader.setControllerFactory(applicationContext::getBean);

        return loader;
    }

    /**
     * 加载FXML并返回结果（包含根节点和Controller）
     */
    public <T> LoadResult<T> loadWithController(String fxmlPath) throws IOException {
        FXMLLoader loader = createLoader(fxmlPath);
        Parent root = loader.load();
        T controller = loader.getController();
        return new LoadResult<>(root, controller);
    }

    /**
     * FXML加载结果
     */
    public record LoadResult<T>(Parent root, T controller) {
    }
}
