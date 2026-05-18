package com.smartmonitor.controller;

import com.smartmonitor.common.Result;
import com.smartmonitor.common.SessionContext;
import com.smartmonitor.config.AppConfig;
import com.smartmonitor.config.SpringFXMLLoader;
import com.smartmonitor.entity.SysUser;
import com.smartmonitor.service.AuthService;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.net.URL;
import java.util.Objects;
import java.util.Properties;
import java.util.ResourceBundle;

/**
 * 登录界面控制器
 */
@Component
@Scope("prototype")
public class LoginController implements Initializable {

    private static final Logger log = LoggerFactory.getLogger(LoginController.class);

    // ---- FXML组件 ----
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private CheckBox rememberCheckBox;
    @FXML private Button loginButton;
    @FXML private Label errorLabel;

    // ---- Spring注入 ----
    @Autowired private AuthService authService;
    @Autowired private SessionContext sessionContext;
    @Autowired private SpringFXMLLoader fxmlLoader;
    @Autowired private AppConfig appConfig;

    /** 记住密码配置文件 */
    private static final String REMEMBER_FILE = "data/remember.properties";

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("登录界面初始化");

        // 加载记住的账号密码
        loadRemembered();

        // 回车登录
        passwordField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                onLogin();
            }
        });
        usernameField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                passwordField.requestFocus();
            }
        });

        // 清除错误提示
        usernameField.textProperty().addListener((obs, o, n) -> clearError());
        passwordField.textProperty().addListener((obs, o, n) -> clearError());

        // 自动聚焦
        Platform.runLater(() -> {
            if (usernameField.getText() != null && !usernameField.getText().isEmpty()) {
                passwordField.requestFocus();
            } else {
                usernameField.requestFocus();
            }
        });
    }

    /**
     * 登录按钮事件
     */
    @FXML
    private void onLogin() {
        String username = usernameField.getText();
        String password = passwordField.getText();

        // 简单前端校验
        if (username == null || username.trim().isEmpty()) {
            showError("请输入用户名");
            usernameField.requestFocus();
            return;
        }
        if (password == null || password.trim().isEmpty()) {
            showError("请输入密码");
            passwordField.requestFocus();
            return;
        }

        // 禁用按钮防止重复点击
        loginButton.setDisable(true);
        loginButton.setText("登录中...");
        clearError();

        // 异步执行登录（避免阻塞UI线程）
        Thread loginThread = new Thread(() -> {
            try {
                Result<SysUser> result = authService.login(username.trim(), password);

                Platform.runLater(() -> {
                    if (result.isSuccess()) {
                        // 处理记住密码
                        handleRemember(username.trim(), password);
                        // 切换到主界面
                        navigateToMain();
                    } else {
                        showError(result.getMessage());
                        loginButton.setDisable(false);
                        loginButton.setText("登  录");
                        passwordField.requestFocus();
                        passwordField.selectAll();
                    }
                });

            } catch (Exception e) {
                log.error("登录异常", e);
                Platform.runLater(() -> {
                    showError("系统异常: " + e.getMessage());
                    loginButton.setDisable(false);
                    loginButton.setText("登  录");
                });
            }
        });
        loginThread.setDaemon(true);
        loginThread.setName("login-thread");
        loginThread.start();
    }

    /**
     * 切换到主界面
     */
    private void navigateToMain() {
        try {
            Stage stage = (Stage) loginButton.getScene().getWindow();

            Parent mainRoot = fxmlLoader.load("/fxml/main.fxml");
            Scene mainScene = new Scene(mainRoot,
                    appConfig.getWindow().getWidth(),
                    appConfig.getWindow().getHeight());

            // 加载CSS主题
            String cssPath = Objects.requireNonNull(
                    getClass().getResource("/css/dark-tech.css")).toExternalForm();
            mainScene.getStylesheets().add(cssPath);

            // 窗口配置
            stage.setTitle(appConfig.getWindow().getTitle());
            stage.setMinWidth(appConfig.getWindow().getMinWidth());
            stage.setMinHeight(appConfig.getWindow().getMinHeight());
            stage.setScene(mainScene);
            stage.setMaximized(appConfig.getWindow().isMaximized());

            // 居中显示
            stage.centerOnScreen();

            log.info("已切换到主界面");

        } catch (Exception e) {
            log.error("切换主界面失败", e);
            showError("无法加载主界面: " + e.getMessage());
            loginButton.setDisable(false);
            loginButton.setText("登  录");
        }
    }

    /**
     * 显示错误信息
     */
    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);

        // 添加抖动动画效果
        javafx.animation.TranslateTransition shake =
                new javafx.animation.TranslateTransition(
                        javafx.util.Duration.millis(50), errorLabel);
        shake.setCycleCount(6);
        shake.setAutoReverse(true);
        shake.setFromX(0);
        shake.setToX(8);
        shake.play();
    }

    /**
     * 清除错误
     */
    private void clearError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
    }

    /**
     * 加载记住的账号密码
     */
    private void loadRemembered() {
        try {
            File file = new File(REMEMBER_FILE);
            if (file.exists()) {
                Properties props = new Properties();
                try (FileReader reader = new FileReader(file)) {
                    props.load(reader);
                }

                String savedUser = props.getProperty("username", "");
                String savedPass = props.getProperty("password", "");
                boolean remember = "true".equals(props.getProperty("remember", "false"));

                if (remember && !savedUser.isEmpty()) {
                    usernameField.setText(savedUser);
                    // 简单反编码（仅防止明文显示，非安全加密）
                    if (!savedPass.isEmpty()) {
                        passwordField.setText(decodeSimple(savedPass));
                    }
                    rememberCheckBox.setSelected(true);
                }
            }
        } catch (Exception e) {
            log.warn("加载记住密码失败: {}", e.getMessage());
        }
    }

    /**
     * 处理记住密码
     */
    private void handleRemember(String username, String password) {
        try {
            File file = new File(REMEMBER_FILE);
            file.getParentFile().mkdirs();

            Properties props = new Properties();

            if (rememberCheckBox.isSelected()) {
                props.setProperty("username", username);
                props.setProperty("password", encodeSimple(password));
                props.setProperty("remember", "true");
            } else {
                props.setProperty("username", "");
                props.setProperty("password", "");
                props.setProperty("remember", "false");
            }

            try (FileWriter writer = new FileWriter(file)) {
                props.store(writer, "SmartMonitor Remember Me");
            }

        } catch (IOException e) {
            log.warn("保存记住密码失败: {}", e.getMessage());
        }
    }

    /**
     * 简单编码（Base64，仅防止明文）
     */
    private String encodeSimple(String text) {
        return java.util.Base64.getEncoder().encodeToString(text.getBytes());
    }

    /**
     * 简单解码
     */
    private String decodeSimple(String encoded) {
        try {
            return new String(java.util.Base64.getDecoder().decode(encoded));
        } catch (Exception e) {
            return "";
        }
    }
}
