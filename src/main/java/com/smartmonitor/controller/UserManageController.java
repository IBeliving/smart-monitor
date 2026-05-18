package com.smartmonitor.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.smartmonitor.common.Constants;
import com.smartmonitor.common.Result;
import com.smartmonitor.common.SessionContext;
import com.smartmonitor.common.exception.GlobalExceptionHandler;
import com.smartmonitor.entity.SysPermission;
import com.smartmonitor.entity.SysRole;
import com.smartmonitor.entity.SysUser;
import com.smartmonitor.service.AuthService;
import com.smartmonitor.service.PermissionService;
import com.smartmonitor.service.UserService;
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
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.net.URL;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;

/**
 * 用户管理控制器
 */
@Component
@Scope("prototype")
public class UserManageController implements Initializable {

    private static final Logger log = LoggerFactory.getLogger(UserManageController.class);

    // ---- FXML组件 ----
    @FXML private TableView<SysUser> userTable;
    @FXML private TableColumn<SysUser, String> colId;
    @FXML private TableColumn<SysUser, String> colUsername;
    @FXML private TableColumn<SysUser, String> colNickname;
    @FXML private TableColumn<SysUser, String> colRole;
    @FXML private TableColumn<SysUser, String> colStatus;
    @FXML private TableColumn<SysUser, String> colPhone;
    @FXML private TableColumn<SysUser, String> colEmail;
    @FXML private TableColumn<SysUser, String> colLoginCount;
    @FXML private TableColumn<SysUser, String> colLastLogin;
    @FXML private TableColumn<SysUser, String> colCreatedAt;
    @FXML private TableColumn<SysUser, Void> colActions;

    @FXML private TextField searchField;
    @FXML private ComboBox<String> statusFilter;
    @FXML private ComboBox<Integer> pageSizeBox;
    @FXML private Label totalCountLabel;
    @FXML private Label pageInfoLabel;
    @FXML private Button prevPageBtn;
    @FXML private Button nextPageBtn;
    @FXML private Button addUserBtn;

    // ---- Spring注入 ----
    @Autowired private UserService userService;
    @Autowired private AuthService authService;
    @Autowired private PermissionService permissionService;
    @Autowired private SessionContext sessionContext;
    @Autowired private GlobalExceptionHandler exceptionHandler;

    // ---- 数据 ----
    private final ObservableList<SysUser> userList = FXCollections.observableArrayList();
    private List<SysRole> allRoles;
    private int currentPage = 1;
    private int totalPages = 1;
    private long totalRecords = 0;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("用户管理界面初始化");

        setupStatusFilter();
        setupPageSizeBox();
        setupTableColumns();
        setupPermissions();
        loadRoles();
        loadData();

