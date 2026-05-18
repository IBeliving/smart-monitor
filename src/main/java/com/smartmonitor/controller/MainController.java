package com.smartmonitor.controller;

import com.smartmonitor.common.Constants;
import com.smartmonitor.common.SessionContext;
import com.smartmonitor.common.exception.GlobalExceptionHandler;
import com.smartmonitor.component.NavButton;
import com.smartmonitor.config.AppConfig;
import com.smartmonitor.config.SpringFXMLLoader;
import com.smartmonitor.entity.SysUser;
import com.smartmonitor.service.AuthService;
import com.smartmonitor.service.PageNavigator;
import com.smartmonitor.util.DateTimeUtil;
import com.smartmonitor.util.FXUtils;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.net.URL;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 主界面控制器
 * 管理侧边栏导航、顶部栏、底部状态栏、内容区域切换
 */
@Component
@Scope("prototype")
public class MainController implements Initializable {

    private static final Logger log = LoggerFactory.getLogger(MainController.class);

    // ==================== FXML组件 - 顶部 ====================
    @FXML private HBox headerBar;
    @FXML private Label breadcrumbLabel;
    @FXML private Label dateLabel;
    @FXML private Label timeLabel;
    @FXML private Label alertCountLabel;
    @FXML private HBox alertIndicator;
    @FXML private MenuButton userMenuButton;

    // ==================== FXML组件 - 侧边栏 ====================
    @FXML private VBox sidebar;
    @FXML private VBox navContainer;
    @FXML private Button toggleSidebarBtn;

    // ==================== FXML组件 - 内容区 ====================
    @FXML private StackPane contentArea;

    // ==================== FXML组件 - 底部 ====================
    @FXML private Circle systemStatusDot;
    @FXML private Label systemStatusLabel;
    @FXML private Label cameraCountLabel;
    @FXML private Label alertStatusLabel;
    @FXML private Label memoryLabel;
    @FXML private Label versionLabel;

    // ==================== Spring注入 ====================
    @Autowired private SessionContext sessionContext;
    @Autowired private PageNavigator pageNavigator;
    @Autowired private AuthService authService;
    @Autowired private SpringFXMLLoader fxmlLoader;
    @Autowired private AppConfig appConfig;
    @Autowired private GlobalExceptionHandler exceptionHandler;

    // ==================== 内部状态 ====================
    private final List<NavButton> navButtons = new ArrayList<>();
    private NavButton activeNavButton;
    private Timeline clockTimeline;
    private Timeline memoryTimeline;
    private boolean sidebarCollapsed = false;

    /** 导航菜单定义: {分组标题, [{图标, 文字, pageId, 所需角色}...]} */
    private static final List<NavGroup> NAV_GROUPS = List.of(
            new NavGroup("概览", List.of(
                    new NavItem("🏠", "首页", "home", null)
            )),
            new NavGroup("监控中心", List.of(
                    new NavItem("📹", "实时监控", "live-monitor", null),
                    new NavItem("📷", "摄像头管理", "camera-manage", Constants.ROLE_OPERATOR),
                    new NavItem("🎬", "录像管理", "recording", Constants.ROLE_OPERATOR)
            )),
            new NavGroup("告警中心", List.of(
                    new NavItem("🔔", "告警管理", "alert-manage", null)
            )),
            new NavGroup("系统管理", List.of(
                    new NavItem("📋", "系统日志", "log-manage", Constants.ROLE_OPERATOR),
                    new NavItem("👥", "用户管理", "user-manage", Constants.ROLE_ADMIN),
                    new NavItem("⚙", "系统设置", "settings", Constants.ROLE_ADMIN)
            ))
    );

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("主界面控制器初始化...");

        // 1. 初始化页面导航器
        pageNavigator.setContentArea(contentArea);

        // 2. 构建侧边栏
        buildSidebar();

        // 3. 初始化顶部栏
        setupHeader();

        // 4. 启动时钟
        setupClock();

        // 5. 启动状态监控
        setupStatusMonitor();

        // 6. 默认导航到首页
        Platform.runLater(() -> navigateTo("home"));

