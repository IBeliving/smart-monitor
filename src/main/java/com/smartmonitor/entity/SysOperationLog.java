package com.smartmonitor.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 操作日志表
 */
@Data
@TableName("sys_operation_log")
public class SysOperationLog implements Serializable {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 操作人ID */
    private Integer userId;

    /** 操作人用户名 */
    private String username;

    /** 日志类型: LOGIN/CAMERA/ALERT/RECORDING/USER/SYSTEM */
    private String logType;

    /** 操作模块 */
    private String module;

    /** 操作动作 */
    private String action;

    /** 操作描述 */
    private String description;

    /** 请求参数(JSON) */
    private String requestParams;

    /** 执行结果: 0失败 1成功 */
    private Integer resultStatus;

    /** 结果消息 */
    private String resultMessage;

    /** 错误信息 */
    private String errorMessage;

    /** 操作IP */
    private String ipAddress;

    /** 执行耗时(毫秒) */
    private Long duration;

    @TableField(fill = FieldFill.INSERT)
    private String createdAt;
}
