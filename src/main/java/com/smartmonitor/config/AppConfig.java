package com.smartmonitor.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 应用配置属性类
 * 自动绑定 application.yml 中 app.* 的配置项
 */
@Data
@Component
@ConfigurationProperties(prefix = "app")
public class AppConfig {

    /** 数据根目录 */
    private String dataDir = "./data";

    /** 窗口配置 */
    private WindowConfig window = new WindowConfig();

    /** 视频配置 */
    private VideoConfig video = new VideoConfig();

    /** 录像配置 */
    private RecordingConfig recording = new RecordingConfig();

    /** 截图配置 */
    private SnapshotConfig snapshot = new SnapshotConfig();

    /** 告警配置 */
    private AlertConfig alert = new AlertConfig();

    /** 线程池配置 */
    private ThreadPoolProps threadPool = new ThreadPoolProps();

    // ==================== 内部配置类 ====================

    @Data
    public static class WindowConfig {
        private String title = "SmartMonitor - 智能视频监控系统";
        private double width = 1440;
        private double height = 900;
        private double minWidth = 1200;
        private double minHeight = 700;
        private boolean maximized = false;
    }

    @Data
    public static class VideoConfig {
        private int defaultWidth = 1280;
        private int defaultHeight = 720;
        private int defaultFps = 25;
        /** 重连间隔（毫秒） */
        private long reconnectInterval = 5000;
        /** 最大重连次数 */
        private int maxReconnectTimes = 10;
        /** 缓冲区大小 */
        private int bufferSize = 1048576;
    }

    @Data
    public static class RecordingConfig {
        private String saveDir = "./data/recordings";
        private String format = "mp4";
        /** 单个文件时长（秒） */
        private int segmentDuration = 3600;
        /** 自动清理天数 */
        private int autoCleanDays = 30;
    }

    @Data
    public static class SnapshotConfig {
        private String saveDir = "./data/snapshots";
        private String format = "jpg";
        private int quality = 90;
    }

    @Data
    public static class AlertConfig {
        private boolean enabled = true;
        private boolean soundEnabled = true;
        private boolean popupEnabled = true;
        private int defaultThreshold = 60;
    }

    @Data
    public static class ThreadPoolProps {
        private int coreSize = 8;
        private int maxSize = 32;
        private int queueCapacity = 100;
        private int keepAlive = 60;
    }
}