        log.info("主界面控制器初始化完成");
    }

    // ==================== 侧边栏构建 ====================

    /**
     * 构建侧边栏导航按钮
     */
    private void buildSidebar() {
        navContainer.getChildren().clear();
        navButtons.clear();

        for (NavGroup group : NAV_GROUPS) {
            boolean groupHasVisibleItem = false;

            // 先检查本组是否有可见项
            for (NavItem item : group.items) {
                if (hasPermissionForNav(item.requiredRole)) {
                    groupHasVisibleItem = true;
                    break;
                }
            }

            if (!groupHasVisibleItem) continue;

            // 分组标题
            Label groupTitle = new Label(group.title);
            groupTitle.getStyleClass().add("nav-group-title");
            groupTitle.setPadding(new Insets(12, 0, 4, 12));
            navContainer.getChildren().add(groupTitle);

            // 导航按钮
            for (NavItem item : group.items) {
                if (!hasPermissionForNav(item.requiredRole)) continue;

                NavButton btn = new NavButton(item.icon, item.text, item.pageId);
                btn.setMaxWidth(Double.MAX_VALUE);
                btn.setPrefHeight(42);

                // 点击事件
                btn.setOnMouseClicked(e -> navigateTo(item.pageId));

                navButtons.add(btn);
                navContainer.getChildren().add(btn);
            }
        }
    }

    /**
     * 检查当前用户是否有导航权限
     */
    private boolean hasPermissionForNav(String requiredRole) {
        if (requiredRole == null) return true; // null表示所有角色可见
        
        // 直接检查用户角色编码，确保admin用户能看到所有菜单
        String currentRole = sessionContext.getCurrentRoleCode();
        if (Constants.ROLE_ADMIN.equals(currentRole)) {
            return true;
        }
        
        // 其他用户需要检查角色权限
        return sessionContext.hasRole(requiredRole);
    }

    /**
     * 导航到指定页面
     */
    private void navigateTo(String pageId) {
        // 1. 更新导航按钮选中状态
        for (NavButton btn : navButtons) {
            btn.setActive(btn.getPageId().equals(pageId));
            if (btn.isActive()) {
                activeNavButton = btn;
            }
        }

        // 2. 导航
        boolean success = pageNavigator.navigateTo(pageId);

        // 3. 更新面包屑
        if (success) {
            updateBreadcrumb(pageId);
        }
    }

    /**
     * 更新面包屑
     */
    private void updateBreadcrumb(String pageId) {
        String pageName = getPageName(pageId);
        breadcrumbLabel.setText(pageName);
    }

    /**
     * 获取页面显示名称
     */
    private String getPageName(String pageId) {
        for (NavGroup group : NAV_GROUPS) {
            for (NavItem item : group.items) {
                if (item.pageId.equals(pageId)) {
                    return item.text;
                }
            }
        }
        return pageId;
    }

    // ==================== 侧边栏折叠 ====================

    @FXML
    private void onToggleSidebar() {
        sidebarCollapsed = !sidebarCollapsed;

        double targetWidth = sidebarCollapsed ? 60 : 220;

        javafx.animation.Timeline timeline = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(Duration.ZERO,
                        new javafx.animation.KeyValue(sidebar.prefWidthProperty(), sidebar.getPrefWidth()),
                        new javafx.animation.KeyValue(sidebar.minWidthProperty(), sidebar.getMinWidth()),
                        new javafx.animation.KeyValue(sidebar.maxWidthProperty(), sidebar.getMaxWidth())
                ),
                new javafx.animation.KeyFrame(Duration.millis(250),
                        new javafx.animation.KeyValue(sidebar.prefWidthProperty(), targetWidth),
                        new javafx.animation.KeyValue(sidebar.minWidthProperty(), targetWidth),
                        new javafx.animation.KeyValue(sidebar.maxWidthProperty(), targetWidth)
                )
        );

        timeline.play();

        // 切换按钮图标
        toggleSidebarBtn.setText(sidebarCollapsed ? "▶" : "◀");

        // 折叠时隐藏文字，只显示图标
        for (NavButton btn : navButtons) {
            // NavButton内部子节点: icon, text, badge
            if (btn.getChildren().size() >= 2) {
                btn.getChildren().get(1).setVisible(!sidebarCollapsed);
                btn.getChildren().get(1).setManaged(!sidebarCollapsed);
            }
        }

        // 分组标题
        navContainer.getChildren().forEach(node -> {
            if (node instanceof Label label && label.getStyleClass().contains("nav-group-title")) {
                label.setVisible(!sidebarCollapsed);
                label.setManaged(!sidebarCollapsed);
            }
        });
    }

    // ==================== 顶部栏 ====================

    /**
     * 初始化顶部栏
     */
    private void setupHeader() {
        updateUserDisplay();

        // 版本号
        versionLabel.setText("v" + Constants.APP_VERSION);

        // 监听用户变化
        sessionContext.currentUserProperty().addListener((obs, oldUser, newUser) -> {
            Platform.runLater(this::updateUserDisplay);
        });
    }

    /**
     * 更新用户显示
     */
    private void updateUserDisplay() {
        SysUser user = sessionContext.getCurrentUser();
        if (user != null) {
            String displayName = user.getNickname() != null && !user.getNickname().isEmpty()
                    ? user.getNickname() : user.getUsername();
            String roleName = user.getRoleName() != null ? user.getRoleName() : "";
            userMenuButton.setText("👤 " + displayName + " (" + roleName + ")");
        } else {
            userMenuButton.setText("👤 未登录");
        }
    }

    /**
     * 设置实时时钟
     */
    private void setupClock() {
        clockTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            LocalDateTime now = LocalDateTime.now();
            dateLabel.setText(DateTimeUtil.formatDisplayDate(now) + " " +
                    DateTimeUtil.getWeekDay(now));
            timeLabel.setText(DateTimeUtil.formatTime(now));
        }));
        clockTimeline.setCycleCount(Animation.INDEFINITE);
        clockTimeline.play();
    }

    // ==================== 底部状态栏 ====================

    /**
     * 设置状态栏监控
     */
    private void setupStatusMonitor() {
        memoryTimeline = new Timeline(new KeyFrame(Duration.seconds(5), e -> {
            Runtime runtime = Runtime.getRuntime();
            long used = (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024;
            long total = runtime.totalMemory() / 1024 / 1024;
            memoryLabel.setText(String.format("💾 内存: %dMB / %dMB", used, total));
        }));
        memoryTimeline.setCycleCount(Animation.INDEFINITE);
        memoryTimeline.play();

        // 初始值
        memoryLabel.setText("💾 内存: 计算中...");
        cameraCountLabel.setText("📷 摄像头: 0/0");
        alertStatusLabel.setText("⚠ 未处理告警: 0");
    }

    /**
     * 更新摄像头计数（供外部调用）
     */
    public void updateCameraCount(int online, int total) {
        Platform.runLater(() -> {
            cameraCountLabel.setText(String.format("📷 摄像头: %d/%d", online, total));
        });
    }

    /**
     * 更新告警计数（供外部调用）
     */
    public void updateAlertCount(int count) {
        Platform.runLater(() -> {
            alertCountLabel.setText(String.valueOf(count));
            alertStatusLabel.setText("⚠ 未处理告警: " + count);

            if (count > 0) {
                alertIndicator.setStyle("-fx-cursor: hand;");
                alertCountLabel.getStyleClass().removeAll("alert-count-zero");
                alertCountLabel.getStyleClass().add("alert-count-active");

                // 点击告警图标跳转到告警管理
                alertIndicator.setOnMouseClicked(e -> navigateTo("alert-manage"));
            } else {
                alertCountLabel.getStyleClass().removeAll("alert-count-active");
                alertCountLabel.getStyleClass().add("alert-count-zero");
            }
        });
    }

    // ==================== 用户菜单事件 ====================

    /**
     * 个人信息
     */
    @FXML
    private void onProfile() {
        SysUser user = sessionContext.getCurrentUser();
        if (user == null) return;

        Alert dialog = new Alert(Alert.AlertType.INFORMATION);
        dialog.setTitle("个人信息");
        dialog.setHeaderText(null);

        GridPane grid = new GridPane();
        grid.setHgap(15);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        int row = 0;
        grid.add(createInfoLabel("用户名:"), 0, row);
        grid.add(createValueLabel(user.getUsername()), 1, row++);

        grid.add(createInfoLabel("昵称:"), 0, row);
        grid.add(createValueLabel(user.getNickname()), 1, row++);

        grid.add(createInfoLabel("角色:"), 0, row);
        grid.add(createValueLabel(user.getRoleName()), 1, row++);

        grid.add(createInfoLabel("邮箱:"), 0, row);
        grid.add(createValueLabel(user.getEmail() != null ? user.getEmail() : "-"), 1, row++);

        grid.add(createInfoLabel("手机:"), 0, row);
        grid.add(createValueLabel(user.getPhone() != null ? user.getPhone() : "-"), 1, row++);

        grid.add(createInfoLabel("登录次数:"), 0, row);
        grid.add(createValueLabel(String.valueOf(
                user.getLoginCount() != null ? user.getLoginCount() : 0)), 1, row++);

        grid.add(createInfoLabel("最后登录:"), 0, row);
        grid.add(createValueLabel(
                user.getLastLoginAt() != null ? user.getLastLoginAt() : "首次登录"), 1, row);

        dialog.getDialogPane().setContent(grid);
        dialog.showAndWait();
    }

    private Label createInfoLabel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #888888; -fx-font-size: 13px; -fx-font-weight: bold;");
        return label;
    }

    private Label createValueLabel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #ccddee; -fx-font-size: 13px;");
        return label;
    }

    /**
     * 修改密码
     */
    @FXML
    private void onChangePassword() {
        Dialog<String[]> dialog = new Dialog<>();
        dialog.setTitle("修改密码");
        dialog.setHeaderText("请输入原密码和新密码");

        ButtonType confirmBtn = new ButtonType("确认修改", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(confirmBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(14);
        grid.setPadding(new Insets(20, 40, 10, 20));

        PasswordField oldPwd = new PasswordField();
        oldPwd.setPromptText("原密码");
        oldPwd.setPrefWidth(250);

        PasswordField newPwd = new PasswordField();
        newPwd.setPromptText("新密码（至少6位）");
        newPwd.setPrefWidth(250);

        PasswordField confirmPwd = new PasswordField();
        confirmPwd.setPromptText("确认新密码");
        confirmPwd.setPrefWidth(250);

        grid.add(new Label("原密码:"), 0, 0);
        grid.add(oldPwd, 1, 0);
        grid.add(new Label("新密码:"), 0, 1);
        grid.add(newPwd, 1, 1);
        grid.add(new Label("确认密码:"), 0, 2);
        grid.add(confirmPwd, 1, 2);

        dialog.getDialogPane().setContent(grid);
        Platform.runLater(oldPwd::requestFocus);

        dialog.setResultConverter(buttonType -> {
            if (buttonType == confirmBtn) {
                return new String[]{oldPwd.getText(), newPwd.getText(), confirmPwd.getText()};
            }
            return null;
        });

        Optional<String[]> result = dialog.showAndWait();
        result.ifPresent(passwords -> {
            String oldPassword = passwords[0];
            String newPassword = passwords[1];
            String confirmPassword = passwords[2];

            if (newPassword == null || newPassword.length() < 6) {
                exceptionHandler.showInfo("新密码长度不能少于6位");
                return;
            }
            if (!newPassword.equals(confirmPassword)) {
                exceptionHandler.showInfo("两次输入的密码不一致");
                return;
            }

            var r = authService.changePassword(
                    sessionContext.getCurrentUserId(), oldPassword, newPassword);
            exceptionHandler.showInfo(r.getMessage());
        });
    }

    /**
     * 退出登录
     */
    @FXML
    private void onLogout() {
        boolean confirmed = FXUtils.confirm("退出登录", "确定要退出登录吗？");
        if (!confirmed) return;

        authService.logout();
        stopTimers();
        pageNavigator.clearCache();

        // 切换回登录界面
        try {
            Stage stage = (Stage) sidebar.getScene().getWindow();
            Parent loginRoot = fxmlLoader.load("/fxml/login.fxml");

            Scene loginScene = new Scene(loginRoot, 1440, 900);
            String cssPath = Objects.requireNonNull(
                    getClass().getResource("/css/dark-tech.css")).toExternalForm();
            loginScene.getStylesheets().add(cssPath);

            stage.setTitle(appConfig.getWindow().getTitle() + " - 登录");
            stage.setScene(loginScene);
            stage.centerOnScreen();

            log.info("已切换到登录界面");
        } catch (Exception e) {
            log.error("切换登录界面失败", e);
            exceptionHandler.handleSystemException("退出登录", e);
        }
    }

    // ==================== 生命周期 ====================

    /**
     * 停止所有定时器
     */
    private void stopTimers() {
        if (clockTimeline != null) clockTimeline.stop();
        if (memoryTimeline != null) memoryTimeline.stop();
    }

    /**
     * 销毁
     */
    public void destroy() {
        stopTimers();
        log.info("主界面控制器资源已释放");
    }

    // ==================== 导航数据结构 ====================

    private record NavItem(String icon, String text, String pageId, String requiredRole) {}

    private record NavGroup(String title, List<NavItem> items) {}
}