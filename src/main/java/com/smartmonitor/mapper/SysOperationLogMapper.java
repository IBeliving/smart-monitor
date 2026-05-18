package com.smartmonitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartmonitor.entity.SysOperationLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 操作日志 Mapper
 */
@Mapper
public interface SysOperationLogMapper extends BaseMapper<SysOperationLog> {

    /**
     * 分页查询日志（支持筛选）
     */
    IPage<SysOperationLog> selectLogPage(Page<SysOperationLog> page,
                                         @Param("logType") String logType,
                                         @Param("username") String username,
                                         @Param("startTime") String startTime,
                                         @Param("endTime") String endTime);

    /**
     * 清理指定天数前的日志
     */
    int deleteOldLogs(@Param("beforeDate") String beforeDate);
}
