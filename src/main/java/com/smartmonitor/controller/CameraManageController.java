package com.smartmonitor.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.smartmonitor.common.Result;
import com.smartmonitor.entity.MonCamera;
import com.smartmonitor.entity.MonCameraGroup;
import com.smartmonitor.service.CameraService;
import com.smartmonitor.service.VideoStreamService;
import com.smartmonitor.util.FXUtils;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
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

import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;

@Component
@Scope("prototype")
public class CameraManageController implements Initializable {

    private static final Logger log = LoggerFactory.getLogger(CameraManageController.class);

    @FXML private TableView<MonCamera> cameraTable;
    @FXML private TableColumn<MonCamera, String> colId, colName, colCode, colType,
            colUrl, colResolution, colStatus, colGroup, colLocation;
    @FXML private TableColumn<MonCamera, Void> colActions;
    @FXML private TextField searchField;
    @FXML private ComboBox<String> typeFilter, statusFilter;
    @FXML private ComboBox<Integer> pageSizeBox;
    @FXML private Label statsLabel, pageLabel;
    @FXML private Button prevBtn, nextBtn;

    @Autowired private CameraService cameraService;
    @Autowired private VideoStreamService videoStreamService;

    private final ObservableList<MonCamera> cameraList = FXCollections.observableArrayList();
    private List<MonCameraGroup> groups;
    private int currentPage = 1, totalPages = 1;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setupFilters();
        setupTable();
        groups = cameraService.getAllGroups();
        loadData();
    }

    private void setupFilters() {
        typeFilter.setItems(FXCollections.observableArrayList(
                "全部类型", "本地摄像头", "USB摄像头", "RTSP", "HTTP", "ONVIF"));
        typeFilter.setValue("全部类型");
        typeFilter.setOnAction(e -> { currentPage = 1; loadData(); });

        statusFilter.setItems(FXCollections.observableArrayList(
                "全部状态", "在线", "离线"));
        statusFilter.setValue("全部状态");
        statusFilter.setOnAction(e -> { currentPage = 1; loadData(); });

        pageSizeBox.setItems(FXCollections.observableArrayList(10, 20, 50));
        pageSizeBox.setValue(10);
        pageSizeBox.setOnAction(e -> { currentPage = 1; loadData(); });

        searchField.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER) onSearch();
        });
    }

    private void setupTable() {
        colId.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().getId())));
        colName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getCameraName()));
        colCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getCameraCode()));
        colType.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getCameraTypeName()));
        colUrl.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUrl()));
        colResolution.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getResolution()));
        colGroup.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getGroupName() != null ? d.getValue().getGroupName() : "默认分组"));
        colLocation.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getLocation() != null ? d.getValue().getLocation() : "-"));

        // 状态列
        colStatus.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatusName()));
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setGraphic(null); setText(null); return; }
                Label badge = new Label(item);
                badge.setPadding(new Insets(2, 8, 2, 8));
                String style = switch (item) {
                    case "在线" -> "-fx-background-color:#003318;-fx-text-fill:#00ff88;";
                    case "异常" -> "-fx-background-color:#331a00;-fx-text-fill:#ffaa00;";
                    default -> "-fx-background-color:#1a1a2e;-fx-text-fill:#666688;";
                };
                badge.setStyle(style + "-fx-background-radius:10;-fx-font-size:11px;");
                setGraphic(badge); setText(null); setAlignment(Pos.CENTER);
            }
        });

        // 操作列
        colActions.setCellFactory(col -> new TableCell<>() {
            final Button editBtn = new Button("编辑");
            final Button testBtn = new Button("测试");
            final Button deleteBtn = new Button("删除");
            final HBox box = new HBox(5, editBtn, testBtn, deleteBtn);
            {
                box.setAlignment(Pos.CENTER);
                editBtn.getStyleClass().add("btn-primary");
                testBtn.getStyleClass().add("btn-default");
                deleteBtn.getStyleClass().add("btn-danger");
                editBtn.setOnAction(e -> onEditCamera(getTableView().getItems().get(getIndex())));
                testBtn.setOnAction(e -> onTestConnection(getTableView().getItems().get(getIndex())));
                deleteBtn.setOnAction(e -> onDeleteCamera(getTableView().getItems().get(getIndex())));
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });

        cameraTable.setItems(cameraList);
    }

    private void loadData() {
        try {
            Integer type = getTypeFilter();
            Integer status = getStatusFilter();
            IPage<MonCamera> page = cameraService.getCameraPage(
                    currentPage, pageSizeBox.getValue(),
                    searchField.getText(), null, status, type);

            cameraList.setAll(page.getRecords());
            totalPages = (int) Math.max(page.getPages(), 1);
            statsLabel.setText(String.format("共 %d 个摄像头", page.getTotal()));
            pageLabel.setText(String.format("第 %d 页 / 共 %d 页", currentPage, totalPages));
            prevBtn.setDisable(currentPage <= 1);
            nextBtn.setDisable(currentPage >= totalPages);
        } catch (Exception e) {
            log.error("加载摄像头列表失败", e);
        }
    }

    private Integer getTypeFilter() {
        return switch (typeFilter.getValue()) {
            case "USB摄像头" -> 0;
            case "RTSP" -> 1;
            case "HTTP" -> 2;
            case "ONVIF" -> 3;
            case "本地摄像头" -> 4;
            default -> null;
        };
    }

    private Integer getStatusFilter() {
        return switch (statusFilter.getValue()) {
            case "在线" -> 1; case "离线" -> 0; default -> null;
        };
    }

    @FXML private void onSearch() { currentPage = 1; loadData(); }
    @FXML private void onRefresh() { searchField.clear(); typeFilter.setValue("全部类型");
        statusFilter.setValue("全部状态"); currentPage = 1; loadData(); }
    @FXML private void onPrevPage() { if (currentPage > 1) { currentPage--; loadData(); } }
    @FXML private void onNextPage() { if (currentPage < totalPages) { currentPage++; loadData(); } }

    @FXML
    private void onAddCamera() {
        showCameraDialog(null);
    }

    private void onEditCamera(MonCamera camera) {
        showCameraDialog(camera);
    }

    private void onDeleteCamera(MonCamera camera) {
        boolean confirmed = FXUtils.confirm("删除摄像头", 
                String.format("确定要删除摄像头 '%s' 吗？", camera.getCameraName()));
        if (!confirmed) return;

        Result<Void> result = cameraService.deleteCamera(camera.getId());
        if (result.isSuccess()) {
            loadData();
            FXUtils.showInfo("删除成功");
        } else {
            FXUtils.showError(result.getMessage());
        }
    }

    private void onTestConnection(MonCamera camera) {
        FXUtils.showInfo("测试连接中...");

        new Thread(() -> {
            try {
                // 这里可以实现简单的连接测试
                boolean success = testCameraConnection(camera);
                Platform.runLater(() -> {
                    if (success) {
                        FXUtils.showInfo("连接成功");
                    } else {
                        FXUtils.showError("连接失败");
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> FXUtils.showError("测试失败: " + e.getMessage()));
            }
        }).start();
    }

    private boolean testCameraConnection(MonCamera camera) throws Exception {
        // 简单的连接测试
        if (camera.getCameraType() == 0) {
            // USB摄像头
            return true; // 暂时返回成功
        } else if (camera.getCameraType() == 4) {
            // 本地摄像头
            return true; // 暂时返回成功
        } else {
            // 网络摄像头
            try (Socket socket = new Socket()) {
                URI uri = new URI(camera.getUrl());
                socket.connect(new InetSocketAddress(uri.getHost(), uri.getPort()), 2000);
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }

    private void showCameraDialog(MonCamera camera) {
        Dialog<MonCamera> dialog = new Dialog<>();
        dialog.setTitle(camera == null ? "添加摄像头" : "编辑摄像头");
        dialog.setHeaderText(camera == null ? "请填写摄像头信息" : "修改摄像头信息");

        ButtonType confirmBtn = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(confirmBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(20, 40, 10, 20));

        TextField nameField = new TextField(camera != null ? camera.getCameraName() : "");
        nameField.setPromptText("摄像头名称");
        nameField.setPrefWidth(300);

        TextField codeField = new TextField(camera != null ? camera.getCameraCode() : "");
        codeField.setPromptText("摄像头编码");
        codeField.setPrefWidth(300);

        TextField urlField = new TextField(camera != null ? camera.getUrl() : "");
        urlField.setPromptText("连接地址");
        urlField.setPrefWidth(300);

        ComboBox<String> typeBox = new ComboBox<>();
        typeBox.setItems(FXCollections.observableArrayList(
                "本地摄像头", "USB摄像头", "RTSP", "HTTP", "ONVIF"));
        typeBox.setValue(camera != null ? camera.getCameraTypeName() : "本地摄像头");
        typeBox.setPrefWidth(300);

        TextField resolutionField = new TextField(camera != null ? camera.getResolution() : "1280x720");
        resolutionField.setPromptText("分辨率");
        resolutionField.setPrefWidth(300);

        TextField fpsField = new TextField(camera != null ? camera.getFps().toString() : "25");
        fpsField.setPromptText("帧率");
        fpsField.setPrefWidth(300);

        TextField locationField = new TextField(camera != null ? (camera.getLocation() != null ? camera.getLocation() : "") : "");
        locationField.setPromptText("安装位置");
        locationField.setPrefWidth(300);

        // 布局
        int row = 0;
        grid.add(new Label("名称:"), 0, row);
        grid.add(nameField, 1, row++);
        grid.add(new Label("编码:"), 0, row);
        grid.add(codeField, 1, row++);
        grid.add(new Label("地址:"), 0, row);
        grid.add(urlField, 1, row++);
        grid.add(new Label("类型:"), 0, row);
        grid.add(typeBox, 1, row++);
        grid.add(new Label("分辨率:"), 0, row);
        grid.add(resolutionField, 1, row++);
        grid.add(new Label("帧率:"), 0, row);
        grid.add(fpsField, 1, row++);
        grid.add(new Label("位置:"), 0, row);
        grid.add(locationField, 1, row);

        dialog.getDialogPane().setContent(grid);
        Platform.runLater(nameField::requestFocus);

        dialog.setResultConverter(buttonType -> {
            if (buttonType == confirmBtn) {
                MonCamera newCamera = camera != null ? camera : new MonCamera();
                newCamera.setCameraName(nameField.getText());
                newCamera.setCameraCode(codeField.getText());
                newCamera.setUrl(urlField.getText());
                newCamera.setCameraType(getTypeCode(typeBox.getValue()));
                newCamera.setResolution(resolutionField.getText());
                newCamera.setFps(Integer.parseInt(fpsField.getText()));
                newCamera.setLocation(locationField.getText());
                newCamera.setGroupId(1); // 默认分组
                return newCamera;
            }
            return null;
        });

        Optional<MonCamera> result = dialog.showAndWait();
        result.ifPresent(newCamera -> {
            Result<?> r;
            if (camera == null) {
                r = cameraService.addCamera(newCamera);
            } else {
                r = cameraService.updateCamera(newCamera);
            }
            if (r.isSuccess()) {
                loadData();
                FXUtils.showInfo(r.getMessage());
            } else {
                FXUtils.showError(r.getMessage());
            }
        });
    }

    private Integer getTypeCode(String typeName) {
        return switch (typeName) {
            case "USB摄像头" -> 0;
            case "RTSP" -> 1;
            case "HTTP" -> 2;
            case "ONVIF" -> 3;
            case "本地摄像头" -> 4;
            default -> 0;
        };
    }
}