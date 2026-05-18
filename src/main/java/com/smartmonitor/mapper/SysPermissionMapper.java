package com.smartmonitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartmonitor.entity.SysPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 权限 Mapper
 */
@Mapper
public interface SysPermissionMapper extends BaseMapper<SysPermission> {

    /**
     * 查询用户拥有的权限编码列表
     */
    @Select("""
            SELECT DISTINCT rp.perm_code
            FROM sys_user_role ur
            INNER JOIN sys_role_permission rp ON ur.role_id = rp.role_id
            WHERE ur.user_id = #{userId}
            """)
    List<String> selectPermCodesByUserId(@Param("userId") Integer userId);

    /**
     * 查询角色拥有的权限编码列表
     */
    @Select("""
            SELECT perm_code FROM sys_role_permission WHERE role_id = #{roleId}
            """)
    List<String> selectPermCodesByRoleId(@Param("roleId") Integer roleId);

    /**
     * 查询用户的角色编码列表
     */
    @Select("""
            SELECT r.role_code
            FROM sys_user_role ur
            INNER JOIN sys_role r ON ur.role_id = r.id
            WHERE ur.user_id = #{userId}
            """)
    List<String> selectRoleCodesByUserId(@Param("userId") Integer userId);

    /**
     * 查询所有权限编码列表
     */
    @Select("SELECT perm_code FROM sys_permission")
    List<String> selectAllPermCodes();
}