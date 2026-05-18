package com.smartmonitor.common;

import lombok.Getter;

/**
 * 返回码枚举
 */
@Getter
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    FAIL(500, "操作失败"),

    // ---- 认证相关 ----
    LOGIN_SUCCESS(200, "登录成功"),
    LOGIN_FAIL(401, "用户名或密码错误"),
    NOT_LOGIN(401, "未登录"),
    NO_PERMISSION(403, "权限不足"),
    ACCOUNT_DISABLED(403, "账号已禁用"),

    // ---- 参数相关 ----
    PARAM_ERROR(400, "参数错误"),
    PARAM_MISSING(400, "缺少必要参数"),

    // ---- 数据相关 ----
    DATA_NOT_FOUND(404, "数据不存在"),
    DATA_ALREADY_EXISTS(409, "数据已存在"),

    // ---- 摄像头相关 ----
    CAMERA_CONNECT_FAIL(5001, "摄像头连接失败"),
    CAMERA_STREAM_ERROR(5002, "视频流异常"),
    CAMERA_ALREADY_RUNNING(5003, "摄像头已在运行"),

    // ---- 系统相关 ----
    SYSTEM_ERROR(9999, "系统内部错误");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
