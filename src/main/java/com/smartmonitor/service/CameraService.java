package com.smartmonitor.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartmonitor.common.Result;
import com.smartmonitor.common.ResultCode;
import com.smartmonitor.entity.MonCamera;
import com.smartmonitor.entity.MonCameraGroup;
import com.smartmonitor.mapper.MonCameraGroupMapper;
import com.smartmonitor.mapper.MonCameraMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 摄像头管理服务
 */
@Service
public class CameraService {

    private static final Logger log = LoggerFactory.getLogger(CameraService.class);
    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final MonCameraMapper cameraMapper;
    private final MonCameraGroupMapper groupMapper;

    @Autowired
    public CameraService(MonCameraMapper cameraMapper, MonCameraGroupMapper groupMapper) {
        this.cameraMapper = cameraMapper;
        this.groupMapper = groupMapper;
    }

    /**
     * 分页查询摄像头
     */
    public IPage<MonCamera> getCameraPage(int pageNum, int pageSize,
                                          String keyword, Integer groupId,
                                          Integer status, Integer cameraType) {
        Page<MonCamera> page = new Page<>(pageNum, pageSize);
        return cameraMapper.selectCameraPage(page, keyword, groupId, status, cameraType);
    }

    /**
     * 查询所有启用的摄像头
     */
    public List<MonCamera> getEnabledCameras() {
        return cameraMapper.selectEnabledCameras();
    }

