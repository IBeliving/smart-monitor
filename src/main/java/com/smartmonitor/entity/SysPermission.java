package com.smartmonitor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 权限实体
 */
@Data
@TableName("sys_permission")
public class SysPermission implements Serializable {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 权限编码: camera:add */
    private String permCode;

    /** 权限名称 */
    private String permName;

    /** 所属模块 */
    private String module;

    /** 描述 */
    private String description;

    /** 排序 */
    private Integer sortOrder;

    private String createdAt;
}