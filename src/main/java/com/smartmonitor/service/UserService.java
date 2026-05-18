package com.smartmonitor.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartmonitor.common.Constants;
import com.smartmonitor.common.Result;
import com.smartmonitor.common.ResultCode;
import com.smartmonitor.common.SessionContext;
import com.smartmonitor.common.enums.Permission;
import com.smartmonitor.entity.SysRole;
import com.smartmonitor.entity.SysUser;
import com.smartmonitor.entity.SysUserRole;
import com.smartmonitor.mapper.SysRoleMapper;
import com.smartmonitor.mapper.SysUserMapper;
import com.smartmonitor.mapper.SysUserRoleMapper;
import com.smartmonitor.util.PasswordUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 用户管理服务（集成 Sa-Token 权限校验）
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SessionContext sessionContext;

    @Autowired
    public UserService(SysUserMapper userMapper,
                       SysRoleMapper roleMapper,
                       SysUserRoleMapper userRoleMapper,
                       SessionContext sessionContext) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.sessionContext = sessionContext;
    }

    // ==================== 查询 ====================

    /**
     * 分页查询用户列表
     */
    public IPage<SysUser> getUserPage(int pageNum, int pageSize,
                                      String keyword, Integer status) {
        checkPermission(Permission.USER_VIEW);
        Page<SysUser> page = new Page<>(pageNum, pageSize);
        IPage<SysUser> result = userMapper.selectUserPage(page, keyword, status);
        result.getRecords().forEach(u -> u.setPassword(null));
        return result;
    }

    /**
     * 根据ID查询用户
     */
    public SysUser getUserById(Integer userId) {
        SysUser user = userMapper.selectUserWithRole(userId);
        if (user != null) user.setPassword(null);
        return user;
    }

    /**
     * 获取所有角色
     */
    public List<SysRole> getAllRoles() {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysRole::getStatus, 1).orderByAsc(SysRole::getSortOrder);
        return roleMapper.selectList(wrapper);
    }

    /**
     * 统计用户数量
     */
    public long countUsers() {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUser::getDeleted, 0);
        return userMapper.selectCount(wrapper);
    }

    // ==================== 用户CRUD ====================

    /**
     * 添加用户
     */
    @Transactional
    public Result<SysUser> addUser(String username, String password,
                                   String nickname, String roleCode,
                                   String email, String phone, String remark) {
        checkPermission(Permission.USER_ADD);

        // 参数校验
        if (username == null || username.trim().isEmpty()) return Result.fail("用户名不能为空");
        if (password == null || password.length() < 6) return Result.fail("密码至少6位");
        if (roleCode == null || roleCode.trim().isEmpty()) return Result.fail("请选择角色");
        if (!username.matches("^[a-zA-Z0-9_]{3,20}$"))
            return Result.fail("用户名只能含字母数字下划线，3-20位");

        // 检查用户名唯一性
        LambdaQueryWrapper<SysUser> check = new LambdaQueryWrapper<>();
        check.eq(SysUser::getUsername, username.trim()).eq(SysUser::getDeleted, 0);
        if (userMapper.selectCount(check) > 0)
            return Result.fail(ResultCode.DATA_ALREADY_EXISTS.getCode(), "用户名已存在");

        // 创建用户
        String now = LocalDateTime.now().format(DATETIME_FMT);
        SysUser user = new SysUser();
        user.setUsername(username.trim());
        user.setPassword(PasswordUtil.encrypt(password));
        user.setNickname(nickname != null ? nickname.trim() : username.trim());
        user.setEmail(email != null ? email.trim() : "");
        user.setPhone(phone != null ? phone.trim() : "");
        user.setRemark(remark != null ? remark.trim() : "");
        user.setStatus(1);
        user.setLoginCount(0);
        user.setDeleted(0);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);

        userMapper.insert(user);
        assignRole(user.getId(), roleCode);

        log.info("用户已创建: {} (role={}), 操作人: {}",
                username, roleCode, sessionContext.getCurrentUsername());
        user.setPassword(null);
        user.setRoleCode(roleCode);
        return Result.ok("用户创建成功", user);
    }

    /**
     * 编辑用户
     */
    @Transactional
    public Result<Void> updateUser(Integer userId, String nickname,
                                   String roleCode, String email,
                                   String phone, String remark,
                                   Integer status) {
        checkPermission(Permission.USER_EDIT);

        SysUser user = userMapper.selectById(userId);
        if (user == null || user.getDeleted() == 1) return Result.fail(ResultCode.DATA_NOT_FOUND);

        // 不允许禁用自己
        if (userId.equals(sessionContext.getCurrentUserId())
                && status != null && status == 0)
            return Result.fail("不能禁用当前登录账号");

        String now = LocalDateTime.now().format(DATETIME_FMT);
        LambdaUpdateWrapper<SysUser> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SysUser::getId, userId);
        if (nickname != null) wrapper.set(SysUser::getNickname, nickname.trim());
        if (email != null) wrapper.set(SysUser::getEmail, email.trim());
        if (phone != null) wrapper.set(SysUser::getPhone, phone.trim());
        if (remark != null) wrapper.set(SysUser::getRemark, remark.trim());
        if (status != null) wrapper.set(SysUser::getStatus, status);
        wrapper.set(SysUser::getUpdatedAt, now);
        userMapper.update(null, wrapper);

        // 更新角色（不允许修改自己的角色）
        if (roleCode != null && !roleCode.isEmpty()
                && !userId.equals(sessionContext.getCurrentUserId())) {
            LambdaQueryWrapper<SysUserRole> delWrapper = new LambdaQueryWrapper<>();
            delWrapper.eq(SysUserRole::getUserId, userId);
            userRoleMapper.delete(delWrapper);
            assignRole(userId, roleCode);
        }

        log.info("用户已更新: id={}, 操作人: {}", userId, sessionContext.getCurrentUsername());
        return Result.ok("用户更新成功", null);
    }

    /**
     * 删除用户（逻辑删除）
     */
    @Transactional
    public Result<Void> deleteUser(Integer userId) {
        checkPermission(Permission.USER_DELETE);

        if (userId.equals(sessionContext.getCurrentUserId()))
            return Result.fail("不能删除当前登录账号");

        SysUser user = userMapper.selectById(userId);
        if (user == null) return Result.fail(ResultCode.DATA_NOT_FOUND);

        if (Constants.DEFAULT_ADMIN_USERNAME.equals(user.getUsername()))
            return Result.fail("不能删除默认管理员账号");

        String now = LocalDateTime.now().format(DATETIME_FMT);
        LambdaUpdateWrapper<SysUser> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SysUser::getId, userId)
                .set(SysUser::getDeleted, 1)
                .set(SysUser::getUpdatedAt, now);
        userMapper.update(null, wrapper);

        // 踢出该用户的Sa-Token登录态
        try { StpUtil.logout(userId); } catch (Exception ignored) {}

        log.info("用户已删除: {} (id={}), 操作人: {}",
                user.getUsername(), userId, sessionContext.getCurrentUsername());
        return Result.ok("用户删除成功", null);
    }

    /**
     * 启用/禁用用户
     */
    public Result<Void> toggleUserStatus(Integer userId) {
        checkPermission(Permission.USER_EDIT);

        if (userId.equals(sessionContext.getCurrentUserId()))
            return Result.fail("不能禁用当前登录账号");

        SysUser user = userMapper.selectById(userId);
        if (user == null) return Result.fail(ResultCode.DATA_NOT_FOUND);

        int newStatus = (user.getStatus() != null && user.getStatus() == 1) ? 0 : 1;
        String now = LocalDateTime.now().format(DATETIME_FMT);

        LambdaUpdateWrapper<SysUser> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SysUser::getId, userId)
                .set(SysUser::getStatus, newStatus)
                .set(SysUser::getUpdatedAt, now);
        userMapper.update(null, wrapper);

        // 禁用时踢出登录
        if (newStatus == 0) {
            try { StpUtil.logout(userId); } catch (Exception ignored) {}
        }

        log.info("用户{}已{}: id={}", user.getUsername(),
                newStatus == 1 ? "启用" : "禁用", userId);
        return Result.ok("操作成功", null);
    }

    // ==================== 私有方法 ====================

    /**
     * 分配角色
     */
    private void assignRole(Integer userId, String roleCode) {
        LambdaQueryWrapper<SysRole> roleWrapper = new LambdaQueryWrapper<>();
        roleWrapper.eq(SysRole::getRoleCode, roleCode);
        SysRole role = roleMapper.selectOne(roleWrapper);
        if (role != null) {
            userRoleMapper.insert(new SysUserRole(userId, role.getId()));
        }
    }

    /**
     * Sa-Token 权限校验（无权限时抛异常）
     */
    private void checkPermission(Permission permission) {
        // admin用户跳过权限检查
        if (sessionContext.isAdmin()) {
            return;
        }
        
        try {
            StpUtil.checkPermission(permission.getCode());
        } catch (Exception e) {
            throw new com.smartmonitor.common.exception.BusinessException(
                    ResultCode.NO_PERMISSION.getCode(),
                    "无权限: " + permission.getName());
        }
    }
}