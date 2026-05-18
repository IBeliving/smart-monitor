package com.smartmonitor.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartmonitor.entity.SysOperationLog;
import com.smartmonitor.mapper.SysOperationLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * 操作日志服务
 */
@Service
public class OperationLogService {

    private static final Logger log = LoggerFactory.getLogger(OperationLogService.class);

    private final SysOperationLogMapper logMapper;

    @Autowired
    public OperationLogService(SysOperationLogMapper logMapper) {
        this.logMapper = logMapper;
    }

    /**
     * 分页查询日志
     */
    public IPage<SysOperationLog> getLogPage(int pageNum, int pageSize,
                                             String logType, String username,
                                             String startTime, String endTime) {
        Page<SysOperationLog> page = new Page<>(pageNum, pageSize);
        return logMapper.selectLogPage(page, logType, username, startTime, endTime);
    }

    /**
     * 统计信息
     */
    public Map<String, Long> getLogStats() {
        Map<String, Long> stats = new HashMap<>();
        String today = LocalDate.now().toString();

        LambdaQueryWrapper<SysOperationLog> totalWrapper = new LambdaQueryWrapper<>();
        stats.put("total", logMapper.selectCount(totalWrapper));

        LambdaQueryWrapper<SysOperationLog> todayWrapper = new LambdaQueryWrapper<>();
        todayWrapper.ge(SysOperationLog::getCreatedAt, today + " 00:00:00");
        stats.put("today", logMapper.selectCount(todayWrapper));

        LambdaQueryWrapper<SysOperationLog> failWrapper = new LambdaQueryWrapper<>();
        failWrapper.eq(SysOperationLog::getResultStatus, 0)
                .ge(SysOperationLog::getCreatedAt, today + " 00:00:00");
        stats.put("todayFail", logMapper.selectCount(failWrapper));

        return stats;
    }

    /**
     * 清理旧日志
     */
    public int cleanOldLogs(int days) {
        String beforeDate = LocalDate.now().minusDays(days).toString() + " 00:00:00";
        int deleted = logMapper.deleteOldLogs(beforeDate);
        log.info("已清理 {} 天前的日志记录，共 {} 条", days, deleted);
        return deleted;
    }

    /**
     * 手动记录日志
     */
    public void recordLog(String logType, String module, String action,
                          String description, String username,
                          boolean success, String message) {
        SysOperationLog opLog = new SysOperationLog();
        opLog.setLogType(logType);
        opLog.setModule(module);
        opLog.setAction(action);
        opLog.setDescription(description);
        opLog.setUsername(username != null ? username : "SYSTEM");
        opLog.setResultStatus(success ? 1 : 0);
        opLog.setResultMessage(message);
        opLog.setIpAddress("localhost");
        opLog.setCreatedAt(java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        try {
            logMapper.insert(opLog);
        } catch (Exception e) {
            log.warn("记录日志失败: {}", e.getMessage());
        }
    }
}