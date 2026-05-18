package com.smartmonitor.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 摄像头分组表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mon_camera_group")
public class MonCameraGroup extends BaseEntity {

    /** 分组名称 */
    private String groupName;

    /** 父分组ID, 0为顶级 */
    private Integer parentId;

    /** 排序 */
    private Integer sortOrder;

    /** 描述 */
    private String description;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;

    // ---- 非数据库字段 ----

    /** 子分组列表 */
    @TableField(exist = false)
    private List<MonCameraGroup> children;

    /** 该分组下的摄像头数量 */
    @TableField(exist = false)
    private Integer cameraCount;
}
