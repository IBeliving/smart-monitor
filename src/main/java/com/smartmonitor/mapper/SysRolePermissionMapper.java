package com.smartmonitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartmonitor.entity.SysRolePermission;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 角色权限关联 Mapper
 */
@Mapper
public interface SysRolePermissionMapper extends BaseMapper<SysRolePermission> {

    /**
     * 删除角色的所有权限
     */
    @Delete("DELETE FROM sys_role_permission WHERE role_id = #{roleId}")
    int deleteByRoleId(@Param("roleId") Integer roleId);

    /**
     * 查询角色的权限编码
     */
    @Select("SELECT perm_code FROM sys_role_permission WHERE role_id = #{roleId}")
    List<String> selectPermCodesByRoleId(@Param("roleId") Integer roleId);
}