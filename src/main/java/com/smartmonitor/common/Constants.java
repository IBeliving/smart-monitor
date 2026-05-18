package com.smartmonitor.common;

/**
 * 全局常量
 */
public final class Constants {

    private Constants() {}

    // ==================== 系统常量 ====================
    public static final String APP_NAME = "SmartMonitor";
    public static final String APP_VERSION = "1.0.0";

    // ==================== 角色常量 ====================
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_OPERATOR = "OPERATOR";
    public static final String ROLE_VIEWER = "VIEWER";

    // ==================== 默认管理员 ====================
    public static final String DEFAULT_ADMIN_USERNAME = "admin";
    public static final String DEFAULT_ADMIN_PASSWORD = "admin123";

    // ==================== 摄像头类型 ====================
    public static final int CAMERA_TYPE_USB = 0;
    public static final int CAMERA_TYPE_RTSP = 1;
    public static final int CAMERA_TYPE_HTTP = 2;
    public static final int CAMERA_TYPE_ONVIF = 3;

    // ==================== 摄像头状态 ====================
    public static final int CAMERA_STATUS_OFFLINE = 0;
    public static final int CAMERA_STATUS_ONLINE = 1;
    public static final int CAMERA_STATUS_ERROR = 2;

    // ==================== 告警级别 ====================
    public static final int ALERT_LEVEL_INFO = 1;
    public static final int ALERT_LEVEL_WARNING = 2;
    public static final int ALERT_LEVEL_DANGER = 3;
    public static final int ALERT_LEVEL_CRITICAL = 4;

    // ==================== 日志类型 ====================
    public static final String LOG_TYPE_LOGIN = "LOGIN";
    public static final String LOG_TYPE_LOGOUT = "LOGOUT";
    public static final String LOG_TYPE_CAMERA = "CAMERA";
    public static final String LOG_TYPE_ALERT = "ALERT";
    public static final String LOG_TYPE_RECORDING = "RECORDING";
    public static final String LOG_TYPE_USER = "USER";
    public static final String LOG_TYPE_SYSTEM = "SYSTEM";

    // ==================== 视频宫格模式 ====================
    public static final int GRID_MODE_1 = 1;
    public static final int GRID_MODE_4 = 4;
    public static final int GRID_MODE_9 = 9;
    public static final int GRID_MODE_16 = 16;

    // ==================== 时间格式 ====================
    public static final String DATETIME_PATTERN = "yyyy-MM-dd HH:mm:ss";
    public static final String DATE_PATTERN = "yyyy-MM-dd";
    public static final String TIME_PATTERN = "HH:mm:ss";

    // ==================== 文件相关 ====================
    public static final long MAX_FILE_SIZE = 1024 * 1024 * 1024L; // 1GB
    public static final String[] VIDEO_EXTENSIONS = {".mp4", ".avi", ".mkv", ".flv"};
    public static final String[] IMAGE_EXTENSIONS = {".jpg", ".jpeg", ".png", ".bmp"};
}
