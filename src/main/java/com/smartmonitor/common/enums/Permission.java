package com.smartmonitor.common.enums;

import lombok.Getter;

/**
 * 系统权限枚举
 * 与数据库 sys_permission.perm_code 对应
 */
@Getter
public enum Permission {

    // ==================== 摄像头管理 ====================
    CAMERA_VIEW("camera:view", "查看摄像头"),
    CAMERA_ADD("camera:add", "添加摄像头"),
    CAMERA_EDIT("camera:edit", "编辑摄像头"),
    CAMERA_DELETE("camera:delete", "删除摄像头"),
    CAMERA_CONNECT("camera:connect", "连接摄像头"),

    // ==================== 实时监控 ====================
    MONITOR_VIEW("monitor:view", "查看实时监控"),
    MONITOR_SNAPSHOT("monitor:snapshot", "手动截图"),
    MONITOR_RECORD("monitor:record", "手动录像"),

    // ==================== 录像管理 ====================
    RECORDING_VIEW("recording:view", "查看录像"),
    RECORDING_DELETE("recording:delete", "删除录像"),

    // ==================== 告警管理 ====================
    ALERT_VIEW("alert:view", "查看告警"),
    ALERT_HANDLE("alert:handle", "处理告警"),
    ALERT_DELETE("alert:delete", "删除告警"),

    // ==================== 日志管理 ====================
    LOG_VIEW("log:view", "查看日志"),
    LOG_CLEAN("log:clean", "清理日志"),

    // ==================== 用户管理 ====================
    USER_VIEW("user:view", "查看用户"),
    USER_ADD("user:add", "添加用户"),
    USER_EDIT("user:edit", "编辑用户"),
    USER_DELETE("user:delete", "删除用户"),
    USER_RESET_PWD("user:reset_pwd", "重置密码"),

    // ==================== 系统设置 ====================
    SETTINGS_VIEW("settings:view", "查看设置"),
    SETTINGS_EDIT("settings:edit", "修改设置"),

    // ==================== 权限管理 ====================
    PERM_VIEW("perm:view", "查看权限"),
    PERM_ASSIGN("perm:assign", "分配权限");

    private final String code;
    private final String name;

    Permission(String code, String name) {
        this.code = code;
        this.name = name;
    }

    /**
     * 根据code获取枚举
     */
    public static Permission fromCode(String code) {
        for (Permission p : values()) {
            if (p.code.equals(code)) return p;
        }
        return null;
    }

    @Override
    public String toString() { return code; }
}