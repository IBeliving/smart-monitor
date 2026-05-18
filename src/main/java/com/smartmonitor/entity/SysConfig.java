package com.smartmonitor.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 系统配置表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_config")
public class SysConfig extends BaseEntity {

    /** 配置键 */
    private String configKey;

    /** 配置值 */
    private String configValue;

    /** 值类型: STRING/INTEGER/BOOLEAN/JSON */
    private String configType;

    /** 描述 */
    private String description;

    /** 排序 */
    private Integer sortOrder;

    /**
     * 获取 Integer 值
     */
    public Integer getIntValue() {
        try {
            return Integer.parseInt(configValue);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 获取 Boolean 值
     */
    public Boolean getBoolValue() {
        return "true".equalsIgnoreCase(configValue) || "1".equals(configValue);
    }
}
