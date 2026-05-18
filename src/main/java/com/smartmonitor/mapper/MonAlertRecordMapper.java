package com.smartmonitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartmonitor.entity.MonAlertRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 告警记录 Mapper
 */
@Mapper
public interface MonAlertRecordMapper extends BaseMapper<MonAlertRecord> {

    /**
     * 分页查询告警记录（支持多条件筛选）
     */
    IPage<MonAlertRecord> selectAlertPage(Page<MonAlertRecord> page,
                                          @Param("cameraId") Integer cameraId,
                                          @Param("alertType") String alertType,
                                          @Param("alertLevel") Integer alertLevel,
                                          @Param("handleStatus") Integer handleStatus,
                                          @Param("startTime") String startTime,
                                          @Param("endTime") String endTime);

    /**
     * 统计未处理告警数量
     */
    int countUnhandledAlerts();

    /**
     * 清理指定天数前的告警
     */
    int deleteOldAlerts(@Param("beforeDate") String beforeDate);
}
