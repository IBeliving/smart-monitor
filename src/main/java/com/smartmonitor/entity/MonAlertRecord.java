package com.smartmonitor.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 告警记录表
 */
@Data
@TableName("mon_alert_record")
public class MonAlertRecord implements Serializable {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 摄像头ID */
    private Integer cameraId;

    /** 摄像头名称(冗余) */
    private String cameraName;

    /** 告警类型: MOTION/SIGNAL_LOST/MANUAL/AI */
    private String alertType;

    /** 告警级别: 1=信息 2=警告 3=危险 4=严重 */
    private Integer alertLevel;

    /** 告警评分(0-100) */
    private Integer alertScore;

    /** 告警标题 */
    private String title;

    /** 告警描述 */
    private String description;

    /** 告警截图路径 */
    private String snapshotPath;

    /** 告警视频片段路径 */
    private String videoPath;

    /** 处理状态: 0未处理 1已确认 2已处理 3已忽略 */
    private Integer handleStatus;

    /** 处理人 */
    private String handleUser;

    /** 处理时间 */
    private String handleTime;

    /** 处理备注 */
    private String handleRemark;

    /** 扩展数据(JSON) */
    private String extraData;

    @TableField(fill = FieldFill.INSERT)
    private String createdAt;

    // ---- 便捷方法 ----

    /** 告警类型名称 */
    public String getAlertTypeName() {
        return switch (alertType != null ? alertType : "") {
            case "MOTION" -> "移动检测";
            case "SIGNAL_LOST" -> "信号丢失";
            case "MANUAL" -> "手动告警";
            case "AI" -> "AI检测";
            default -> "未知";
        };
    }

    /** 告警级别名称 */
    public String getAlertLevelName() {
        return switch (alertLevel != null ? alertLevel : 0) {
            case 1 -> "信息";
            case 2 -> "警告";
            case 3 -> "危险";
            case 4 -> "严重";
            default -> "未知";
        };
    }

    /** 处理状态名称 */
    public String getHandleStatusName() {
        return switch (handleStatus != null ? handleStatus : 0) {
            case 0 -> "未处理";
            case 1 -> "已确认";
            case 2 -> "已处理";
            case 3 -> "已忽略";
            default -> "未知";
        };
    }
}
