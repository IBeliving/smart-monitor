package com.smartmonitor.config;

import cn.dev33.satoken.stp.StpInterface;
import com.smartmonitor.mapper.SysPermissionMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Sa-Token 权限数据源
 * Sa-Token 在校验权限时会调用此接口查询用户的权限和角色列表
 */
@Component
public class SaTokenStpInterface implements StpInterface {

    private static final Logger log = LoggerFactory.getLogger(SaTokenStpInterface.class);

    private final SysPermissionMapper permissionMapper;

    @Autowired
    public SaTokenStpInterface(SysPermissionMapper permissionMapper) {
        this.permissionMapper = permissionMapper;
    }

    /**
     * 返回当前账号拥有的权限码集合
     * loginId 即为 userId（login时传入的值）
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        try {
            Integer userId = Integer.valueOf(loginId.toString());
            // admin用户（userId=1）拥有所有权限
            if (userId == 1) {
                List<String> allPerms = permissionMapper.selectAllPermCodes();
                log.debug("admin用户拥有所有权限: 权限数={}", allPerms.size());
                return allPerms;
            }
            List<String> perms = permissionMapper.selectPermCodesByUserId(userId);
            log.debug("查询用户权限: userId={}, 权限数={}", userId, perms.size());
            return perms;
        } catch (Exception e) {
            log.warn("查询用户权限失败: loginId={}, error={}", loginId, e.getMessage());
            return List.of();
        }
    }

    /**
     * 返回当前账号拥有的角色标识集合
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        try {
            Integer userId = Integer.valueOf(loginId.toString());
            List<String> roles = permissionMapper.selectRoleCodesByUserId(userId);
            log.debug("查询用户角色: userId={}, 角色={}", userId, roles);
            return roles;
        } catch (Exception e) {
            log.warn("查询用户角色失败: loginId={}, error={}", loginId, e.getMessage());
            return List.of();
        }
    }
}