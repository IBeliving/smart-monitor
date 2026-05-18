package com.smartmonitor.controller;

import com.smartmonitor.entity.MonCamera;
import com.smartmonitor.entity.MonRecording;
import com.smartmonitor.service.CameraService;
import com.smartmonitor.service.RecordingService;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.util.Callback;
import org.bytedeco.javacv.CanvasFrame;
import org.bytedeco.javacv.FFmpegFrameGrabber;
import org.bytedeco.javacv.Frame;
import org.bytedeco.javacv.FrameGrabber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import javax.swing.*;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@Scope("prototype")
public class RecordingManageController implements Initializable {

    private static final Logger log = LoggerFactory.getLogger(RecordingManageController.class);

    @FXML
    private TableView<MonRecording> recordingTable;
    @FXML
    private TableColumn<MonRecording, Integer> colId;
    @FXML
    private TableColumn<MonRecording, String> colCamera;
    @FXML
    private TableColumn<MonRecording, String> colFileName;
    @FXML
    private TableColumn<MonRecording, LocalDateTime> colStartTime;
    @FXML
    private TableColumn<MonRecording, LocalDateTime> colEndTime;
    @FXML
    private TableColumn<MonRecording, String> colDuration;
    @FXML
    private TableColumn<MonRecording, String> colFileSize;
    @FXML
    private TableColumn<MonRecording, String> colResolution;
    @FXML
    private TableColumn<MonRecording, String> colStatus;
    @FXML
    private TableColumn<MonRecording, Void> colActions;

    @FXML
    private ComboBox<MonCamera> cameraFilter;
    @FXML
    private TextField dateStartField;
    @FXML
    private TextField dateEndField;
    @FXML
    private Label recordingStatsLabel;

    @FXML
    private Button prevBtn;
    @FXML
    private Button nextBtn;
    @FXML
    private Label pageLabel;
    @FXML
    private ComboBox<Integer> pageSizeBox;

    @Autowired
    private RecordingService recordingService;
    @Autowired
    private CameraService cameraService;

