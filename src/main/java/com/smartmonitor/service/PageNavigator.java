package com.smartmonitor.service;

import com.smartmonitor.config.SpringFXMLLoader;
import com.smartmonitor.controller.LiveMonitorController;
import com.smartmonitor.util.SpringContextHolder;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 页面导航服务
 * 管理内容区域的页面切换，支持页面缓存
 */
@Service
public class PageNavigator {

    private static final Logger log = LoggerFactory.getLogger(PageNavigator.class);

    private final SpringFXMLLoader fxmlLoader;

    /** 页面缓存 */
    private final Map<String, Parent> pageCache = new ConcurrentHashMap<>();

    /** 页面ID → FXML路径映射 */
    private final Map<String, String> pageRoutes = Map.of(
            "home", "/fxml/home.fxml",
            "live-monitor", "/fxml/live-monitor.fxml",
            "camera-manage", "/fxml/camera-manage.fxml",
            "alert-manage", "/fxml/alert-manage.fxml",
            "recording", "/fxml/recording-manage.fxml",
            "log-manage", "/fxml/log-manage.fxml",
            "user-manage", "/fxml/user-manage.fxml",
            "settings", "/fxml/settings.fxml"
    );

    /** 不缓存的页面（每次重新加载） */
    private final java.util.Set<String> noCachePages = java.util.Set.of(
            "live-monitor" // 实时监控页面不缓存，避免视频流问题
    );

    /** 内容容器引用 */
    private StackPane contentArea;

    /** 当前页面ID */
    private String currentPageId;

    @Autowired
    public PageNavigator(SpringFXMLLoader fxmlLoader) {
        this.fxmlLoader = fxmlLoader;
    }

    /**
     * 设置内容容器（由 MainController 调用）
     */
    public void setContentArea(StackPane contentArea) {
        this.contentArea = contentArea;
    }

    /**
     * 导航到指定页面
     *
     * @param pageId 页面标识
     * @return 是否导航成功
     */
    public boolean navigateTo(String pageId) {
        if (contentArea == null) {
            log.error("内容容器未设置");
            return false;
        }

        if (pageId.equals(currentPageId)) {
            log.debug("已在当前页面: {}", pageId);
            return true;
        }

        String fxmlPath = pageRoutes.get(pageId);
        if (fxmlPath == null) {
            log.error("未知页面: {}", pageId);
            return false;
        }

        try {
            Parent page = loadPage(pageId, fxmlPath);
            if (page == null) {
                log.error("页面加载失败: {}", pageId);
                showErrorPage(pageId);
                return false;
            }

            // 切换内容
            contentArea.getChildren().clear();
            contentArea.getChildren().add(page);
            /**
             * StackPane 本身，而是加载进来的 VBox 子页面没有限制宽度，
             * 它会把自己的 prefWidth 撑给父容器，导致整个 HBox 被撑宽，进而挤压侧边栏。
             */
            if (page instanceof Region region) {
                // 解绑旧的绑定（防止重复绑定报错）
                region.prefWidthProperty().unbind();
                region.maxWidthProperty().unbind();

                // 重新绑定
                region.prefWidthProperty().bind(contentArea.widthProperty());
                region.maxWidthProperty().bind(contentArea.widthProperty());
                region.minWidthProperty().set(0);
            }

            currentPageId = pageId;

            log.info("导航到: {} ({})", pageId, fxmlPath);

            if (noCachePages.contains(pageId)) {
                LiveMonitorController liveMonitorController = SpringContextHolder.getBean("liveMonitorController");
                liveMonitorController.resetVideoGridLayout();
            }
            return true;

        } catch (Exception e) {
            log.error("导航失败: {} - {}", pageId, e.getMessage(), e);
            showErrorPage(pageId);
            return false;
        }
    }

    /**
     * 加载页面（支持缓存）
     */
    private Parent loadPage(String pageId, String fxmlPath) throws IOException {
        // 检查缓存
        if (!noCachePages.contains(pageId) && pageCache.containsKey(pageId)) {
            log.debug("从缓存加载页面: {}", pageId);
            return pageCache.get(pageId);
        }

        // 检查FXML文件是否存在
        if (getClass().getResource(fxmlPath) == null) {
            log.warn("FXML文件不存在: {}，显示占位页面", fxmlPath);
            return createPlaceholderPage(pageId);
        }

        // 加载FXML
        Parent page = fxmlLoader.load(fxmlPath);

        // 缓存
        if (!noCachePages.contains(pageId)) {
            pageCache.put(pageId, page);
        }

        return page;
    }

    /**
     * 创建占位页面（FXML不存在时显示）
     */
    private Parent createPlaceholderPage(String pageId) {
        javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(15);
        box.setAlignment(javafx.geometry.Pos.CENTER);
        box.setStyle("-fx-background-color: #0a0e1a;");

        javafx.scene.control.Label icon = new javafx.scene.control.Label("🚧");
        icon.setStyle("-fx-font-size: 56px; -fx-opacity: 0.4;");

        javafx.scene.control.Label title = new javafx.scene.control.Label(
                "页面 \"" + pageId + "\" 正在开发中...");
        title.setStyle("-fx-text-fill: #557799; -fx-font-size: 18px;");

        javafx.scene.control.Label hint = new javafx.scene.control.Label(
                "该功能将在后续步骤中实现");
        hint.setStyle("-fx-text-fill: #334455; -fx-font-size: 14px;");

        box.getChildren().addAll(icon, title, hint);
        return box;
    }

    /**
     * 显示错误页面
     */
    private void showErrorPage(String pageId) {
        javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(15);
        box.setAlignment(javafx.geometry.Pos.CENTER);
        box.setStyle("-fx-background-color: #0a0e1a;");

        javafx.scene.control.Label icon = new javafx.scene.control.Label("⚠️");
        icon.setStyle("-fx-font-size: 56px;");

        javafx.scene.control.Label title = new javafx.scene.control.Label(
                "页面加载失败: " + pageId);
        title.setStyle("-fx-text-fill: #ff6666; -fx-font-size: 18px;");

        box.getChildren().addAll(icon, title);

        if (contentArea != null) {
            contentArea.getChildren().clear();
            contentArea.getChildren().add(box);
        }
    }

    /**
     * 清除页面缓存
     */
    public void clearCache() {
        pageCache.clear();
        log.info("页面缓存已清除");
    }

    /**
     * 清除指定页面缓存
     */
    public void clearCache(String pageId) {
        pageCache.remove(pageId);
    }

    /**
     * 获取当前页面ID
     */
    public String getCurrentPageId() {
        return currentPageId;
    }
}