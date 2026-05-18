package com.smartmonitor.annotation;

import com.smartmonitor.common.enums.Permission;

import java.lang.annotation.*;

/**
 * 权限校验注解
 * 标注在Controller方法上，执行前检查当前用户是否有该权限
 *
 * 用法：
 *   @RequirePermission(Permission.CAMERA_ADD)
 *   public void onAddCamera() { ... }
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePermission {

    /** 需要的权限 */
    Permission value();

    /** 无权限时的提示信息（空则使用默认） */
    String message() default "";
}