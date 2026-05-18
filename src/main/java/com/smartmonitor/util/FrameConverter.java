package com.smartmonitor.util;

import com.smartmonitor.yolo.FaceCompareService;
import jakarta.annotation.Resource;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import org.bytedeco.javacv.Frame;
import org.bytedeco.javacv.Java2DFrameConverter;
import org.bytedeco.javacv.OpenCVFrameConverter;
import org.bytedeco.opencv.opencv_core.Mat;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * JavaCV Frame ↔ JavaFX Image 转换工具
 */
public class FrameConverter {

    private final Java2DFrameConverter java2DConverter = new Java2DFrameConverter();

    /** OpenCV帧转换器 */
    private final OpenCVFrameConverter.ToMat converter = new OpenCVFrameConverter.ToMat();

    /**
     * Frame → JavaFX WritableImage
     */
    public WritableImage frameToFxImage(Frame frame) {
        if (frame == null || frame.image == null) return null;
        BufferedImage bi = java2DConverter.getBufferedImage(frame);
        if (bi == null) return null;
        return bufferedImageToFx(bi);
    }

    /**
     * Frame → JavaFX WritableImage（复用已有WritableImage减少GC）
     */
    public WritableImage frameToFxImage(Frame frame, WritableImage reuse) {
        if (frame == null || frame.image == null) return null;
        BufferedImage bi = java2DConverter.getBufferedImage(frame);
        if (bi == null) return null;
        return bufferedImageToFx(bi, reuse);
    }

    /**
     * BufferedImage → WritableImage
     */
    public static WritableImage bufferedImageToFx(BufferedImage bi) {
        return bufferedImageToFx(bi, null);
    }

    /**
     * BufferedImage → WritableImage（可复用）
     */
    public static WritableImage bufferedImageToFx(BufferedImage bi, WritableImage reuse) {
        int w = bi.getWidth();
        int h = bi.getHeight();

        WritableImage wi = (reuse != null && (int) reuse.getWidth() == w
                && (int) reuse.getHeight() == h) ? reuse : new WritableImage(w, h);

        PixelWriter pw = wi.getPixelWriter();
        int[] pixels = new int[w * h];
        bi.getRGB(0, 0, w, h, pixels, 0, w);
        pw.setPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), pixels, 0, w);

        return wi;
    }

    /**
     * 保存帧为图片
     */
    public String saveSnapshot(Frame frame, String dir, String prefix) {
        if (frame == null || frame.image == null) return null;
        Frame clone = frame.clone();
        BufferedImage bi = java2DConverter.getBufferedImage(frame);
        if (bi == null) return null;

        File dirFile = new File(dir);
        if (!dirFile.exists()) dirFile.mkdirs();

        String filename = prefix + "_" + System.currentTimeMillis() + ".jpg";
        File file = new File(dirFile, filename);

        try {
            // 保存人脸截图
            boolean snapshot = saveFaceSnapshot(clone, dir, prefix + "_face");
            if (snapshot) {
                ImageIO.write(bi, "jpg", file);
            }
            return file.getAbsolutePath();
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * 人脸截图
     */
    public boolean saveFaceSnapshot(Frame frame, String dir, String prefix) {
        // 转换为OpenCV Mat格式
        Mat mat = converter.convert(frame);

        if (mat == null || mat.empty()) {
            return false;
        }
        FaceCompareService faceCompareService = SpringContextHolder.getBean("faceCompareService");
        return faceCompareService.detectAndCropFace(mat, dir + "/" + prefix + "_" + System.currentTimeMillis() + ".jpg");
    }

    public void close() {
        // Java2DFrameConverter 无需显式关闭
    }
}