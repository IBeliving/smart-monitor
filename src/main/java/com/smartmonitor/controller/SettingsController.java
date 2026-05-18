package com.smartmonitor.controller;

import com.smartmonitor.common.Result;
import com.smartmonitor.service.SystemConfigService;
import com.smartmonitor.util.FXUtils;
import com.smartmonitor.util.WatermarkPreviewDialog;
import com.smartmonitor.util.WatermarkRenderer;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.io.File;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.ResourceBundle;

@Component
@Scope("prototype")
public class SettingsController implements Initializable {

    private static final Logger log = LoggerFactory.getLogger(SettingsController.class);

    // 视频设置
    @FXML private TextField fpsField;
    @FXML private ComboBox<String> resolutionBox;
    @FXML private TextField cacheSizeField;
    @FXML private ComboBox<String> defaultLayoutBox;
    @FXML private CheckBox showCameraNameCheck;
    @FXML private CheckBox showTimestampCheck;

    // 告警设置
    @FXML private Slider motionSensitivitySlider;
    @FXML private Label motionSensitivityLabel;
    @FXML private TextField signalTimeoutField;
    @FXML private CheckBox soundAlertCheck;
    @FXML private CheckBox popupAlertCheck;

    // 存储设置
    @FXML private TextField recordingPathField;
    @FXML private TextField recordingDaysField;
    @FXML private TextField maxStorageField;
    @FXML private TextField snapshotPathField;

    // 系统设置
    @FXML private ComboBox<String> languageBox;
    @FXML private CheckBox autoLoginCheck;
    @FXML private CheckBox minimizeToTrayCheck;
    @FXML private ComboBox<String> logLevelBox;
    @FXML private TextField logDaysField;

    // 水印设置
    @FXML private CheckBox watermarkEnabledCheck;
    @FXML private TextArea watermarkTextField;
    @FXML private Slider watermarkOpacitySlider;
    @FXML private Label watermarkOpacityLabel;
    @FXML private Slider watermarkFontSizeSlider;
    @FXML private Label watermarkFontSizeLabel;
    @FXML private ColorPicker watermarkColorPicker;
    @FXML private Slider watermarkRotationSlider;
    @FXML private Label watermarkRotationLabel;
    @FXML private Slider watermarkDensitySlider;
    @FXML private Label watermarkDensityLabel;
    @FXML private ComboBox<String> watermarkPositionBox;
    @FXML private VBox watermarkSettingsBox;
    @FXML private Button previewWatermarkButton;

