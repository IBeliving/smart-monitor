package com.smartmonitor.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartmonitor.common.Result;
import com.smartmonitor.common.ResultCode;
import com.smartmonitor.common.enums.Permission;
import com.smartmonitor.entity.SysPermission;
import com.smartmonitor.entity.SysRole;
import com.smartmonitor.entity.SysRolePermission;
import com.smartmonitor.common.SessionContext;
import com.smartmonitor.mapper.SysPermissionMapper;
import com.smartmonitor.mapper.SysRoleMapper;
import com.smartmonitor.mapper.SysRolePermissionMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 权限管理服务
 */
@Service
public class PermissionService {

    private static final Logger log = LoggerFactory.getLogger(PermissionService.class);

    private final SysPermissionMapper permissionMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysRoleMapper roleMapper;
    private final SessionContext sessionContext;

    @Autowired
    public PermissionService(SysPermissionMapper permissionMapper,
                             SysRolePermissionMapper rolePermissionMapper,
                             SysRoleMapper roleMapper,
                             SessionContext sessionContext) {
        this.permissionMapper = permissionMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.roleMapper = roleMapper;
        this.sessionContext = sessionContext;
    }

    /**
     * 获取所有权限（按模块分组）
     */
    public Map<String, List<SysPermission>> getAllPermissionsGrouped() {
        LambdaQueryWrapper<SysPermission> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(SysPermission::getSortOrder);
        List<SysPermission> all = permissionMapper.selectList(wrapper);

        return all.stream().collect(Collectors.groupingBy(
                p -> p.getModule() != null ? p.getModule() : "其他",
                LinkedHashMap::new,
                Collectors.toList()
        ));
    }

    /**
     * 获取所有权限列表
     */
    public List<SysPermission> getAllPermissions() {
        LambdaQueryWrapper<SysPermission> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(SysPermission::getSortOrder);
        return permissionMapper.selectList(wrapper);
    }

    /**
     * 获取角色拥有的权限编码集合
     */
    public Set<String> getRolePermCodes(Integer roleId) {
        List<String> codes = rolePermissionMapper.selectPermCodesByRoleId(roleId);
        return new HashSet<>(codes);
    }

    /**
     * 获取用户拥有的权限编码集合
     */
    public Set<String> getUserPermCodes(Integer userId) {
        List<String> codes = permissionMapper.selectPermCodesByUserId(userId);
        return new HashSet<>(codes);
    }

    /**
     * 为角色分配权限
     */
    @Transactional
    public Result<Void> assignRolePermissions(Integer roleId, Set<String> permCodes) {
        // 检查是否有分配权限的权限
        if (!hasPermission(Permission.PERM_ASSIGN.getCode())) {
            return Result.fail(ResultCode.NO_PERMISSION);
        }

        // 验证角色存在
        SysRole role = roleMapper.selectById(roleId);
        if (role == null) return Result.fail("角色不存在");

        // 不允许修改 ADMIN 角色权限（ADMIN 始终有全部权限）
        if ("ADMIN".equals(role.getRoleCode())) {
            return Result.fail("不允许修改管理员角色的权限");
        }

        // 清除旧权限
        rolePermissionMapper.deleteByRoleId(roleId);

        // 插入新权限
        if (permCodes != null && !permCodes.isEmpty()) {
            for (String code : permCodes) {
                SysRolePermission rp = new SysRolePermission(roleId, code);
                rolePermissionMapper.insert(rp);
            }
        }

        // 使该角色所有在线用户的权限缓存失效
        invalidateRoleUsersCache(roleId);

        log.info("角色权限已更新: roleId={}, 权限数={}, 操作人={}",
                roleId, permCodes != null ? permCodes.size() : 0,
                sessionContext.getCurrentUsername());

        return Result.ok("权限分配成功", null);
    }

    /**
     * 校验当前用户是否有指定权限
     */
    public boolean hasPermission(String permCode) {
        // admin用户跳过权限检查
        if (sessionContext.isAdmin()) {
            return true;
        }
        
        try {
            return StpUtil.hasPermission(permCode);
        } catch (Exception e) {
            // 未登录或异常时返回false
            return false;
        }
    }

    /**
     * 校验当前用户是否有指定权限（使用枚举）
     */
    public boolean hasPermission(Permission permission) {
        return hasPermission(permission.getCode());
    }

    /**
     * 当前用户是否有角色
     */
    public boolean hasRole(String roleCode) {
        try {
            return StpUtil.hasRole(roleCode);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 使角色相关用户的Session缓存失效
     * （Sa-Token内存模式下，权限列表通过接口实时查询，无需额外处理）
     */
    private void invalidateRoleUsersCache(Integer roleId) {
        // 内存模式下Sa-Token每次校验权限都会调用StpInterface.getPermissionList()
        // 该方法实时查询数据库，所以权限更改后立即生效，无需手动清理缓存
        log.debug("权限已更新，下次检查时将实时从数据库加载: roleId={}", roleId);
    }

    /**
     * 获取所有角色
     */
    public List<SysRole> getAllRoles() {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysRole::getStatus, 1).orderByAsc(SysRole::getSortOrder);
        return roleMapper.selectList(wrapper);
    }
}