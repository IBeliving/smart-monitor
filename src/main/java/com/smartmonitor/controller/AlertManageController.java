package com.smartmonitor.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.smartmonitor.common.Result;
import com.smartmonitor.common.SessionContext;
import com.smartmonitor.entity.MonAlertRecord;
import com.smartmonitor.entity.MonCamera;
import com.smartmonitor.service.AlertService;
import com.smartmonitor.service.CameraService;
import com.smartmonitor.util.FXUtils;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.CheckBoxTableCell;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.io.File;
import java.net.URL;
import java.util.*;
import java.util.stream.Collectors;

@Component
@Scope("prototype")
public class AlertManageController implements Initializable {

    private static final Logger log = LoggerFactory.getLogger(AlertManageController.class);

    @FXML private TableView<MonAlertRecord> alertTable;
    @FXML private TableColumn<MonAlertRecord, Boolean> colSelect;
    @FXML private TableColumn<MonAlertRecord, String> colId, colTime, colCamera, colType,
            colLevel, colScore, colTitle, colStatus, colHandler, colHandleTime;
    @FXML private TableColumn<MonAlertRecord, Void> colActions;
    @FXML private ComboBox<String> cameraFilter, typeFilter, levelFilter, statusFilter;
    @FXML private DatePicker startDate, endDate;
    @FXML private ComboBox<Integer> pageSizeBox;
    @FXML private Label pageLabel, totalLabel, unhandledCount, todayCount, criticalCount;
    @FXML private Button prevBtn, nextBtn;

    @Autowired private AlertService alertService;
    @Autowired private CameraService cameraService;
    @Autowired private SessionContext sessionContext;

