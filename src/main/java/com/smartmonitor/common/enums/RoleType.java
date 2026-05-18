package com.smartmonitor.common.enums;

import lombok.Getter;

/**
 * 角色类型枚举
 */
@Getter
public enum RoleType {

    ADMIN("ADMIN", "管理员", "拥有所有权限"),
    OPERATOR("OPERATOR", "操作员", "可操作摄像头、查看告警、管理录像"),
    VIEWER("VIEWER", "观察员", "仅可查看实时监控和告警");

    private final String code;
    private final String name;
    private final String description;

    RoleType(String code, String name, String description) {
        this.code = code;
        this.name = name;
        this.description = description;
    }

    /**
     * 根据code获取枚举
     */
    public static RoleType fromCode(String code) {
        for (RoleType role : values()) {
            if (role.getCode().equalsIgnoreCase(code)) {
                return role;
            }
        }
        throw new IllegalArgumentException("未知角色: " + code);
    }

    @Override
    public String toString() {
        return name;
    }
}
