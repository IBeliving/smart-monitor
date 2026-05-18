package com.smartmonitor.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartmonitor.common.Constants;
import com.smartmonitor.common.SessionContext;
import com.smartmonitor.entity.MonAlertRecord;
import com.smartmonitor.entity.MonCamera;
import com.smartmonitor.entity.SysUser;
import com.smartmonitor.mapper.MonAlertRecordMapper;
import com.smartmonitor.mapper.MonCameraMapper;
import com.smartmonitor.mapper.SysUserMapper;
import com.smartmonitor.service.PageNavigator;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.net.URL;
import java.util.List;
import java.util.ResourceBundle;

/**
 * 首页仪表盘控制器
 */
@Component
@Scope("prototype")
public class HomeController implements Initializable {

    private static final Logger log = LoggerFactory.getLogger(HomeController.class);

    // ---- FXML ----
    @FXML private Label welcomeLabel;
    @FXML private HBox statCardsRow;
    @FXML private HBox quickActionRow;
    @FXML private GridPane sysInfoGrid;
    @FXML private TableView<MonAlertRecord> recentAlertTable;
    @FXML private TableColumn<MonAlertRecord, String> alertColTime;
    @FXML private TableColumn<MonAlertRecord, String> alertColCamera;
    @FXML private TableColumn<MonAlertRecord, String> alertColType;
    @FXML private TableColumn<MonAlertRecord, String> alertColLevel;
    @FXML private TableColumn<MonAlertRecord, String> alertColDesc;
    @FXML private TableColumn<MonAlertRecord, String> alertColStatus;

    // ---- Spring注入 ----
    @Autowired private SessionContext sessionContext;
    @Autowired private PageNavigator pageNavigator;
    @Autowired private MonCameraMapper cameraMapper;
    @Autowired private MonAlertRecordMapper alertMapper;
    @Autowired private SysUserMapper userMapper;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("首页仪表盘初始化");

