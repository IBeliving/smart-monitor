package com.smartmonitor.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartmonitor.common.Result;
import com.smartmonitor.entity.SysConfig;
import com.smartmonitor.mapper.SysConfigMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统配置服务
 */
@Service
public class SystemConfigService {

    private static final Logger log = LoggerFactory.getLogger(SystemConfigService.class);

    private final SysConfigMapper configMapper;

    /** 缓存配置 */
    private final Map<String, String> configCache = new HashMap<>();

    @Autowired
    public SystemConfigService(SysConfigMapper configMapper) {
        this.configMapper = configMapper;
        loadConfigToCache();
    }

    /**
     * 加载配置到缓存
     */
    private void loadConfigToCache() {
        List<SysConfig> configs = configMapper.selectList(null);
        for (SysConfig config : configs) {
            configCache.put(config.getConfigKey(), config.getConfigValue());
        }
        log.info("已加载 {} 个系统配置", configs.size());
    }

    /**
     * 获取配置值
     */
    public String getConfig(String key) {
        return configCache.get(key);
    }

    /**
     * 获取配置值，带默认值
     */
    public String getConfig(String key, String defaultValue) {
        return configCache.getOrDefault(key, defaultValue);
    }

    /**
     * 获取整型配置
     */
    public int getIntConfig(String key, int defaultValue) {
        String value = configCache.get(key);
        if (value == null) return defaultValue;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 获取布尔型配置
     */
    public boolean getBoolConfig(String key, boolean defaultValue) {
        String value = configCache.get(key);
        if (value == null) return defaultValue;
        return "true".equalsIgnoreCase(value) || "1".equals(value);
    }

    /**
     * 更新配置
     */
    public Result<String> updateConfig(String key, String value) {
        try {
            LambdaQueryWrapper<SysConfig> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(SysConfig::getConfigKey, key);
            SysConfig config = configMapper.selectOne(wrapper);

            if (config == null) {
                // 新增配置
                config = new SysConfig();
                config.setConfigKey(key);
                config.setConfigValue(value);
                configMapper.insert(config);
            } else {
                // 更新配置
                config.setConfigValue(value);
                configMapper.updateById(config);
            }

            // 更新缓存
            configCache.put(key, value);
            log.info("更新配置: {} = {}", key, value);

            return Result.ok("配置更新成功");
        } catch (Exception e) {
            log.error("更新配置失败: {}", e.getMessage());
            return Result.fail("配置更新失败");
        }
    }

    /**
     * 获取所有配置
     */
    public List<SysConfig> getAllConfigs() {
        return configMapper.selectList(null);
    }

    /**
     * 批量更新配置
     */
    public Result<String> batchUpdateConfig(Map<String, String> configs) {
        try {
            for (Map.Entry<String, String> entry : configs.entrySet()) {
                updateConfig(entry.getKey(), entry.getValue());
            }
            return Result.ok("批量配置更新成功");
        } catch (Exception e) {
            log.error("批量更新配置失败: {}", e.getMessage());
            return Result.fail("批量配置更新失败");
        }
    }

    /**
     * 刷新配置缓存
     */
    public void refreshCache() {
        configCache.clear();
        loadConfigToCache();
        log.info("配置缓存已刷新");
    }
}