        // 搜索框回车触发搜索
        searchField.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER) {
                onSearch();
            }
        });
    }

    /**
     * 初始化状态筛选
     */
    private void setupStatusFilter() {
        statusFilter.setItems(FXCollections.observableArrayList(
                "全部状态", "启用", "禁用"));
        statusFilter.setValue("全部状态");
        statusFilter.setOnAction(e -> {
            currentPage = 1;
            loadData();
        });
    }

    /**
     * 初始化分页大小
     */
    private void setupPageSizeBox() {
        pageSizeBox.setItems(FXCollections.observableArrayList(10, 20, 50));
        pageSizeBox.setValue(10);
        pageSizeBox.setOnAction(e -> {
            currentPage = 1;
            loadData();
        });
    }

    /**
     * 配置表格列
     */
    private void setupTableColumns() {
        colId.setCellValueFactory(data ->
                new SimpleStringProperty(String.valueOf(data.getValue().getId())));

        colUsername.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getUsername()));

        colNickname.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getNickname()));

        colRole.setCellValueFactory(data -> {
            String roleName = data.getValue().getRoleName();
            return new SimpleStringProperty(roleName != null ? roleName : "-");
        });
        // 角色列着色
        colRole.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    switch (item) {
                        case "管理员" -> setStyle("-fx-text-fill: #ff6b6b; -fx-font-weight: bold;");
                        case "操作员" -> setStyle("-fx-text-fill: #51cf66; -fx-font-weight: bold;");
                        case "观察员" -> setStyle("-fx-text-fill: #74c0fc;");
                        default -> setStyle("-fx-text-fill: #aabbcc;");
                    }
                }
            }
        });

        colStatus.setCellValueFactory(data -> {
            Integer status = data.getValue().getStatus();
            return new SimpleStringProperty(status != null && status == 1 ? "启用" : "禁用");
        });
        // 状态列着色
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    if ("启用".equals(item)) {
                        setStyle("-fx-text-fill: #51cf66; -fx-font-weight: bold;");
                    } else {
                        setStyle("-fx-text-fill: #ff6b6b;");
                    }
                }
            }
        });

        colPhone.setCellValueFactory(data -> {
            String phone = data.getValue().getPhone();
            return new SimpleStringProperty(phone != null && !phone.isEmpty() ? phone : "-");
        });

        colEmail.setCellValueFactory(data -> {
            String email = data.getValue().getEmail();
            return new SimpleStringProperty(email != null && !email.isEmpty() ? email : "-");
        });

        colLoginCount.setCellValueFactory(data -> {
            Integer count = data.getValue().getLoginCount();
            return new SimpleStringProperty(count != null ? String.valueOf(count) : "0");
        });

        colLastLogin.setCellValueFactory(data -> {
            String time = data.getValue().getLastLoginAt();
            return new SimpleStringProperty(time != null ? time : "-");
        });

        colCreatedAt.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getCreatedAt()));

        // 操作列
        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button editBtn = new Button("编辑");
            private final Button resetBtn = new Button("重置密码");
            private final Button toggleBtn = new Button("");
            private final Button deleteBtn = new Button("删除");

            {
                editBtn.getStyleClass().add("btn-primary");
                editBtn.setPrefHeight(24);
                editBtn.setPrefWidth(60);

                resetBtn.getStyleClass().add("btn-default");
                resetBtn.setPrefHeight(24);
                resetBtn.setPrefWidth(80);

                toggleBtn.getStyleClass().add("btn-success");
                toggleBtn.setPrefHeight(24);
                toggleBtn.setPrefWidth(60);

                deleteBtn.getStyleClass().add("btn-danger");
                deleteBtn.setPrefHeight(24);
                deleteBtn.setPrefWidth(60);

                HBox hbox = new HBox(8);
                hbox.setAlignment(Pos.CENTER);
                hbox.getChildren().addAll(editBtn, resetBtn, toggleBtn, deleteBtn);

                setGraphic(hbox);
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    SysUser user = getTableView().getItems().get(getIndex());

                    // 更新按钮状态
                    updateToggleButton(user);

                    // 按钮事件
                    editBtn.setOnAction(e -> onEditUser(user));
                    resetBtn.setOnAction(e -> onResetPassword(user));
                    toggleBtn.setOnAction(e -> onToggleStatus(user));
                    deleteBtn.setOnAction(e -> onDeleteUser(user));

                    setGraphic(getGraphic());
                }
            }

            private void updateToggleButton(SysUser user) {
                if (user.getStatus() != null && user.getStatus() == 1) {
                    toggleBtn.setText("禁用");
                    toggleBtn.getStyleClass().remove("btn-success");
                    toggleBtn.getStyleClass().add("btn-danger");
                } else {
                    toggleBtn.setText("启用");
                    toggleBtn.getStyleClass().remove("btn-danger");
                    toggleBtn.getStyleClass().add("btn-success");
                }

                // 不允许操作当前登录用户
                boolean isCurrentUser = user.getId().equals(sessionContext.getCurrentUserId());
                toggleBtn.setDisable(isCurrentUser);
                deleteBtn.setDisable(isCurrentUser);
                resetBtn.setDisable(isCurrentUser);

                // 不允许编辑管理员角色
                if (Constants.ROLE_ADMIN.equals(user.getRoleCode())) {
                    editBtn.setDisable(!sessionContext.isAdmin());
                }
            }
        });

        userTable.setItems(userList);
    }

    /**
     * 设置权限
     */
    private void setupPermissions() {
        if (!sessionContext.isAdmin()) {
            addUserBtn.setDisable(true);
        }
    }

    /**
     * 加载角色列表
     */
    private void loadRoles() {
        allRoles = userService.getAllRoles();
    }

    /**
     * 加载数据
     */
    private void loadData() {
        String keyword = searchField.getText();
        Integer status = getStatusFilterValue();
        int pageSize = pageSizeBox.getValue();

        Thread loadThread = new Thread(() -> {
            try {
                IPage<SysUser> page = userService.getUserPage(currentPage, pageSize, keyword, status);
                totalRecords = page.getTotal();
                totalPages = (int) Math.ceil(totalRecords / (double) pageSize);

                Platform.runLater(() -> {
                    userList.clear();
                    userList.addAll(page.getRecords());
                    updatePaginationInfo();
                    totalCountLabel.setText("共 " + totalRecords + " 个用户");
                });
            } catch (Exception e) {
                log.error("加载用户列表失败", e);
                Platform.runLater(() -> {
                    exceptionHandler.showInfo("加载失败: " + e.getMessage());
                });
            }
        });
        loadThread.setDaemon(true);
        loadThread.start();
    }

    /**
     * 获取状态筛选值
     */
    private Integer getStatusFilterValue() {
        String value = statusFilter.getValue();
        if ("启用".equals(value)) return 1;
        if ("禁用".equals(value)) return 0;
        return null;
    }

    /**
     * 更新分页信息
     */
    private void updatePaginationInfo() {
        pageInfoLabel.setText("第 " + currentPage + " 页 / 共 " + totalPages + " 页");
        prevPageBtn.setDisable(currentPage <= 1);
        nextPageBtn.setDisable(currentPage >= totalPages);
    }

    /**
     * 搜索
     */
    @FXML
    private void onSearch() {
        currentPage = 1;
        loadData();
    }

    /**
     * 刷新
     */
    @FXML
    private void onRefresh() {
        currentPage = 1;
        loadData();
    }

    /**
     * 上一页
     */
    @FXML
    private void onPrevPage() {
        if (currentPage > 1) {
            currentPage--;
            loadData();
        }
    }

    /**
     * 下一页
     */
    @FXML
    private void onNextPage() {
        if (currentPage < totalPages) {
            currentPage++;
            loadData();
        }
    }

    /**
     * 添加用户
     */
    @FXML
    private void onAddUser() {
        // 这里应该打开添加用户的对话框
        // 为了简化，这里只显示提示
        exceptionHandler.showInfo("添加用户功能待实现");
    }

    /**
     * 编辑用户
     */
    private void onEditUser(SysUser user) {
        exceptionHandler.showInfo("编辑用户功能待实现");
    }

    /**
     * 重置密码
     */
    private void onResetPassword(SysUser user) {
        exceptionHandler.showInfo("重置密码功能待实现");
    }

    /**
     * 切换用户状态
     */
    private void onToggleStatus(SysUser user) {
        exceptionHandler.showConfirm("确定要" + (user.getStatus() == 1 ? "禁用" : "启用") + "用户 " + user.getUsername() + " 吗？", () -> {
            Result<Void> result = userService.toggleUserStatus(user.getId());
            if (result.isSuccess()) {
                loadData();
                exceptionHandler.showInfo(result.getMessage());
            } else {
                exceptionHandler.showInfo("操作失败: " + result.getMessage());
            }
        });
    }

    /**
     * 删除用户
     */
    private void onDeleteUser(SysUser user) {
        exceptionHandler.showConfirm("确定要删除用户 " + user.getUsername() + " 吗？", () -> {
            Result<Void> result = userService.deleteUser(user.getId());
            if (result.isSuccess()) {
                loadData();
                exceptionHandler.showInfo(result.getMessage());
            } else {
                exceptionHandler.showInfo("删除失败: " + result.getMessage());
            }
        });
    }

    /**
     * 分配权限
     */
    private void onAssignPermissions(SysRole role) {
        if (Constants.ROLE_ADMIN.equals(role.getRoleCode())) {
            exceptionHandler.showInfo("管理员角色拥有所有权限，无需分配");
            return;
        }

        // 打开权限分配对话框
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("分配权限 - " + role.getRoleName());
        dialog.setHeaderText("为角色分配权限");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        // 获取所有权限（按模块分组）
        java.util.Map<String, java.util.List<SysPermission>> permissionsByModule = permissionService.getAllPermissionsGrouped();
        // 获取角色当前拥有的权限
        java.util.Set<String> rolePerms = permissionService.getRolePermCodes(role.getId());

        // 构建权限选择界面
        VBox vbox = new VBox(10);
        vbox.setPadding(new Insets(20));
        vbox.setPrefWidth(600);
        vbox.setPrefHeight(500);

        ScrollPane scrollPane = new ScrollPane();
        scrollPane.setContent(vbox);
        scrollPane.setFitToWidth(true);
        scrollPane.setPrefHeight(450);

        // 按模块显示权限
        for (java.util.Map.Entry<String, java.util.List<SysPermission>> entry : permissionsByModule.entrySet()) {
            String module = entry.getKey();
            java.util.List<SysPermission> perms = entry.getValue();

            Label moduleLabel = new Label(module);
            moduleLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #495057;");
            vbox.getChildren().add(moduleLabel);

            GridPane grid = new GridPane();
            grid.setHgap(15);
            grid.setVgap(8);
            grid.setPadding(new Insets(5, 0, 15, 15));

            int row = 0;
            int col = 0;
            for (SysPermission perm : perms) {
                CheckBox checkBox = new CheckBox(perm.getPermName());
                checkBox.setUserData(perm.getPermCode());
                checkBox.setSelected(rolePerms.contains(perm.getPermCode()));
                grid.add(checkBox, col, row);

                col++;
                if (col >= 3) {
                    col = 0;
                    row++;
                }
            }

            vbox.getChildren().add(grid);
        }

        dialog.getDialogPane().setContent(scrollPane);

        // 处理确定按钮
        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setOnAction(e -> {
            // 收集选中的权限
            java.util.Set<String> selectedPerms = new java.util.HashSet<>();
            collectSelectedPermissions(vbox, selectedPerms);

            // 分配权限
            Result<Void> result = permissionService.assignRolePermissions(role.getId(), selectedPerms);
            if (result.isSuccess()) {
                exceptionHandler.showInfo(result.getMessage());
            } else {
                exceptionHandler.showInfo("分配失败: " + result.getMessage());
            }

            dialog.close();
        });

        dialog.showAndWait();
    }

    /**
     * 收集选中的权限
     */
    private void collectSelectedPermissions(Parent parent, java.util.Set<String> selectedPerms) {
        if (parent instanceof CheckBox checkBox) {
            if (checkBox.isSelected()) {
                Object permCode = checkBox.getUserData();
                if (permCode != null) {
                    selectedPerms.add(permCode.toString());
                }
            }
        }

        for (javafx.scene.Node child : parent.getChildrenUnmodifiable()) {
            if (child instanceof Parent) {
                collectSelectedPermissions((Parent) child, selectedPerms);
            }
        }
    }

    /**
     * 打开权限管理面板
     */
    @FXML
    private void onManagePermissions() {
        // 这里应该打开权限管理面板
        // 为了简化，这里只显示角色列表供选择
        List<SysRole> roles = permissionService.getAllRoles();
        ObservableList<SysRole> roleList = FXCollections.observableArrayList(roles);

        ChoiceDialog<SysRole> dialog = new ChoiceDialog<>(null, roleList);
        dialog.setTitle("权限管理");
        dialog.setHeaderText("选择要管理权限的角色");
        dialog.setContentText("请选择一个角色：");

        Optional<SysRole> result = dialog.showAndWait();
        result.ifPresent(this::onAssignPermissions);
    }
}