    private final ObservableList<MonAlertRecord> alertList = FXCollections.observableArrayList();
    private final Map<Integer, SimpleBooleanProperty> selectionMap = new HashMap<>();
    private List<MonCamera> cameras;
    private int currentPage = 1, totalPages = 1;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setupFilters();
        setupTable();
        loadStats();
        loadData();
    }

    private void setupFilters() {
        cameras = cameraService.getAllCameras();
        cameraFilter.getItems().add("全部摄像头");
        cameras.forEach(c -> cameraFilter.getItems().add(c.getCameraName()));
        cameraFilter.setValue("全部摄像头");

        typeFilter.setItems(FXCollections.observableArrayList(
                "全部类型", "移动检测", "信号丢失", "手动告警", "AI检测"));
        typeFilter.setValue("全部类型");

        levelFilter.setItems(FXCollections.observableArrayList(
                "全部级别", "信息", "警告", "危险", "严重"));
        levelFilter.setValue("全部级别");

        statusFilter.setItems(FXCollections.observableArrayList(
                "全部状态", "未处理", "已确认", "已处理", "已忽略"));
        statusFilter.setValue("全部状态");

        pageSizeBox.setItems(FXCollections.observableArrayList(10, 20, 50, 100));
        pageSizeBox.setValue(20);
        pageSizeBox.setOnAction(e -> { currentPage = 1; loadData(); });
    }

    private void setupTable() {
        // 勾选列
        colSelect.setCellFactory(col -> new TableCell<>() {
            private final CheckBox checkBox = new CheckBox();
            {
                checkBox.setStyle("-fx-cursor: hand;");
            }
            @Override
            protected void updateItem(Boolean item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) { setGraphic(null); return; }
                MonAlertRecord alert = getTableView().getItems().get(getIndex());
                SimpleBooleanProperty prop = selectionMap.computeIfAbsent(
                        alert.getId(), k -> new SimpleBooleanProperty(false));
                checkBox.selectedProperty().unbind();
                checkBox.selectedProperty().bindBidirectional(prop);
                setGraphic(checkBox);
                setAlignment(Pos.CENTER);
            }
        });

        colId.setCellValueFactory(d -> new SimpleStringProperty(
                String.valueOf(d.getValue().getId())));
        colTime.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getCreatedAt()));
        colCamera.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getCameraName()));
        colType.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getAlertTypeName()));
        colScore.setCellValueFactory(d -> new SimpleStringProperty(
                String.valueOf(d.getValue().getAlertScore())));
        colTitle.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getTitle()));
        colHandler.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getHandleUser() != null && !d.getValue().getHandleUser().isEmpty()
                        ? d.getValue().getHandleUser() : "-"));
        colHandleTime.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getHandleTime() != null ? d.getValue().getHandleTime() : "-"));

        // 级别着色
        colLevel.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getAlertLevelName()));
        colLevel.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); return; }
                setText(item);
                setAlignment(Pos.CENTER);
                switch (item) {
                    case "严重" -> setStyle("-fx-text-fill:#ff2222;-fx-font-weight:bold;");
                    case "危险" -> setStyle("-fx-text-fill:#ff6b6b;-fx-font-weight:bold;");
                    case "警告" -> setStyle("-fx-text-fill:#ffaa00;");
                    default -> setStyle("-fx-text-fill:#00aaff;");
                }
            }
        });

        // 状态着色
        colStatus.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getHandleStatusName()));
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setGraphic(null); setText(null); return; }
                Label badge = new Label(item);
                badge.setPadding(new Insets(2, 8, 2, 8));
                String style = switch (item) {
                    case "未处理" -> "-fx-background-color:#331a00;-fx-text-fill:#ffaa00;";
                    case "已确认" -> "-fx-background-color:#002233;-fx-text-fill:#00aaff;";
                    case "已处理" -> "-fx-background-color:#003318;-fx-text-fill:#00ff88;";
                    case "已忽略" -> "-fx-background-color:#1a1a2e;-fx-text-fill:#666688;";
                    default -> "-fx-background-color:#1a2535;-fx-text-fill:#aabbcc;";
                };
                badge.setStyle(style + "-fx-background-radius:10;-fx-font-size:11px;");
                setGraphic(badge); setText(null); setAlignment(Pos.CENTER);
            }
        });

        // 操作列
        colActions.setCellFactory(col -> new TableCell<>() {
            final Button viewBtn = new Button("详情");
            final Button confirmBtn = new Button("确认");
            final Button handleBtn = new Button("处理");
            final Button ignoreBtn = new Button("忽略");
            final HBox box = new HBox(4, viewBtn, confirmBtn, handleBtn, ignoreBtn);
            {
                box.setAlignment(Pos.CENTER);
                viewBtn.getStyleClass().add("btn-table-primary");
                confirmBtn.getStyleClass().add("btn-table-warning");
                handleBtn.getStyleClass().add("btn-table-primary");
                ignoreBtn.getStyleClass().add("btn-table-danger");

                viewBtn.setOnAction(e -> onViewDetail(
                        getTableView().getItems().get(getIndex())));
                confirmBtn.setOnAction(e -> onConfirm(
                        getTableView().getItems().get(getIndex())));
                handleBtn.setOnAction(e -> onHandle(
                        getTableView().getItems().get(getIndex())));
                ignoreBtn.setOnAction(e -> onIgnore(
                        getTableView().getItems().get(getIndex())));
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) { setGraphic(null); return; }
                MonAlertRecord alert = getTableView().getItems().get(getIndex());
                boolean handled = alert.getHandleStatus() != null && alert.getHandleStatus() >= 2;
                confirmBtn.setDisable(handled);
                handleBtn.setDisable(handled);
                ignoreBtn.setDisable(handled);
                setGraphic(box);
            }
        });

        alertTable.setItems(alertList);
    }

    private void loadStats() {
        try {
            Map<String, Object> stats = alertService.getAlertStats();
            unhandledCount.setText(String.valueOf(stats.getOrDefault("unhandled", 0)));
            todayCount.setText(String.valueOf(stats.getOrDefault("today", 0)));
            criticalCount.setText(String.valueOf(stats.getOrDefault("critical", 0)));
        } catch (Exception e) {
            log.warn("加载告警统计失败: {}", e.getMessage());
        }
    }

    private void loadData() {
        try {
            Integer cameraId = getSelectedCameraId();
            String type = getSelectedType();
            Integer level = getSelectedLevel();
            Integer status = getSelectedStatus();
            String start = startDate.getValue() != null
                    ? startDate.getValue() + " 00:00:00" : null;
            String end = endDate.getValue() != null
                    ? endDate.getValue() + " 23:59:59" : null;

            IPage<MonAlertRecord> page = alertService.getAlertPage(
                    currentPage, pageSizeBox.getValue(),
                    cameraId, type, level, status, start, end);

            selectionMap.clear();
            alertList.setAll(page.getRecords());
            totalPages = (int) Math.max(page.getPages(), 1);
            totalLabel.setText(String.format("共 %d 条", page.getTotal()));
            pageLabel.setText(String.format("%d / %d", currentPage, totalPages));
            prevBtn.setDisable(currentPage <= 1);
            nextBtn.setDisable(currentPage >= totalPages);

            loadStats();
        } catch (Exception e) {
            log.error("加载告警列表失败", e);
        }
    }

    private Integer getSelectedCameraId() {
        String sel = cameraFilter.getValue();
        if (sel == null || "全部摄像头".equals(sel)) return null;
        return cameras.stream()
                .filter(c -> c.getCameraName().equals(sel))
                .findFirst().map(MonCamera::getId).orElse(null);
    }

    private String getSelectedType() {
        return switch (typeFilter.getValue()) {
            case "移动检测" -> "MOTION"; case "信号丢失" -> "SIGNAL_LOST";
            case "手动告警" -> "MANUAL"; case "AI检测" -> "AI"; default -> null;
        };
    }

    private Integer getSelectedLevel() {
        return switch (levelFilter.getValue()) {
            case "信息" -> 1; case "警告" -> 2;
            case "危险" -> 3; case "严重" -> 4; default -> null;
        };
    }

    private Integer getSelectedStatus() {
        return switch (statusFilter.getValue()) {
            case "未处理" -> 0; case "已确认" -> 1;
            case "已处理" -> 2; case "已忽略" -> 3; default -> null;
        };
    }

    private List<Integer> getSelectedIds() {
        return selectionMap.entrySet().stream()
                .filter(e -> e.getValue().get())
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    // ---- 事件 ----
    @FXML private void onSearch() { currentPage = 1; loadData(); }

    @FXML
    private void onReset() {
        cameraFilter.setValue("全部摄像头");
        typeFilter.setValue("全部类型");
        levelFilter.setValue("全部级别");
        statusFilter.setValue("全部状态");
        startDate.setValue(null);
        endDate.setValue(null);
        currentPage = 1;
        loadData();
    }

    @FXML private void onRefresh() { loadData(); }
    @FXML private void onPrevPage() { if (currentPage > 1) { currentPage--; loadData(); } }
    @FXML private void onNextPage() { if (currentPage < totalPages) { currentPage++; loadData(); } }

    @FXML
    private void onBatchConfirm() {
        List<Integer> ids = getSelectedIds();
        if (ids.isEmpty()) { FXUtils.showInfo("请先勾选需要确认的告警"); return; }
        if (!FXUtils.confirm("批量确认", "确定要确认选中的 " + ids.size() + " 条告警吗？")) return;
        alertService.batchConfirm(ids);
        loadData();
    }

    @FXML
    private void onBatchIgnore() {
        List<Integer> ids = getSelectedIds();
        if (ids.isEmpty()) { FXUtils.showInfo("请先勾选需要忽略的告警"); return; }
        if (!FXUtils.confirm("批量忽略", "确定要忽略选中的 " + ids.size() + " 条告警吗？")) return;
        alertService.batchIgnore(ids);
        loadData();
    }

    @FXML
    private void onCleanOld() {
        Optional<String> result = FXUtils.inputDialog("清理旧记录",
                "清理多少天前的告警记录？", "30");
        result.ifPresent(days -> {
            try {
                int d = Integer.parseInt(days);
                if (d < 1) return;
                if (!FXUtils.confirm("确认清理",
                        "确定要清理 " + d + " 天前的告警记录吗？此操作不可撤销。")) return;
                int count = alertService.cleanOldAlerts(d);
                FXUtils.showInfo("已清理 " + count + " 条旧告警记录");
                loadData();
            } catch (NumberFormatException e) {
                FXUtils.showInfo("请输入有效数字");
            }
        });
    }

    private void onConfirm(MonAlertRecord alert) {
        alertService.confirmAlert(alert.getId());
        loadData();
    }

    private void onHandle(MonAlertRecord alert) {
        Optional<String> result = FXUtils.inputDialog("处理告警",
                "请输入处理备注:", "");
        result.ifPresent(remark -> {
            alertService.handleAlert(alert.getId(), remark);
            loadData();
        });
    }

    private void onIgnore(MonAlertRecord alert) {
        if (FXUtils.confirm("忽略告警", "确定要忽略此告警吗？")) {
            alertService.ignoreAlert(alert.getId());
            loadData();
        }
    }

    private void onViewDetail(MonAlertRecord alert) {
        Alert dialog = new Alert(Alert.AlertType.INFORMATION);
        dialog.setTitle("告警详情");
        dialog.setHeaderText(null);

        GridPane grid = new GridPane();
        grid.setHgap(15); grid.setVgap(8);
        grid.setPadding(new Insets(15));

        int row = 0;
        addDetailRow(grid, row++, "告警ID", String.valueOf(alert.getId()));
        addDetailRow(grid, row++, "摄像头", alert.getCameraName());
        addDetailRow(grid, row++, "类型", alert.getAlertTypeName());
        addDetailRow(grid, row++, "级别", alert.getAlertLevelName());
        addDetailRow(grid, row++, "评分", String.valueOf(alert.getAlertScore()));
        addDetailRow(grid, row++, "标题", alert.getTitle());
        addDetailRow(grid, row++, "描述", alert.getDescription());
        addDetailRow(grid, row++, "时间", alert.getCreatedAt());
        addDetailRow(grid, row++, "状态", alert.getHandleStatusName());
        addDetailRow(grid, row++, "处理人",
                alert.getHandleUser() != null && !alert.getHandleUser().isEmpty()
                        ? alert.getHandleUser() : "-");
        addDetailRow(grid, row++, "处理时间",
                alert.getHandleTime() != null ? alert.getHandleTime() : "-");
        addDetailRow(grid, row++, "处理备注",
                alert.getHandleRemark() != null && !alert.getHandleRemark().isEmpty()
                        ? alert.getHandleRemark() : "-");

        // 截图
        if (alert.getSnapshotPath() != null && !alert.getSnapshotPath().isEmpty()) {
            File snapFile = new File(alert.getSnapshotPath());
            if (snapFile.exists()) {
                try {
                    ImageView iv = new ImageView(new Image(
                            snapFile.toURI().toString(), 300, 200, true, true));
                    iv.setPreserveRatio(true);
                    grid.add(new Label("截图:"), 0, row);
                    grid.add(iv, 1, row);
                } catch (Exception ignored) {}
            }
        }

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().setPrefWidth(500);
        dialog.showAndWait();
    }

    private void addDetailRow(GridPane grid, int row, String key, String value) {
        Label k = new Label(key + ":");
        k.setStyle("-fx-text-fill:#888;-fx-font-weight:bold;-fx-font-size:13px;");
        Label v = new Label(value);
        v.setStyle("-fx-text-fill:#ccc;-fx-font-size:13px;");
        v.setWrapText(true);
        v.setMaxWidth(350);
        grid.add(k, 0, row);
        grid.add(v, 1, row);
    }
}