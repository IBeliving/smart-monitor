package com.smartmonitor.aspect;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.stp.StpUtil;
import com.smartmonitor.annotation.RequirePermission;
import com.smartmonitor.common.enums.Permission;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 权限校验 AOP 切面
 * 拦截带有 @RequirePermission 注解的方法，执行前校验 Sa-Token 权限
 */
@Aspect
@Component
public class PermissionAspect {

    private static final Logger log = LoggerFactory.getLogger(PermissionAspect.class);

    @Around("@annotation(com.smartmonitor.annotation.RequirePermission)")
    public Object checkPermission(ProceedingJoinPoint point) throws Throwable {
        MethodSignature signature = (MethodSignature) point.getSignature();
        RequirePermission annotation = signature.getMethod()
                .getAnnotation(RequirePermission.class);
        Permission permission = annotation.value();

        try {
            // 校验登录状态
            StpUtil.checkLogin();

            // 校验权限
            StpUtil.checkPermission(permission.getCode());

            // 权限通过，继续执行
            return point.proceed();

        } catch (NotLoginException e) {
            log.warn("权限拦截：未登录，方法={}", signature.getName());
            showPermissionDenied("请先登录");
            return null;

        } catch (NotPermissionException e) {
            String msg = annotation.message().isEmpty()
                    ? "您没有权限执行此操作\n\n所需权限: " + permission.getName()
                    : annotation.message();
            log.warn("权限拦截：无权限，方法={}，需要权限={}",
                    signature.getName(), permission.getCode());
            showPermissionDenied(msg);
            return null;
        }
    }

    private void showPermissionDenied(String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("权限不足");
            alert.setHeaderText("⛔ 操作被拒绝");
            alert.setContentText(message);
            alert.showAndWait();
        });
    }
}