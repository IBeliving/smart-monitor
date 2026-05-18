package com.smartmonitor.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartmonitor.common.Constants;
import com.smartmonitor.common.Result;
import com.smartmonitor.common.SessionContext;
import com.smartmonitor.entity.MonAlertRecord;
import com.smartmonitor.entity.MonCamera;
import com.smartmonitor.mapper.MonAlertRecordMapper;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 告警管理服务
 */
@Service
public class AlertService {

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);
    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final MonAlertRecordMapper alertMapper;
    private final SessionContext sessionContext;

    /** 实时告警列表（供UI绑定） */
    private final ObservableList<MonAlertRecord> realtimeAlerts =
            FXCollections.observableArrayList();

    /** 告警回调 */
    private Runnable onNewAlert;

    @Autowired
    public AlertService(MonAlertRecordMapper alertMapper,
                        SessionContext sessionContext) {
        this.alertMapper = alertMapper;
        this.sessionContext = sessionContext;
    }

    /**
     * 创建告警记录
     */
    public MonAlertRecord createAlert(MonCamera camera, String alertType,
                                      int alertLevel, int alertScore,
                                      String title, String description,
                                      String snapshotPath, String extraData) {
        String now = LocalDateTime.now().format(DATETIME_FMT);

        MonAlertRecord alert = new MonAlertRecord();
        alert.setCameraId(camera.getId());
        alert.setCameraName(camera.getCameraName());
        alert.setAlertType(alertType);
        alert.setAlertLevel(alertLevel);
        alert.setAlertScore(alertScore);
        alert.setTitle(title);
        alert.setDescription(description);
        alert.setSnapshotPath(snapshotPath != null ? snapshotPath : "");
        alert.setVideoPath("");
        alert.setHandleStatus(0);
        alert.setHandleUser("");
        alert.setHandleRemark("");
        alert.setExtraData(extraData != null ? extraData : "{}");
        alert.setCreatedAt(now);

        alertMapper.insert(alert);

        // 更新实时列表
        Platform.runLater(() -> {
            realtimeAlerts.add(0, alert);
            if (realtimeAlerts.size() > 50) {
                realtimeAlerts.remove(50, realtimeAlerts.size());
            }
            if (onNewAlert != null) onNewAlert.run();
        });

        log.warn("⚠ 告警: [{}] {} - {} (评分:{})",
                alert.getAlertLevelName(), camera.getCameraName(), title, alertScore);

        return alert;
    }

    /**
     * 分页查询告警
     */
    public IPage<MonAlertRecord> getAlertPage(int pageNum, int pageSize,
                                              Integer cameraId, String alertType,
                                              Integer alertLevel, Integer handleStatus,
                                              String startTime, String endTime) {
        Page<MonAlertRecord> page = new Page<>(pageNum, pageSize);
        return alertMapper.selectAlertPage(page, cameraId, alertType,
                alertLevel, handleStatus, startTime, endTime);
    }

    /**
     * 确认告警
     */
    public Result<String> confirmAlert(Integer alertId) {
        return updateHandleStatus(alertId, 1, "已确认");
    }

    /**
     * 处理告警
     */
    public Result<String> handleAlert(Integer alertId, String remark) {
        MonAlertRecord alert = alertMapper.selectById(alertId);
        if (alert == null) return Result.fail("告警记录不存在");

        String now = LocalDateTime.now().format(DATETIME_FMT);
        LambdaUpdateWrapper<MonAlertRecord> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(MonAlertRecord::getId, alertId)
                .set(MonAlertRecord::getHandleStatus, 2)
                .set(MonAlertRecord::getHandleUser, sessionContext.getCurrentUsername())
                .set(MonAlertRecord::getHandleTime, now)
                .set(MonAlertRecord::getHandleRemark,
                        remark != null ? remark : "");
        alertMapper.update(null, wrapper);

        log.info("告警已处理: id={}, 操作人: {}", alertId, sessionContext.getCurrentUsername());
        return Result.ok("告警已处理");
    }

    /**
     * 忽略告警
     */
    public Result<String> ignoreAlert(Integer alertId) {
        return updateHandleStatus(alertId, 3, "已忽略");
    }

    /**
     * 批量确认
     */
    public Result<String> batchConfirm(List<Integer> alertIds) {
        if (alertIds == null || alertIds.isEmpty()) return Result.fail("未选择告警");
        String now = LocalDateTime.now().format(DATETIME_FMT);
        for (Integer id : alertIds) {
            LambdaUpdateWrapper<MonAlertRecord> wrapper = new LambdaUpdateWrapper<>();
            wrapper.eq(MonAlertRecord::getId, id)
                    .eq(MonAlertRecord::getHandleStatus, 0)
                    .set(MonAlertRecord::getHandleStatus, 1)
                    .set(MonAlertRecord::getHandleUser, sessionContext.getCurrentUsername())
                    .set(MonAlertRecord::getHandleTime, now);
            alertMapper.update(null, wrapper);
        }
        return Result.ok("批量确认完成");
    }

    /**
     * 批量忽略
     */
    public Result<String> batchIgnore(List<Integer> alertIds) {
        if (alertIds == null || alertIds.isEmpty()) return Result.fail("未选择告警");
        String now = LocalDateTime.now().format(DATETIME_FMT);
        for (Integer id : alertIds) {
            LambdaUpdateWrapper<MonAlertRecord> wrapper = new LambdaUpdateWrapper<>();
            wrapper.eq(MonAlertRecord::getId, id)
                    .set(MonAlertRecord::getHandleStatus, 3)
                    .set(MonAlertRecord::getHandleUser, sessionContext.getCurrentUsername())
                    .set(MonAlertRecord::getHandleTime, now);
            alertMapper.update(null, wrapper);
        }
        return Result.ok("批量忽略完成");
    }

    /**
     * 统计未处理告警数
     */
    public int countUnhandled() {
        return alertMapper.countUnhandledAlerts();
    }

    /**
     * 统计信息
     */
    public Map<String, Object> getAlertStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("unhandled", countUnhandled());

        String today = LocalDate.now().toString();
        LambdaQueryWrapper<MonAlertRecord> todayWrapper = new LambdaQueryWrapper<>();
        todayWrapper.ge(MonAlertRecord::getCreatedAt, today + " 00:00:00");
        stats.put("today", alertMapper.selectCount(todayWrapper));

        LambdaQueryWrapper<MonAlertRecord> criticalWrapper = new LambdaQueryWrapper<>();
        criticalWrapper.eq(MonAlertRecord::getHandleStatus, 0)
                .ge(MonAlertRecord::getAlertLevel, 3);
        stats.put("critical", alertMapper.selectCount(criticalWrapper));

        return stats;
    }

    /**
     * 清理旧告警
     */
    public int cleanOldAlerts(int days) {
        String beforeDate = LocalDate.now().minusDays(days).toString() + " 00:00:00";
        int deleted = alertMapper.deleteOldAlerts(beforeDate);
        log.info("已清理 {} 天前的告警记录，共 {} 条", days, deleted);
        return deleted;
    }

    /**
     * 删除单条告警
     */
    public Result<String> deleteAlert(Integer alertId) {
        alertMapper.deleteById(alertId);
        return Result.ok("删除成功");
    }

    public ObservableList<MonAlertRecord> getRealtimeAlerts() {
        return realtimeAlerts;
    }

    public void setOnNewAlert(Runnable callback) {
        this.onNewAlert = callback;
    }

    private Result<String> updateHandleStatus(Integer alertId, int status, String action) {
        MonAlertRecord alert = alertMapper.selectById(alertId);
        if (alert == null) return Result.fail("告警记录不存在");

        String now = LocalDateTime.now().format(DATETIME_FMT);
        LambdaUpdateWrapper<MonAlertRecord> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(MonAlertRecord::getId, alertId)
                .set(MonAlertRecord::getHandleStatus, status)
                .set(MonAlertRecord::getHandleUser, sessionContext.getCurrentUsername())
                .set(MonAlertRecord::getHandleTime, now);
        alertMapper.update(null, wrapper);

        log.info("告警{}: id={}, 操作人: {}", action, alertId, sessionContext.getCurrentUsername());
        return Result.ok(action);
    }
}