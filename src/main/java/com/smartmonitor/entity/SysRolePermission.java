package com.smartmonitor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 角色权限关联实体
 */
@Data
@TableName("sys_role_permission")
public class SysRolePermission implements Serializable {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 角色ID */
    private Integer roleId;

    /** 权限编码 */
    private String permCode;

    public SysRolePermission() {}

    public SysRolePermission(Integer roleId, String permCode) {
        this.roleId = roleId;
        this.permCode = permCode;
    }
}