    @Autowired private SystemConfigService configService;
    @Autowired private WatermarkRenderer watermarkRenderer;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setupComponents();
        loadConfig();
    }

    private void setupComponents() {
        // 分辨率选项
        resolutionBox.setItems(FXCollections.observableArrayList(
                "1280x720", "1920x1080", "2560x1440", "3840x2160"));

        // 默认布局选项
        defaultLayoutBox.setItems(FXCollections.observableArrayList(
                "1x1", "2x2", "3x3", "4x4"));

        // 语言选项
        languageBox.setItems(FXCollections.observableArrayList(
                "简体中文", "English"));

        // 日志级别选项
        logLevelBox.setItems(FXCollections.observableArrayList(
                "DEBUG", "INFO", "WARN", "ERROR"));

        // 灵敏度滑块
        motionSensitivitySlider.setMin(0);
        motionSensitivitySlider.setMax(100);
        motionSensitivitySlider.setValue(50);
        motionSensitivitySlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            motionSensitivityLabel.setText((int) newVal.doubleValue() + "%");
        });

        // 水印设置组件
        setupWatermarkComponents();
    }

    private void setupWatermarkComponents() {
        // 水印位置选项
        watermarkPositionBox.setItems(FXCollections.observableArrayList(
                "全屏平铺", "中心", "左上角", "右上角", "左下角", "右下角"));

        // 水印透明度滑块
        watermarkOpacitySlider.setMin(0);
        watermarkOpacitySlider.setMax(100);
        watermarkOpacitySlider.setValue(15);
        watermarkOpacitySlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            watermarkOpacityLabel.setText((int) newVal.doubleValue() + "%");
        });

        // 水印字体大小滑块
        watermarkFontSizeSlider.setMin(12);
        watermarkFontSizeSlider.setMax(48);
        watermarkFontSizeSlider.setValue(20);
        watermarkFontSizeSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            watermarkFontSizeLabel.setText((int) newVal.doubleValue() + "px");
        });

        // 水印旋转角度滑块
        watermarkRotationSlider.setMin(-90);
        watermarkRotationSlider.setMax(90);
        watermarkRotationSlider.setValue(-30);
        watermarkRotationSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            watermarkRotationLabel.setText((int) newVal.doubleValue() + "°");
        });

        // 水印密度滑块
        watermarkDensitySlider.setMin(1);
        watermarkDensitySlider.setMax(5);
        watermarkDensitySlider.setValue(3);
        watermarkDensitySlider.setBlockIncrement(1);
        watermarkDensitySlider.setMajorTickUnit(1);
        watermarkDensitySlider.setMinorTickCount(0);
        watermarkDensitySlider.setSnapToTicks(true);
        watermarkDensitySlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            String densityText = switch ((int) newVal.doubleValue()) {
                case 1 -> "稀疏";
                case 2 -> "较稀疏";
                case 3 -> "适中";
                case 4 -> "较密集";
                case 5 -> "密集";
                default -> "适中";
            };
            watermarkDensityLabel.setText(densityText);
        });

        // 水印开关监听
        watermarkEnabledCheck.selectedProperty().addListener((obs, oldVal, newVal) -> {
            watermarkSettingsBox.setDisable(!newVal);
        });
    }

    private void loadConfig() {
        // 视频设置
        fpsField.setText(configService.getConfig("video.fps", "25"));
        resolutionBox.setValue(configService.getConfig("video.resolution", "1280x720"));
        cacheSizeField.setText(configService.getConfig("video.cache.size", "100"));
        defaultLayoutBox.setValue(configService.getConfig("video.layout.default", "1x1"));
        showCameraNameCheck.setSelected(configService.getBoolConfig("video.show.camera.name", true));
        showTimestampCheck.setSelected(configService.getBoolConfig("video.show.timestamp", true));

        // 告警设置
        motionSensitivitySlider.setValue(configService.getIntConfig("alert.motion.sensitivity", 50));
        signalTimeoutField.setText(configService.getConfig("alert.signal.timeout", "30"));
        soundAlertCheck.setSelected(configService.getBoolConfig("alert.sound.enabled", true));
        popupAlertCheck.setSelected(configService.getBoolConfig("alert.popup.enabled", true));

        // 存储设置
        recordingPathField.setText(configService.getConfig("storage.recording.path", "./recordings"));
        recordingDaysField.setText(configService.getConfig("storage.recording.days", "30"));
        maxStorageField.setText(configService.getConfig("storage.max.size", "500"));
        snapshotPathField.setText(configService.getConfig("storage.snapshot.path", "./snapshots"));

        // 系统设置
        languageBox.setValue(configService.getConfig("system.language", "简体中文"));
        autoLoginCheck.setSelected(configService.getBoolConfig("system.auto.login", false));
        minimizeToTrayCheck.setSelected(configService.getBoolConfig("system.minimize.to.tray", true));
        logLevelBox.setValue(configService.getConfig("system.log.level", "INFO"));
        logDaysField.setText(configService.getConfig("system.log.days", "7"));

        // 水印设置
        loadWatermarkConfig();
    }

    private void loadWatermarkConfig() {
        boolean enabled = configService.getBoolConfig("watermark.enabled", false);
        watermarkEnabledCheck.setSelected(enabled);
        watermarkSettingsBox.setDisable(!enabled);

        watermarkTextField.setText(configService.getConfig("watermark.text",
                "智能监控系统\n机密资料 请勿外传\nConfidential"));
        watermarkOpacitySlider.setValue(configService.getIntConfig("watermark.opacity", 15));
        watermarkFontSizeSlider.setValue(configService.getIntConfig("watermark.font.size", 20));
        watermarkRotationSlider.setValue(configService.getIntConfig("watermark.rotation", -30));
        watermarkDensitySlider.setValue(configService.getIntConfig("watermark.density", 3));
        watermarkPositionBox.setValue(configService.getConfig("watermark.position", "全屏平铺"));

        // 加载水印颜色
        String colorHex = configService.getConfig("watermark.color", "#808080");
        try {
            watermarkColorPicker.setValue(Color.web(colorHex));
        } catch (Exception e) {
            watermarkColorPicker.setValue(Color.GRAY);
        }
    }

    @FXML
    private void onSave() {
        Map<String, String> configs = new HashMap<>();

        // 视频设置
        configs.put("video.fps", fpsField.getText());
        configs.put("video.resolution", resolutionBox.getValue());
        configs.put("video.cache.size", cacheSizeField.getText());
        configs.put("video.layout.default", defaultLayoutBox.getValue());
        configs.put("video.show.camera.name", String.valueOf(showCameraNameCheck.isSelected()));
        configs.put("video.show.timestamp", String.valueOf(showTimestampCheck.isSelected()));

        // 告警设置
        configs.put("alert.motion.sensitivity", String.valueOf((int) motionSensitivitySlider.getValue()));
        configs.put("alert.signal.timeout", signalTimeoutField.getText());
        configs.put("alert.sound.enabled", String.valueOf(soundAlertCheck.isSelected()));
        configs.put("alert.popup.enabled", String.valueOf(popupAlertCheck.isSelected()));

        // 存储设置
        configs.put("storage.recording.path", recordingPathField.getText());
        configs.put("storage.recording.days", recordingDaysField.getText());
        configs.put("storage.max.size", maxStorageField.getText());
        configs.put("storage.snapshot.path", snapshotPathField.getText());

        // 系统设置
        configs.put("system.language", languageBox.getValue());
        configs.put("system.auto.login", String.valueOf(autoLoginCheck.isSelected()));
        configs.put("system.minimize.to.tray", String.valueOf(minimizeToTrayCheck.isSelected()));
        configs.put("system.log.level", logLevelBox.getValue());
        configs.put("system.log.days", logDaysField.getText());

        // 水印设置
        saveWatermarkConfig(configs);

        Result<String> result = configService.batchUpdateConfig(configs);
        if (result.isSuccess()) {
            FXUtils.showInfo("配置保存成功");
            log.info("系统配置已更新");
        } else {
            FXUtils.showError("配置保存失败: " + result.getMessage());
        }
    }

    private void saveWatermarkConfig(Map<String, String> configs) {
        configs.put("watermark.enabled", String.valueOf(watermarkEnabledCheck.isSelected()));
        configs.put("watermark.text", watermarkTextField.getText());
        configs.put("watermark.opacity", String.valueOf((int) watermarkOpacitySlider.getValue()));
        configs.put("watermark.font.size", String.valueOf((int) watermarkFontSizeSlider.getValue()));
        configs.put("watermark.rotation", String.valueOf((int) watermarkRotationSlider.getValue()));
        configs.put("watermark.density", String.valueOf((int) watermarkDensitySlider.getValue()));
        configs.put("watermark.position", watermarkPositionBox.getValue());

        // 保存颜色为十六进制
        Color color = watermarkColorPicker.getValue();
        String colorHex = String.format("#%02X%02X%02X",
                (int) (color.getRed() * 255),
                (int) (color.getGreen() * 255),
                (int) (color.getBlue() * 255));
        configs.put("watermark.color", colorHex);
    }

    @FXML
    private void onRefresh() {
        configService.refreshCache();
        loadConfig();
        FXUtils.showInfo("配置已刷新");
    }

    @FXML
    private void onBrowseRecordingPath() {
        File directory = FXUtils.selectDirectory("选择录像保存路径");
        if (directory != null) {
            recordingPathField.setText(directory.getAbsolutePath());
        }
    }

    @FXML
    private void onBrowseSnapshotPath() {
        File directory = FXUtils.selectDirectory("选择截图保存路径");
        if (directory != null) {
            snapshotPathField.setText(directory.getAbsolutePath());
        }
    }

    /**
     * 预览水印效果
     */
    @FXML
    private void onPreviewWatermark() {
        try {
            // 验证输入
            if (watermarkTextField.getText() == null || watermarkTextField.getText().trim().isEmpty()) {
                FXUtils.showError("请输入水印文字");
                return;
            }

            // 创建水印配置
            WatermarkRenderer.WatermarkConfig config = new WatermarkRenderer.WatermarkConfig();
            config.setEnabled(true);
            config.setText(watermarkTextField.getText());
            config.setColor(watermarkColorPicker.getValue());
            config.setOpacity((int) watermarkOpacitySlider.getValue());
            config.setFontSize((int) watermarkFontSizeSlider.getValue());
            config.setRotation(watermarkRotationSlider.getValue());
            config.setDensity((int) watermarkDensitySlider.getValue());
            config.setPosition(watermarkPositionBox.getValue());

            // 显示预览
            WatermarkPreviewDialog.show(config, watermarkRenderer);

        } catch (Exception e) {
            log.error("预览水印失败", e);
            FXUtils.showError("预览失败: " + e.getMessage());
        }
    }

    /**
     * 重置水印设置
     */
    @FXML
    private void onResetWatermark() {
        watermarkTextField.setText("智能监控系统\n机密资料 请勿外传\nConfidential");
        watermarkOpacitySlider.setValue(15);
        watermarkFontSizeSlider.setValue(20);
        watermarkRotationSlider.setValue(-30);
        watermarkDensitySlider.setValue(3);
        watermarkColorPicker.setValue(Color.GRAY);
        watermarkPositionBox.setValue("全屏平铺");
        FXUtils.showInfo("已恢复默认水印设置");
    }
}