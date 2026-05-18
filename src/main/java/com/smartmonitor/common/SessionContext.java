package com.smartmonitor.common;

import cn.dev33.satoken.stp.StpUtil;
import com.smartmonitor.entity.SysUser;
import com.smartmonitor.mapper.SysUserMapper;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 当前登录用户会话上下文
 * 整合 Sa-Token：登录态由 Sa-Token 管理，此类仅缓存用户对象供UI使用
 */
@Component
public class SessionContext {

    private static final Logger log = LoggerFactory.getLogger(SessionContext.class);

    private final SysUserMapper userMapper;

    /** 当前登录用户（可观察属性，UI可绑定） */
    private final ObjectProperty<SysUser> currentUser = new SimpleObjectProperty<>(null);

    @Autowired
    public SessionContext(SysUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    /**
     * 设置当前用户（Sa-Token 登录后调用）
     */
    public void setCurrentUser(SysUser user) {
        this.currentUser.set(user);
        if (user != null) {
            log.info("会话已建立: userId={}, username={}, role={}",
                    user.getId(), user.getUsername(), user.getRoleCode());
        }
    }

    /**
     * 获取当前用户
     */
    public SysUser getCurrentUser() {
        return currentUser.get();
    }

    /**
     * 获取当前用户属性（供UI绑定）
     */
    public ObjectProperty<SysUser> currentUserProperty() {
        return currentUser;
    }

    /**
     * 是否已登录（通过Sa-Token校验）
     */
    public boolean isLoggedIn() {
        try {
            return StpUtil.isLogin();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 获取当前用户名
     */
    public String getCurrentUsername() {
        SysUser user = currentUser.get();
        return user != null ? user.getUsername() : "";
    }

    /**
     * 获取当前用户ID（从Sa-Token获取，最准确）
     */
    public Integer getCurrentUserId() {
        try {
            Object loginId = StpUtil.getLoginId();
            return loginId != null ? Integer.valueOf(loginId.toString()) : null;
        } catch (Exception e) {
            SysUser user = currentUser.get();
            return user != null ? user.getId() : null;
        }
    }

    /**
     * 获取当前角色编码
     */
    public String getCurrentRoleCode() {
        SysUser user = currentUser.get();
        return user != null ? user.getRoleCode() : "";
    }

    /**
     * 是否为管理员
     */
    public boolean isAdmin() {
        // 直接检查用户角色编码，避免依赖Sa-Token
        return Constants.ROLE_ADMIN.equals(getCurrentRoleCode());
    }

    /**
     * 是否有指定权限（委托给Sa-Token）
     */
    public boolean hasPermission(String permCode) {
        try {
            return StpUtil.hasPermission(permCode);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 是否有指定角色（委托给Sa-Token）
     */
    public boolean hasRole(String roleCode) {
        try {
            return StpUtil.hasRole(roleCode);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 登出（清除Sa-Token + 本地缓存）
     */
    public void logout() {
        String username = getCurrentUsername();
        try {
            StpUtil.logout();
        } catch (Exception e) {
            log.debug("Sa-Token登出异常: {}", e.getMessage());
        }
        currentUser.set(null);
        log.info("用户 {} 已登出", username);
    }
}