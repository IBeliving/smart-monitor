package com.smartmonitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartmonitor.entity.MonCamera;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 摄像头 Mapper
 */
@Mapper
public interface MonCameraMapper extends BaseMapper<MonCamera> {

    /**
     * 分页查询摄像头（带分组名称、可筛选）
     */
    IPage<MonCamera> selectCameraPage(Page<MonCamera> page,
                                      @Param("keyword") String keyword,
                                      @Param("groupId") Integer groupId,
                                      @Param("status") Integer status,
                                      @Param("cameraType") Integer cameraType);

    /**
     * 查询所有启用的摄像头（带分组名称）
     */
    List<MonCamera> selectEnabledCameras();

    /**
     * 按分组统计摄像头数量
     */
    List<MonCamera> selectCameraCountByGroup();
}
