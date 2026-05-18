package com.smartmonitor.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 摄像头表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mon_camera")
public class MonCamera extends BaseEntity {

    /** 摄像头名称 */
    private String cameraName;

    /** 摄像头编码(唯一标识) */
    private String cameraCode;

    /** 所属分组ID */
    private Integer groupId;

    /** 类型: 0=USB, 1=RTSP, 2=HTTP, 3=ONVIF */
    private Integer cameraType;

    /** 连接地址/设备索引 */
    private String url;

    /** 认证用户名 */
    private String username;

    /** 认证密码 */
    private String password;

    /** 品牌 */
    private String brand;

    /** 型号 */
    private String model;

    /** 分辨率 */
    private String resolution;

    /** 帧率 */
    private Integer fps;

    /** 安装位置 */
    private String location;

    /** 经度 */
    private Double longitude;

    /** 纬度 */
    private Double latitude;

    /** 在线状态: 0离线 1在线 2异常 */
    private Integer status;

    /** 是否正在录像: 0否 1是 */
    private Integer recording;

    /** 是否启用: 0禁用 1启用 */
    private Integer enabled;

    /** 最新截图路径 */
    private String snapshotUrl;

    /** 最后在线时间 */
    private String lastOnlineAt;

    /** 排序 */
    private Integer sortOrder;

    /** 扩展配置(JSON) */
    private String extraConfig;

    /** 备注 */
    private String remark;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;

    // ---- 非数据库字段 ----

    /** 分组名称(查询时填充) */
    @TableField(exist = false)
    private String groupName;

    // ---- 便捷方法 ----

    /** 获取摄像头类型名称 */
    public String getCameraTypeName() {
        return switch (cameraType != null ? cameraType : 0) {
            case 0 -> "USB摄像头";
            case 1 -> "RTSP";
            case 2 -> "HTTP";
            case 3 -> "ONVIF";
            case 4 -> "本地摄像头";
            default -> "未知";
        };
    }

    /** 获取状态名称 */
    public String getStatusName() {
        return switch (status != null ? status : 0) {
            case 0 -> "离线";
            case 1 -> "在线";
            case 2 -> "异常";
            default -> "未知";
        };
    }

    /** 是否在线 */
    public boolean isOnline() {
        return status != null && status == 1;
    }

    /** 是否启用 */
    public boolean isEnabledFlag() {
        return enabled != null && enabled == 1;
    }
}