        setupWelcome();
        setupStatCards();
        setupQuickActions();
        setupSystemInfo();
        setupRecentAlerts();
    }

    /**
     * 欢迎语
     */
    private void setupWelcome() {
        SysUser user = sessionContext.getCurrentUser();
        if (user != null) {
            String name = user.getNickname() != null && !user.getNickname().isEmpty()
                    ? user.getNickname() : user.getUsername();
            welcomeLabel.setText("👋 欢迎回来, " + name);
        }
    }

    /**
     * 统计卡片
     */
    private void setupStatCards() {
        statCardsRow.getChildren().clear();

        // 摄像头统计
        long totalCameras = countCameras(null);
        long onlineCameras = countCameras(1);

        // 告警统计
        long unhandledAlerts = countUnhandledAlerts();
        long todayAlerts = countTodayAlerts();

        // 用户统计
        long totalUsers = countUsers();

        statCardsRow.getChildren().addAll(
                createStatCard("📷", "摄像头总数", String.valueOf(totalCameras),
                        "在线: " + onlineCameras, "#00aaff"),
                createStatCard("✅", "在线摄像头", String.valueOf(onlineCameras),
                        "离线: " + (totalCameras - onlineCameras), "#00ff88"),
                createStatCard("⚠", "未处理告警", String.valueOf(unhandledAlerts),
                        "今日: " + todayAlerts,
                        unhandledAlerts > 0 ? "#ff6b6b" : "#00ff88"),
                createStatCard("👥", "系统用户", String.valueOf(totalUsers),
                        "当前: " + sessionContext.getCurrentUsername(), "#a78bfa")
        );
    }

    /**
     * 创建统计卡片
     */
    private VBox createStatCard(String icon, String title, String value,
                                String subText, String accentColor) {
        VBox card = new VBox(8);
        card.getStyleClass().add("stat-card");
        card.setPadding(new Insets(18, 20, 18, 20));
        card.setPrefWidth(250);
        card.setMinWidth(200);
        HBox.setHgrow(card, Priority.ALWAYS);

        // 顶部：图标 + 标题
        HBox top = new HBox(8);
        top.setAlignment(Pos.CENTER_LEFT);

        Label iconLbl = new Label(icon);
        iconLbl.setStyle("-fx-font-size: 22px;");

        Label titleLbl = new Label(title);
        titleLbl.setStyle("-fx-text-fill: #8899aa; -fx-font-size: 13px;");

        top.getChildren().addAll(iconLbl, titleLbl);

        // 数值
        Label valueLbl = new Label(value);
        valueLbl.setStyle(String.format(
                "-fx-text-fill: %s; -fx-font-size: 36px; -fx-font-weight: bold;", accentColor));

        // 副文本
        Label subLbl = new Label(subText);
        subLbl.setStyle("-fx-text-fill: #556677; -fx-font-size: 12px;");

        card.getChildren().addAll(top, valueLbl, subLbl);

        // 左边框颜色
        card.setStyle(card.getStyle() + String.format(
                "-fx-border-color: %s22 %s22 %s22 %s; -fx-border-width: 1 1 1 3;",
                accentColor, accentColor, accentColor, accentColor));

        return card;
    }

    /**
     * 快捷操作
     */
    private void setupQuickActions() {
        quickActionRow.getChildren().clear();

        quickActionRow.getChildren().addAll(
                createQuickAction("📹", "实时监控", "打开监控画面",
                        () -> pageNavigator.navigateTo("live-monitor")),
                createQuickAction("📷", "摄像头管理", "管理摄像头设备",
                        () -> pageNavigator.navigateTo("camera-manage")),
                createQuickAction("🔔", "告警管理", "查看告警记录",
                        () -> pageNavigator.navigateTo("alert-manage")),
                createQuickAction("📋", "系统日志", "查看操作日志",
                        () -> pageNavigator.navigateTo("log-manage"))
        );
    }

    /**
     * 创建快捷操作按钮
     */
    private VBox createQuickAction(String icon, String title,
                                   String desc, Runnable action) {
        VBox box = new VBox(6);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("quick-action-card");
        box.setPadding(new Insets(20, 25, 20, 25));
        box.setPrefWidth(160);
        box.setCursor(javafx.scene.Cursor.HAND);
        HBox.setHgrow(box, Priority.ALWAYS);

        Label iconLbl = new Label(icon);
        iconLbl.setStyle("-fx-font-size: 32px;");

        Label titleLbl = new Label(title);
        titleLbl.setStyle("-fx-text-fill: #ccddee; -fx-font-size: 14px; -fx-font-weight: bold;");

        Label descLbl = new Label(desc);
        descLbl.setStyle("-fx-text-fill: #8899aa; -fx-font-size: 12px; -fx-text-alignment: center;");
        descLbl.setWrapText(true);

        box.getChildren().addAll(iconLbl, titleLbl, descLbl);

        box.setOnMouseClicked(e -> action.run());

        return box;
    }

    /**
     * 系统信息
     */
    private void setupSystemInfo() {
        sysInfoGrid.getChildren().clear();

        String[][] sysInfo = {
                {"系统版本", Constants.APP_VERSION},
                {"Java版本", System.getProperty("java.version")},
                {"操作系统", System.getProperty("os.name") + " " + System.getProperty("os.version")},
                {"运行内存", getRuntimeInfo()},
                {"数据库", "SQLite 3.45.3.0"},
                {"Spring Boot", "3.2.5"},
                {"JavaFX", "21.0.2"},
                {"CPU核心", Runtime.getRuntime().availableProcessors() + " 核"}
        };

        for (int i = 0; i < sysInfo.length; i++) {
            Label keyLabel = new Label(sysInfo[i][0] + ":");
            keyLabel.setStyle("-fx-text-fill: #8899aa; -fx-font-size: 12px; -fx-font-weight: bold;");
            sysInfoGrid.add(keyLabel, 0, i);

            Label valueLabel = new Label(sysInfo[i][1]);
            valueLabel.setStyle("-fx-text-fill: #ccddee; -fx-font-size: 12px;");
            sysInfoGrid.add(valueLabel, 1, i);
        }
    }

    /**
     * 获取运行内存信息
     */
    private String getRuntimeInfo() {
        long memory = Runtime.getRuntime().totalMemory() / 1024 / 1024;
        return memory + " MB 内存";
    }

    /**
     * 最近告警
     */
    private void setupRecentAlerts() {
        // 设置列
        alertColTime.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getCreatedAt()));
        alertColCamera.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getCameraName()));
        alertColType.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getAlertTypeName()));
        alertColLevel.setCellValueFactory(cellData -> {
            return new SimpleStringProperty(cellData.getValue().getAlertLevelName());
        });
        alertColDesc.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getDescription()));
        alertColStatus.setCellValueFactory(cellData -> {
            return new SimpleStringProperty(cellData.getValue().getHandleStatusName());
        });

        // 加载数据
        List<MonAlertRecord> alerts = alertMapper.selectList(
                new LambdaQueryWrapper<MonAlertRecord>()
                        .orderByDesc(MonAlertRecord::getCreatedAt)
                        .last("LIMIT 10")
        );

        recentAlertTable.setItems(FXCollections.observableArrayList(alerts));
    }

    /**
     * 查看全部告警
     */
    @FXML
    private void onViewAllAlerts() {
        pageNavigator.navigateTo("alert-manage");
    }

    // ---- 统计方法 ----

    /**
     * 统计摄像头数量
     */
    private long countCameras(Integer status) {
        LambdaQueryWrapper<MonCamera> query = new LambdaQueryWrapper<>();
        if (status != null) {
            query.eq(MonCamera::getStatus, status);
        }
        return cameraMapper.selectCount(query);
    }

    /**
     * 统计未处理告警
     */
    private long countUnhandledAlerts() {
        return alertMapper.selectCount(
                new LambdaQueryWrapper<MonAlertRecord>()
                        .eq(MonAlertRecord::getHandleStatus, 0)
        );
    }

    /**
     * 统计今日告警
     */
    private long countTodayAlerts() {
        String today = java.time.LocalDate.now().toString();
        return alertMapper.selectCount(
                new LambdaQueryWrapper<MonAlertRecord>()
                        .like(MonAlertRecord::getCreatedAt, today)
        );
    }

    /**
     * 统计用户数量
     */
    private long countUsers() {
        return userMapper.selectCount(null);
    }
}