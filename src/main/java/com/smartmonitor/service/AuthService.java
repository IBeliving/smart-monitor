package com.smartmonitor.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.smartmonitor.common.Constants;
import com.smartmonitor.common.Result;
import com.smartmonitor.common.ResultCode;
import com.smartmonitor.common.SessionContext;
import com.smartmonitor.entity.SysOperationLog;
import com.smartmonitor.entity.SysUser;
import com.smartmonitor.mapper.SysOperationLogMapper;
import com.smartmonitor.mapper.SysUserMapper;
import com.smartmonitor.util.PasswordUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 认证服务（集成Sa-Token）
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SysUserMapper userMapper;
    private final SysOperationLogMapper logMapper;
    private final SessionContext sessionContext;

    @Autowired
    public AuthService(SysUserMapper userMapper,
                       SysOperationLogMapper logMapper,
                       SessionContext sessionContext) {
        this.userMapper = userMapper;
        this.logMapper = logMapper;
        this.sessionContext = sessionContext;
    }

    /**
     * 用户登录（Sa-Token版）
     */
    public Result<SysUser> login(String username, String password) {
        log.info("用户登录: {}", username);

        // 1. 参数校验
        if (username == null || username.trim().isEmpty()) {
            return Result.fail(ResultCode.PARAM_ERROR.getCode(), "请输入用户名");
        }
        if (password == null || password.trim().isEmpty()) {
            return Result.fail(ResultCode.PARAM_ERROR.getCode(), "请输入密码");
        }

        // 2. 查询用户（带角色信息）
        SysUser user = userMapper.selectByUsernameWithRole(username.trim());
        if (user == null) {
            recordLoginLog(null, username, false, "用户不存在");
            return Result.fail(ResultCode.LOGIN_FAIL);
        }

        // 3. 检查账号状态
        if (user.getStatus() == null || user.getStatus() != 1) {
            recordLoginLog(user.getId(), username, false, "账号已禁用");
            return Result.fail(ResultCode.ACCOUNT_DISABLED);
        }

        // 4. 验证密码
        if (!PasswordUtil.verify(password, user.getPassword())) {
            recordLoginLog(user.getId(), username, false, "密码错误");
            return Result.fail(ResultCode.LOGIN_FAIL);
        }

        // 5. 密码格式升级（旧版无盐 → 新版加盐）
        if (PasswordUtil.isLegacyFormat(user.getPassword())) {
            upgradeLegacyPassword(user.getId(), password);
        }

        // 6. 通过 Sa-Token 执行登录
        //    loginId 使用 userId，后续权限查询通过 userId 查库
        StpUtil.login(user.getId());

        // 7. 将用户信息存入 Sa-Token Session（避免后续重复查库）
        StpUtil.getSession().set("userInfo", user);

        // 8. 更新登录信息
        String now = LocalDateTime.now().format(DATETIME_FMT);
        LambdaUpdateWrapper<SysUser> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(SysUser::getId, user.getId())
                .set(SysUser::getLastLoginAt, now)
                .set(SysUser::getLastLoginIp, "localhost")
                .setSql("login_count = login_count + 1")
                .set(SysUser::getUpdatedAt, now);
        userMapper.update(null, updateWrapper);

        // 9. 更新内存缓存
        user.setLastLoginAt(now);
        user.setLoginCount(user.getLoginCount() != null ? user.getLoginCount() + 1 : 1);
        user.setPassword(null); // 清除密码，不在内存中保留

        // 10. 设置本地会话
        sessionContext.setCurrentUser(user);

        // 11. 记录登录日志
        recordLoginLog(user.getId(), username, true, "登录成功");

        log.info("用户登录成功: {} (role={})", username, user.getRoleCode());
        return Result.ok("登录成功", user);
    }

    /**
     * 用户登出
     */
    public void logout() {
        String username = sessionContext.getCurrentUsername();
        Integer userId = sessionContext.getCurrentUserId();

        if (sessionContext.isLoggedIn()) {
            recordLoginLog(userId, username, true, "登出成功");
            sessionContext.logout(); // 内部调用 StpUtil.logout()
        }
    }

    /**
     * 修改密码
     */
    public Result<Void> changePassword(Integer userId, String oldPassword, String newPassword) {
        if (oldPassword == null || oldPassword.trim().isEmpty()) return Result.fail("请输入原密码");
        if (newPassword == null || newPassword.length() < 6) return Result.fail("新密码至少6位");
        if (oldPassword.equals(newPassword)) return Result.fail("新密码不能与原密码相同");

        SysUser user = userMapper.selectById(userId);
        if (user == null) return Result.fail(ResultCode.DATA_NOT_FOUND);

        if (!PasswordUtil.verify(oldPassword, user.getPassword())) {
            return Result.fail("原密码错误");
        }

        updatePassword(userId, newPassword);
        log.info("用户 {} 修改了密码", user.getUsername());
        return Result.ok("密码修改成功", null);
    }

    /**
     * 重置密码（管理员）
     */
    public Result<Void> resetPassword(Integer userId, String newPassword) {
        if (!StpUtil.hasRole(Constants.ROLE_ADMIN)) {
            return Result.fail(ResultCode.NO_PERMISSION);
        }
        if (newPassword == null || newPassword.length() < 6) return Result.fail("密码至少6位");

        SysUser user = userMapper.selectById(userId);
        if (user == null) return Result.fail(ResultCode.DATA_NOT_FOUND);

        updatePassword(userId, newPassword);
        log.info("管理员 {} 重置了用户 {} 的密码",
                sessionContext.getCurrentUsername(), user.getUsername());
        return Result.ok("密码重置成功", null);
    }

    /**
     * 校验当前登录态
     */
    public boolean isLogin() {
        return StpUtil.isLogin();
    }

    /**
     * 从Sa-Token Session中获取当前用户信息
     */
    public SysUser getCurrentUserFromSession() {
        try {
            return (SysUser) StpUtil.getSession().get("userInfo");
        } catch (Exception e) {
            return null;
        }
    }

    // ==================== 私有方法 ====================

    private void updatePassword(Integer userId, String newPassword) {
        String encrypted = PasswordUtil.encrypt(newPassword);
        String now = LocalDateTime.now().format(DATETIME_FMT);

        LambdaUpdateWrapper<SysUser> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(SysUser::getId, userId)
                .set(SysUser::getPassword, encrypted)
                .set(SysUser::getUpdatedAt, now);
        userMapper.update(null, updateWrapper);
    }

    private void upgradeLegacyPassword(Integer userId, String rawPassword) {
        String newEncrypted = PasswordUtil.encrypt(rawPassword);
        LambdaUpdateWrapper<SysUser> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SysUser::getId, userId)
                .set(SysUser::getPassword, newEncrypted);
        userMapper.update(null, wrapper);
        log.info("用户密码格式已升级: userId={}", userId);
    }

    private void recordLoginLog(Integer userId, String username,
                                boolean success, String message) {
        try {
            String now = LocalDateTime.now().format(DATETIME_FMT);
            SysOperationLog opLog = new SysOperationLog();
            opLog.setUserId(userId);
            opLog.setUsername(username);
            opLog.setLogType(success ? Constants.LOG_TYPE_LOGIN : Constants.LOG_TYPE_LOGIN);
            opLog.setModule("认证管理");
            opLog.setAction(message.contains("登出") ? "LOGOUT" : "LOGIN");
            opLog.setDescription(message);
            opLog.setResultStatus(success ? 1 : 0);
            opLog.setResultMessage(message);
            opLog.setIpAddress("localhost");
            opLog.setCreatedAt(now);
            logMapper.insert(opLog);
        } catch (Exception e) {
            log.warn("记录登录日志失败: {}", e.getMessage());
        }
    }
}