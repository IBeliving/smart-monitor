package com.smartmonitor.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.smartmonitor.entity.SysOperationLog;
import com.smartmonitor.service.OperationLogService;
import com.smartmonitor.util.FXUtils;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.net.URL;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;

@Component
@Scope("prototype")
public class LogManageController implements Initializable {

    private static final Logger log = LoggerFactory.getLogger(LogManageController.class);

    @FXML private TableView<SysOperationLog> logTable;
    @FXML private TableColumn<SysOperationLog, String> colId, colTime, colUser, colType,
            colModule, colAction, colDesc, colResult, colMessage, colDuration;
    @FXML private ComboBox<String> typeFilter;
    @FXML private TextField userField;
    @FXML private DatePicker startDate, endDate;
    @FXML private ComboBox<Integer> pageSizeBox;
    @FXML private Label pageLabel, totalLabel, totalStat, todayStat, failStat;
    @FXML private Button prevBtn, nextBtn;

    @Autowired private OperationLogService logService;

    private final ObservableList<SysOperationLog> logList = FXCollections.observableArrayList();
    private int currentPage = 1, totalPages = 1;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setupFilters();
        setupTable();
        loadStats();
        loadData();
    }

    private void setupFilters() {
        typeFilter.setItems(FXCollections.observableArrayList(
                "全部类型", "LOGIN", "LOGOUT", "CAMERA", "ALERT",
                "RECORDING", "USER", "SYSTEM"));
        typeFilter.setValue("全部类型");

        pageSizeBox.setItems(FXCollections.observableArrayList(20, 50, 100));
        pageSizeBox.setValue(20);
        pageSizeBox.setOnAction(e -> { currentPage = 1; loadData(); });

        userField.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER) onSearch();
        });
    }

    private void setupTable() {
        colId.setCellValueFactory(d -> new SimpleStringProperty(
                String.valueOf(d.getValue().getId())));
        colTime.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getCreatedAt()));
        colUser.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getUsername()));
        colType.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getLogType()));

        // 类型着色
        colType.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); return; }
                setText(item);
                setAlignment(Pos.CENTER);
                switch (item) {
                    case "LOGIN", "LOGOUT" -> setStyle("-fx-text-fill:#00aaff;");
                    case "CAMERA" -> setStyle("-fx-text-fill:#a78bfa;");
                    case "ALERT" -> setStyle("-fx-text-fill:#ffaa00;");
                    case "USER" -> setStyle("-fx-text-fill:#51cf66;");
                    case "SYSTEM" -> setStyle("-fx-text-fill:#ff6b6b;");
                    default -> setStyle("-fx-text-fill:#aabbcc;");
                }
            }
        });

        colModule.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getModule() != null ? d.getValue().getModule() : ""));
        colAction.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getAction() != null ? d.getValue().getAction() : ""));
        colDesc.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getDescription() != null ? d.getValue().getDescription() : ""));

        // 结果状态
        colResult.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getResultStatus() == 1 ? "成功" : "失败"));
        colResult.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); return; }
                setText(item);
                setAlignment(Pos.CENTER);
                setStyle(item.equals("成功") ? "-fx-text-fill:#00ff88;" : "-fx-text-fill:#ff6b6b;");
            }
        });

        colMessage.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getResultMessage() != null ? d.getValue().getResultMessage() : ""));

        colDuration.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getDuration() != null ? d.getValue().getDuration() + "ms" : "-"));

        logTable.setItems(logList);

        // 双击查看详情
        logTable.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && !logTable.getSelectionModel().isEmpty()) {
                SysOperationLog log = logTable.getSelectionModel().getSelectedItem();
                showLogDetail(log);
            }
        });
    }

    private void loadStats() {
        try {
            Map<String, Long> stats = logService.getLogStats();
            totalStat.setText(String.valueOf(stats.getOrDefault("total", 0L)));
            todayStat.setText(String.valueOf(stats.getOrDefault("today", 0L)));
            failStat.setText(String.valueOf(stats.getOrDefault("todayFail", 0L)));
        } catch (Exception e) {
            log.warn("加载日志统计失败: {}", e.getMessage());
        }
    }

    private void loadData() {
        try {
            String type = "全部类型".equals(typeFilter.getValue()) ? null : typeFilter.getValue();
            String username = userField.getText().trim();
            String start = startDate.getValue() != null
                    ? startDate.getValue() + " 00:00:00" : null;
            String end = endDate.getValue() != null
                    ? endDate.getValue() + " 23:59:59" : null;

            IPage<SysOperationLog> page = logService.getLogPage(
                    currentPage, pageSizeBox.getValue(), type, username, start, end);

            logList.setAll(page.getRecords());
            totalPages = (int) Math.max(page.getPages(), 1);
            totalLabel.setText(String.format("共 %d 条", page.getTotal()));
            pageLabel.setText(String.format("%d / %d", currentPage, totalPages));
            prevBtn.setDisable(currentPage <= 1);
            nextBtn.setDisable(currentPage >= totalPages);

            loadStats();
        } catch (Exception e) {
            log.error("加载日志列表失败", e);
        }
    }

    // ---- 事件 ----
    @FXML private void onSearch() { currentPage = 1; loadData(); }

    @FXML
    private void onReset() {
        typeFilter.setValue("全部类型");
        userField.clear();
        startDate.setValue(null);
        endDate.setValue(null);
        currentPage = 1;
        loadData();
    }

    @FXML private void onRefresh() { loadData(); }
    @FXML private void onPrevPage() { if (currentPage > 1) { currentPage--; loadData(); } }
    @FXML private void onNextPage() { if (currentPage < totalPages) { currentPage++; loadData(); } }

    @FXML
    private void onClean() {
        Optional<String> result = FXUtils.inputDialog("清理旧日志",
                "清理多少天前的日志记录？", "30");
        result.ifPresent(days -> {
            try {
                int d = Integer.parseInt(days);
                if (d < 1) return;
                if (!FXUtils.confirm("确认清理",
                        "确定要清理 " + d + " 天前的日志记录吗？此操作不可撤销。")) return;
                int count = logService.cleanOldLogs(d);
                FXUtils.showInfo("已清理 " + count + " 条旧日志记录");
                loadData();
            } catch (NumberFormatException e) {
                FXUtils.showInfo("请输入有效数字");
            }
        });
    }

    private void showLogDetail(SysOperationLog log) {
        Alert dialog = new Alert(Alert.AlertType.INFORMATION);
        dialog.setTitle("日志详情");
        dialog.setHeaderText(null);

        GridPane grid = new GridPane();
        grid.setHgap(15); grid.setVgap(8);
        grid.setPadding(new Insets(15));

        int row = 0;
        addDetailRow(grid, row++, "日志ID", String.valueOf(log.getId()));
        addDetailRow(grid, row++, "时间", log.getCreatedAt());
        addDetailRow(grid, row++, "用户", log.getUsername());
        addDetailRow(grid, row++, "类型", log.getLogType());
        addDetailRow(grid, row++, "模块", log.getModule() != null ? log.getModule() : "-");
        addDetailRow(grid, row++, "动作", log.getAction() != null ? log.getAction() : "-");
        addDetailRow(grid, row++, "描述", log.getDescription() != null ? log.getDescription() : "-");
        addDetailRow(grid, row++, "结果", log.getResultStatus() == 1 ? "成功" : "失败");
        addDetailRow(grid, row++, "消息", log.getResultMessage() != null ? log.getResultMessage() : "-");
        addDetailRow(grid, row++, "耗时", log.getDuration() != null ? log.getDuration() + "ms" : "-");

        if (log.getErrorMessage() != null && !log.getErrorMessage().isEmpty()) {
            addDetailRow(grid, row++, "错误信息", log.getErrorMessage());
        }

        if (log.getRequestParams() != null && !log.getRequestParams().isEmpty()) {
            addDetailRow(grid, row++, "请求参数", log.getRequestParams());
        }

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().setPrefWidth(550);
        dialog.showAndWait();
    }

    private void addDetailRow(GridPane grid, int row, String key, String value) {
        Label k = new Label(key + ":");
        k.setStyle("-fx-text-fill:#888;-fx-font-weight:bold;-fx-font-size:13px;");
        Label v = new Label(value);
        v.setStyle("-fx-text-fill:#ccc;-fx-font-size:13px;");
        v.setWrapText(true);
        v.setMaxWidth(400);
        grid.add(k, 0, row);
        grid.add(v, 1, row);
    }
}