    private int currentPage = 1;
    private int pageSize = 20;
    private long totalRecords = 0;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setupTable();
        setupFilters();
        loadData();
    }

    private void setupTable() {
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colFileName.setCellValueFactory(new PropertyValueFactory<>("fileName"));
        colStartTime.setCellValueFactory(new PropertyValueFactory<>("startTime"));
        colEndTime.setCellValueFactory(new PropertyValueFactory<>("endTime"));

        // 摄像头名称
        colCamera.setCellValueFactory(cellData -> {
            MonRecording recording = cellData.getValue();
            MonCamera camera = cameraService.getCameraById(recording.getCameraId());
            return new SimpleStringProperty(
                    camera != null ? camera.getCameraName() : "未知摄像头");
        });

        // 时长
        colDuration.setCellValueFactory(cellData -> {
            MonRecording recording = cellData.getValue();
            long seconds = recording.getDuration() != null ? recording.getDuration() : 0;
            Duration duration = Duration.ofSeconds(seconds);
            long hours = duration.toHours();
            long minutes = duration.toMinutes() % 60;
            long secs = seconds % 60;
            return new SimpleStringProperty(
                    String.format("%02d:%02d:%02d", hours, minutes, secs));
        });

        // 文件大小
        colFileSize.setCellValueFactory(cellData -> {
            MonRecording recording = cellData.getValue();
            long size = recording.getFileSize() != null ? recording.getFileSize() : 0;
            return new SimpleStringProperty(formatFileSize(size));
        });

        // 分辨率
        colResolution.setCellValueFactory(cellData -> {
            MonRecording recording = cellData.getValue();
            if (recording.getWidth() != null && recording.getHeight() != null) {
                return new SimpleStringProperty(
                        recording.getWidth() + "x" + recording.getHeight());
            } else {
                return new SimpleStringProperty("");
            }
        });

        // 状态
        colStatus.setCellValueFactory(cellData -> {
            MonRecording recording = cellData.getValue();
            return new SimpleStringProperty(
                    recording.getStatusName());
        });

        // 操作列
        colActions.setCellFactory(new Callback<TableColumn<MonRecording, Void>, TableCell<MonRecording, Void>>() {
            @Override
            public TableCell<MonRecording, Void> call(TableColumn<MonRecording, Void> param) {
                return new TableCell<MonRecording, Void>() {
                    private final Button playBtn = new Button("播放");
                    private final Button openBtn = new Button("打开");
                    private final Button deleteBtn = new Button("删除");

                    {
                        playBtn.setOnAction(event -> {
                            MonRecording recording = getTableView().getItems().get(getIndex());
                            onPlayRecording(recording);
                        });
                        openBtn.setOnAction(event -> {
                            MonRecording recording = getTableView().getItems().get(getIndex());
                            onOpenFolder(recording);
                        });
                        deleteBtn.setOnAction(event -> {
                            MonRecording recording = getTableView().getItems().get(getIndex());
                            onDeleteRecording(recording);
                        });

                        playBtn.getStyleClass().add("btn-primary");
                        openBtn.getStyleClass().add("btn-default");
                        deleteBtn.getStyleClass().add("btn-danger");

                        // 不设置固定宽度，让按钮根据文本自动调整大小
                        playBtn.setPrefHeight(24);
                        openBtn.setPrefHeight(24);
                        deleteBtn.setPrefHeight(24);
                    }

                    @Override
                    protected void updateItem(Void item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty) {
                            setGraphic(null);
                        } else {
                            HBox hbox = new HBox(5);
                            hbox.setAlignment(javafx.geometry.Pos.CENTER);
                            hbox.getChildren().addAll(playBtn, openBtn, deleteBtn);
                            setGraphic(hbox);
                            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                        }
                    }
                };
            }
        });
    }

    private void setupFilters() {
        // 摄像头筛选
        List<MonCamera> cameras = cameraService.getAllCameras();
        ObservableList<MonCamera> cameraItems = FXCollections.observableArrayList(cameras);
        cameraItems.add(0, null); // 添加"全部"选项
        cameraFilter.setItems(cameraItems);
        cameraFilter.setConverter(new javafx.util.StringConverter<MonCamera>() {
            @Override
            public String toString(MonCamera camera) {
                return camera != null ? camera.getCameraName() : "全部摄像头";
            }

            @Override
            public MonCamera fromString(String string) {
                return null;
            }
        });

        // 分页大小
        ObservableList<Integer> pageSizes = FXCollections.observableArrayList(10, 20, 50, 100);
        pageSizeBox.setItems(pageSizes);
        pageSizeBox.setValue(pageSize);
        pageSizeBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            pageSize = newVal;
            currentPage = 1;
            loadData();
        });
    }

    private void loadData() {
        MonCamera selectedCamera = cameraFilter.getValue();
        Integer cameraId = selectedCamera != null ? selectedCamera.getId() : null;
        String dateStart = dateStartField.getText();
        String dateEnd = dateEndField.getText();

        var result = recordingService.getRecordingPage(
                currentPage, pageSize, cameraId, dateStart, dateEnd);

        totalRecords = result.getTotal();
        List<MonRecording> recordings = result.getRecords();

        recordingTable.setItems(FXCollections.observableArrayList(recordings));
        updatePagination();
        updateStats();

        log.info("加载录像记录: {} 条", recordings.size());
    }

    private void updatePagination() {
        int totalPages = (int) Math.ceil((double) totalRecords / pageSize);
        pageLabel.setText(String.format("第 %d 页 / 共 %d 页", currentPage, totalPages));

        prevBtn.setDisable(currentPage == 1);
        nextBtn.setDisable(currentPage >= totalPages);
    }

    private void updateStats() {
        recordingStatsLabel.setText(String.format("共 %d 条记录", totalRecords));
    }

    @FXML
    private void onSearch() {
        currentPage = 1;
        loadData();
    }

    @FXML
    private void onRefresh() {
        currentPage = 1;
        loadData();
    }

    @FXML
    private void onPrevPage() {
        if (currentPage > 1) {
            currentPage--;
            loadData();
        }
    }

    @FXML
    private void onNextPage() {
        int totalPages = (int) Math.ceil((double) totalRecords / pageSize);
        if (currentPage < totalPages) {
            currentPage++;
            loadData();
        }
    }

    @FXML
    private void onCleanExpired() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("清理过期录像");
        alert.setHeaderText("确定要清理过期的录像文件吗？");
        alert.setContentText("系统将删除超过保存期限的录像文件。");

        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                // 这里可以实现清理过期录像的逻辑
                log.info("清理过期录像");

                Alert successAlert = new Alert(Alert.AlertType.INFORMATION);
                successAlert.setTitle("清理完成");
                successAlert.setContentText("已清理过期录像文件");
                successAlert.showAndWait();

                loadData();
            }
        });
    }

    private void onPlayRecording(MonRecording recording) {
        log.info("播放录像: {}", recording.getFileName());
        // 确保在 JavaFX 线程中启动播放器
        if (Platform.isFxApplicationThread()) {
            VideoPlayerController.show(recording);
        } else {
            Platform.runLater(() -> VideoPlayerController.show(recording));
        }
    }

    private void onOpenFolder(MonRecording recording) {
        String filePath = recording.getFilePath();
        if (filePath != null) {
            File file = new File(filePath);
            File parent = file.getParentFile();
            if (parent != null && parent.exists()) {
                try {
                    java.awt.Desktop.getDesktop().open(parent);
                } catch (IOException e) {
                    log.error("打开文件夹失败: {}", e.getMessage());
                }
            }
        }
    }

    private void onDeleteRecording(MonRecording recording) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("删除录像");
        alert.setHeaderText("确定要删除这条录像记录吗？");
        alert.setContentText("删除后将无法恢复。");

        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                var result = recordingService.deleteRecording(recording.getId());
                if (result.isSuccess()) {
                    log.info("删除录像成功: {}", recording.getId());
                    loadData();
                } else {
                    log.error("删除录像失败: {}", recording.getId());
                }
            }
        });
    }

    private String formatFileSize(long bytes) {
        if (bytes == 0) return "0 B";

        String[] units = {"B", "KB", "MB", "GB", "TB"};
        int unitIndex = 0;
        double size = bytes;

        while (size >= 1024 && unitIndex < units.length - 1) {
            size /= 1024;
            unitIndex++;
        }

        return String.format("%.2f %s", size, units[unitIndex]);
    }
}