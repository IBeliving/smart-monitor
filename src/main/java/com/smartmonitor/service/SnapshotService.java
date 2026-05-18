package com.smartmonitor.service;

import com.smartmonitor.config.AppConfig;
import com.smartmonitor.entity.MonCamera;
import com.smartmonitor.util.DateTimeUtil;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.image.WritableImage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 截图服务
 */
@Service
public class SnapshotService {

    private static final Logger log = LoggerFactory.getLogger(SnapshotService.class);

    private final VideoStreamService videoStreamService;
    private final CameraService cameraService;
    private final AppConfig appConfig;

    @Autowired
    public SnapshotService(VideoStreamService videoStreamService,
                           CameraService cameraService,
                           AppConfig appConfig) {
        this.videoStreamService = videoStreamService;
        this.cameraService = cameraService;
        this.appConfig = appConfig;
    }

    /**
     * 对指定摄像头截图
     */
    public String capture(Integer cameraId) {
        VideoStreamTask task = videoStreamService.getActiveTask(cameraId);
        if (task == null || !task.connectedProperty().get()) {
            log.warn("摄像头未连接，无法截图: id={}", cameraId);
            return null;
        }

        String saveDir = appConfig.getSnapshot().getSaveDir();
        String path = task.captureSnapshot(saveDir);

        if (path != null) {
            cameraService.updateSnapshotUrl(cameraId, path);
            log.info("截图成功: {} → {}", task.getCamera().getCameraName(), path);
        }

        return path;
    }

    public String captureWithImage(Integer cameraId, WritableImage image) {
        if (image == null) {
            log.error("截图失败：图像为空");
            return null;
        }

        try {
            // 获取截图保存路径
            String basePath = appConfig.getSnapshot().getSaveDir();
            File dir = new File(basePath);
            if (!dir.exists()) {
                dir.mkdirs();
            }

            // 生成文件名
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
            String filename = String.format("camera_%d_%s.png", cameraId, timestamp);
            File file = new File(dir, filename);

            // 保存图片
            BufferedImage bufferedImage = SwingFXUtils.fromFXImage(image, null);
            ImageIO.write(bufferedImage, "png", file);

            log.info("截图成功保存: {}", file.getAbsolutePath());
            return file.getAbsolutePath();

        } catch (Exception e) {
            log.error("截图失败", e);
            return null;
        }
    }
}