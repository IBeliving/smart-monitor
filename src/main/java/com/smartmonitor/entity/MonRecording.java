package com.smartmonitor.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 录像记录表
 */
@Data
@TableName("mon_recording")
public class MonRecording implements Serializable {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 摄像头ID */
    private Integer cameraId;

    /** 摄像头名称(冗余) */
    private String cameraName;

    /** 文件名 */
    private String fileName;

    /** 文件路径 */
    private String filePath;

    /** 文件大小(字节) */
    private Long fileSize;

    /** 文件格式 */
    private String format;

    /** 时长(秒) */
    private Integer duration;

    /** 分辨率宽 */
    private Integer width;

    /** 分辨率高 */
    private Integer height;

    /** 录制类型: 0=手动 1=定时 2=告警触发 */
    private Integer recordType;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 状态: 0录制中 1已完成 2异常 */
    private Integer status;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private String createdAt;

    // ---- 便捷方法 ----

    /** 格式化文件大小 */
    public String getFormattedSize() {
        if (fileSize == null || fileSize == 0) return "0 B";
        String[] units = {"B", "KB", "MB", "GB"};
        int unitIndex = 0;
        double size = fileSize;
        while (size >= 1024 && unitIndex < units.length - 1) {
            size /= 1024;
            unitIndex++;
        }
        return String.format("%.1f %s", size, units[unitIndex]);
    }

    /** 格式化时长 */
    public String getFormattedDuration() {
        if (duration == null || duration == 0) return "00:00:00";
        int h = duration / 3600;
        int m = (duration % 3600) / 60;
        int s = duration % 60;
        return String.format("%02d:%02d:%02d", h, m, s);
    }

    /** 录制类型名称 */
    public String getRecordTypeName() {
        return switch (recordType != null ? recordType : 0) {
            case 0 -> "手动录制";
            case 1 -> "定时录制";
            case 2 -> "告警录制";
            default -> "未知";
        };
    }

    /** 状态名称 */
    public String getStatusName() {
        return switch (status != null ? status : 0) {
            case 0 -> "录制中";
            case 1 -> "已完成";
            case 2 -> "异常";
            default -> "未知";
        };
    }
}