    /**
     * 查询所有摄像头（不分页）
     */
    public List<MonCamera> getAllCameras() {
        LambdaQueryWrapper<MonCamera> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MonCamera::getDeleted, 0)
                .orderByAsc(MonCamera::getSortOrder)
                .orderByDesc(MonCamera::getCreatedAt);
        return cameraMapper.selectList(wrapper);
    }

    /**
     * 根据ID查询
     */
    public MonCamera getCameraById(Integer id) {
        return cameraMapper.selectById(id);
    }

    /**
     * 添加摄像头
     */
    @Transactional
    public Result<MonCamera> addCamera(MonCamera camera) {
        // 参数校验
        if (camera.getCameraName() == null || camera.getCameraName().trim().isEmpty()) {
            return Result.fail("摄像头名称不能为空");
        }
        if (camera.getUrl() == null || camera.getUrl().trim().isEmpty()) {
            return Result.fail("连接地址不能为空");
        }

        // 生成唯一编码
        if (camera.getCameraCode() == null || camera.getCameraCode().trim().isEmpty()) {
            camera.setCameraCode("CAM_" + System.currentTimeMillis());
        }

        // 检查编码唯一性
        LambdaQueryWrapper<MonCamera> check = new LambdaQueryWrapper<>();
        check.eq(MonCamera::getCameraCode, camera.getCameraCode())
                .eq(MonCamera::getDeleted, 0);
        if (cameraMapper.selectCount(check) > 0) {
            return Result.fail("摄像头编码已存在");
        }

        // 设置默认值
        if (camera.getGroupId() == null) camera.setGroupId(1);
        if (camera.getCameraType() == null) camera.setCameraType(0);
        if (camera.getResolution() == null) camera.setResolution("1280x720");
        if (camera.getFps() == null) camera.setFps(25);
        if (camera.getStatus() == null) camera.setStatus(0);
        if (camera.getEnabled() == null) camera.setEnabled(1);
        if (camera.getRecording() == null) camera.setRecording(0);
        if (camera.getDeleted() == null) camera.setDeleted(0);
        if (camera.getSortOrder() == null) camera.setSortOrder(0);
        if (camera.getExtraConfig() == null) camera.setExtraConfig("{}");

        String now = LocalDateTime.now().format(DATETIME_FMT);
        camera.setCreatedAt(now);
        camera.setUpdatedAt(now);

        cameraMapper.insert(camera);
        log.info("摄像头已添加: {} ({})", camera.getCameraName(), camera.getCameraCode());
        return Result.ok("添加成功", camera);
    }

    /**
     * 更新摄像头
     */
    @Transactional
    public Result<Void> updateCamera(MonCamera camera) {
        if (camera.getId() == null) return Result.fail("ID不能为空");

        MonCamera existing = cameraMapper.selectById(camera.getId());
        if (existing == null) return Result.fail(ResultCode.DATA_NOT_FOUND);

        String now = LocalDateTime.now().format(DATETIME_FMT);
        camera.setUpdatedAt(now);
        cameraMapper.updateById(camera);

        log.info("摄像头已更新: id={}", camera.getId());
        return Result.ok();
    }

    /**
     * 删除摄像头
     */
    @Transactional
    public Result<Void> deleteCamera(Integer id) {
        MonCamera camera = cameraMapper.selectById(id);
        if (camera == null) return Result.fail(ResultCode.DATA_NOT_FOUND);

        String now = LocalDateTime.now().format(DATETIME_FMT);
        LambdaUpdateWrapper<MonCamera> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(MonCamera::getId, id)
                .set(MonCamera::getDeleted, 1)
                .set(MonCamera::getUpdatedAt, now);
        cameraMapper.update(null, wrapper);

        log.info("摄像头已删除: {} (id={})", camera.getCameraName(), id);
        return Result.ok();
    }

    /**
     * 更新摄像头在线状态
     */
    public void updateCameraStatus(Integer id, int status) {
        String now = LocalDateTime.now().format(DATETIME_FMT);
        LambdaUpdateWrapper<MonCamera> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(MonCamera::getId, id)
                .set(MonCamera::getStatus, status)
                .set(MonCamera::getUpdatedAt, now);
        if (status == 1) {
            wrapper.set(MonCamera::getLastOnlineAt, now);
        }
        cameraMapper.update(null, wrapper);
    }

    /**
     * 更新录像状态
     */
    public void updateRecordingStatus(Integer id, int recording) {
        LambdaUpdateWrapper<MonCamera> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(MonCamera::getId, id)
                .set(MonCamera::getRecording, recording);
        cameraMapper.update(null, wrapper);
    }

    /**
     * 更新截图路径
     */
    public void updateSnapshotUrl(Integer id, String path) {
        LambdaUpdateWrapper<MonCamera> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(MonCamera::getId, id)
                .set(MonCamera::getSnapshotUrl, path);
        cameraMapper.update(null, wrapper);
    }

    /**
     * 获取所有分组
     */
    public List<MonCameraGroup> getAllGroups() {
        LambdaQueryWrapper<MonCameraGroup> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MonCameraGroup::getDeleted, 0)
                .orderByAsc(MonCameraGroup::getSortOrder);
        return groupMapper.selectList(wrapper);
    }

    /**
     * 添加分组
     */
    public Result<MonCameraGroup> addGroup(String groupName) {
        if (groupName == null || groupName.trim().isEmpty()) {
            return Result.fail("分组名称不能为空");
        }

        MonCameraGroup group = new MonCameraGroup();
        group.setGroupName(groupName.trim());
        group.setParentId(0);
        group.setSortOrder(0);
        group.setDeleted(0);

        String now = LocalDateTime.now().format(DATETIME_FMT);
        group.setCreatedAt(now);
        group.setUpdatedAt(now);

        groupMapper.insert(group);
        return Result.ok("分组添加成功", group);
    }

    /**
     * 统计
     */
    public Map<String, Long> getCameraStats() {
        Map<String, Long> stats = new HashMap<>();
        LambdaQueryWrapper<MonCamera> baseWrapper = new LambdaQueryWrapper<>();
        baseWrapper.eq(MonCamera::getDeleted, 0).eq(MonCamera::getEnabled, 1);

        stats.put("total", cameraMapper.selectCount(new LambdaQueryWrapper<MonCamera>()
                .eq(MonCamera::getDeleted, 0).eq(MonCamera::getEnabled, 1)));

        stats.put("online", cameraMapper.selectCount(new LambdaQueryWrapper<MonCamera>()
                .eq(MonCamera::getDeleted, 0).eq(MonCamera::getEnabled, 1)
                .eq(MonCamera::getStatus, 1)));

        stats.put("offline", cameraMapper.selectCount(new LambdaQueryWrapper<MonCamera>()
                .eq(MonCamera::getDeleted, 0).eq(MonCamera::getEnabled, 1)
                .eq(MonCamera::getStatus, 0)));

        stats.put("recording", cameraMapper.selectCount(new LambdaQueryWrapper<MonCamera>()
                .eq(MonCamera::getDeleted, 0).eq(MonCamera::getRecording, 1)));

        return stats;
    }
}