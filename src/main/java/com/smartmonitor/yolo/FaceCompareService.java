package com.smartmonitor.yolo;

import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.Rect;
import org.bytedeco.opencv.opencv_core.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import static org.bytedeco.opencv.global.opencv_core.addWeighted;
import static org.bytedeco.opencv.global.opencv_imgcodecs.imread;
import static org.bytedeco.opencv.global.opencv_imgproc.*;

/**
 * 人脸对比主服务（优化版：先裁剪人脸再对比）
 */
@Service
public class FaceCompareService implements AutoCloseable {

    private static final Logger logger = LoggerFactory.getLogger(FaceCompareService.class);

    private final FaceDetector detector;
    private final FaceFeatureExtractor extractor;

    // ====================== 模型文件路径（放在 resources 下） ======================
    private static final String YOLO_MODEL_PATH = "models/yolov8n-face-lindevs.onnx"; // 你的实际路径
    private static final String FEATURE_MODEL_PATH = "models/face_feature.onnx"; // 你的实际路径

    /** 判断阈值 */
    private static final double SIMILARITY_THRESHOLD = 75.0;
    /** 人脸裁剪边距扩展比例 */
    private static final float FACE_PADDING = 0.1f;
    /** 对齐后的人脸统一尺寸 */
    private static final int ALIGNED_FACE_SIZE = 128;

    /** 记录临时文件，用于关闭时清理 */
    private final List<Path> tempFiles = new ArrayList<>();

    public FaceCompareService() throws IOException {
        // 1. 获取资源文件的绝对路径（兼容开发环境 + jar 包）
        // 从 JAR 内提取模型到临时目录
        String yoloModelRealPath = extractModelToTemp(YOLO_MODEL_PATH);
        String featureModelRealPath = extractModelToTemp(FEATURE_MODEL_PATH);

        // 2. 初始化模型
        this.detector = new FaceDetector(yoloModelRealPath);
        this.extractor = new FaceFeatureExtractor(featureModelRealPath);

        logger.info("人脸识别服务初始化成功，模型已加载");
    }

    /**
     * 将 ClassPath 内的模型文件提取到系统临时目录
     * 兼容：开发环境 / 普通 jar / Spring Boot nested jar
     *
     * @param resourcePath classpath 相对路径
     * @return 提取后的绝对路径字符串
     */
    private String extractModelToTemp(String resourcePath) throws IOException {
        ClassPathResource resource = new ClassPathResource(resourcePath);

        if (!resource.exists()) {
            throw new FileNotFoundException("模型文件不存在: " + resourcePath);
        }

        // 取文件名作为临时文件名前缀/后缀
        String fileName = Paths.get(resourcePath).getFileName().toString();
        // 例: yolov8n-face-lindevs.onnx -> prefix=yolov8n-face-lindevs  suffix=.onnx
        int dotIndex = fileName.lastIndexOf('.');
        String prefix = dotIndex > 0 ? fileName.substring(0, dotIndex) : fileName;
        String suffix = dotIndex > 0 ? fileName.substring(dotIndex) : ".tmp";

        // 先尝试直接获取文件（开发环境 / 非嵌套 jar）
        try {
            File file = resource.getFile();
            logger.info("模型文件直接加载: {}", file.getAbsolutePath());
            return file.getAbsolutePath();
        } catch (FileNotFoundException | IllegalStateException e) {
            // JAR 包内，需要提取到临时文件
            logger.info("检测到 JAR 环境，提取模型文件到临时目录: {}", fileName);
        }

        // 创建临时文件
        Path tempFile = Files.createTempFile(prefix + "-", suffix);
        tempFiles.add(tempFile); // 记录，供关闭时清理

        // 流式复制（支持任意大小模型）
        try (InputStream in = resource.getInputStream()) {
            Files.copy(in, tempFile, StandardCopyOption.REPLACE_EXISTING);
        }

        long sizeMB = Files.size(tempFile) / 1024 / 1024;
        logger.info("模型已提取到临时文件: {} ({}MB)", tempFile.toAbsolutePath(), sizeMB);

        return tempFile.toAbsolutePath().toString();
    }

    /**
     * 对比两张图像中的人脸相似度
     */
    public FaceCompareResult compare(String imagePath1, String imagePath2) {
        System.out.println("\n========== 开始人脸对比 ==========");

        Mat img1 = imread(imagePath1);
        Mat img2 = imread(imagePath2);

        if (img1.empty()) {
            return FaceCompareResult.error("图像读取失败: " + imagePath1);
        }
        if (img2.empty()) {
            return FaceCompareResult.error("图像读取失败: " + imagePath2);
        }
        logger.info("图像1: {} ({}, {})", imagePath1, img1.cols(), img1.rows());
        logger.info("图像2: {} ({}, {})", imagePath2, img2.cols(), img2.rows());
        try {
            return doCompare(img1, img2);
        } finally {
            img1.release();
            img2.release();
        }
    }

    /**
     * 识别人脸, 并裁剪人脸区域（带边距）截图保存
     */
    public boolean detectAndCropFace(Mat img, String imagePath) {
        try {
            logger.info("\n[Step1] YOLO人脸检测...");

            List<FaceDetection> faces = detector.detect(img);

            if (faces.isEmpty()) {
                return false;
            }

            FaceDetection bestFace = getBestFace(faces);

            logger.info("\n[Step2] 裁剪人脸区域...");

            Mat rawFace = cropFaceWithPadding(img, bestFace, FACE_PADDING);
            logger.info("人脸裁剪尺寸: {}x{}", rawFace.cols(), rawFace.rows());

            saveDebugImage(rawFace, imagePath);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
    /**
     * 核心对比流程
     */
    private FaceCompareResult doCompare(Mat img1, Mat img2) {

        // ==================== Step1: 人脸检测 ====================
        logger.info("\n[Step1] YOLO人脸检测...");

        List<FaceDetection> faces1 = detector.detect(img1);
        List<FaceDetection> faces2 = detector.detect(img2);

        if (faces1.isEmpty()) {
            return FaceCompareResult.error("图像1中未检测到人脸");
        }
        if (faces2.isEmpty()) {
            return FaceCompareResult.error("图像2中未检测到人脸");
        }

        FaceDetection bestFace1 = getBestFace(faces1);
        FaceDetection bestFace2 = getBestFace(faces2);

        logger.info("图像1: 检测到{}张人脸，选取置信度最高: {:.3f} {}", faces1.size(), bestFace1.getConfidence(), bestFace1);
        logger.info("图像2: 检测到{}张人脸，选取置信度最高: {:.3f} {}", faces2.size(), bestFace2.getConfidence(), bestFace2);

        // ==================== Step2: 裁剪人脸 ====================
        logger.info("\n[Step2] 裁剪人脸区域...");

        Mat rawFace1 = null;
        Mat rawFace2 = null;
        Mat alignedFace1 = null;
        Mat alignedFace2 = null;

        try {
            // 带边距裁剪
            rawFace1 = cropFaceWithPadding(img1, bestFace1, FACE_PADDING);
            rawFace2 = cropFaceWithPadding(img2, bestFace2, FACE_PADDING);

            logger.info("人脸1裁剪尺寸: {}x{}", rawFace1.cols(), rawFace1.rows());
            logger.info("人脸2裁剪尺寸: {}x{}", rawFace2.cols(), rawFace2.rows());


            // 保存裁剪结果（可选调试用）
//            saveDebugImage(rawFace1, "D://debug_face1.jpg");
//            saveDebugImage(rawFace2, "D://debug_face2.jpg");

            // ==================== Step3: 对齐归一化 ====================
            logger.info("\n[Step3] 人脸对齐归一化...");

            alignedFace1 = alignFace(rawFace1);
            alignedFace2 = alignFace(rawFace2);

            logger.info("  对齐后尺寸: {}x{}", alignedFace1.cols(), alignedFace1.rows());


            // ==================== Step4: 特征提取 ====================
            logger.info("\n[Step4] 提取人脸特征...");

            float[] feature1 = extractor.extractFeature(alignedFace1);
            float[] feature2 = extractor.extractFeature(alignedFace2);

            logger.info("特征维度: {}", feature1.length);

            // ==================== Step5: 相似度计算 ====================
            logger.info("\n[Step5] 计算相似度...");
            double cosineSim =
                    FaceSimilarityCalculator.cosineSimilarity(feature1, feature2) * 100;
            logger.info("  余弦相似度: {:.2f}%%", cosineSim);
            double euclideanSim =
                    FaceSimilarityCalculator.euclideanSimilarity(feature1, feature2) * 100;
            logger.info("  欧氏相似度: {:.2f}%%", euclideanSim);
            double comprehensive =
                    FaceSimilarityCalculator.comprehensiveSimilarity(feature1, feature2) * 100;
            logger.info("  综合相似度: {:.2f}%%", comprehensive);

            // ==================== 构建结果 ====================
            FaceCompareResult result = new FaceCompareResult();
            result.setSuccess(true);
            result.setFace1Detection(bestFace1);
            result.setFace2Detection(bestFace2);
            result.setFeature1(feature1);
            result.setFeature2(feature2);
            result.setCosineSimilarity(cosineSim);
            result.setEuclideanSimilarity(euclideanSim);
            result.setComprehensiveSimilarity(comprehensive);
            result.setThreshold(SIMILARITY_THRESHOLD);
            result.setSamePerson(comprehensive >= SIMILARITY_THRESHOLD);

            return result;

        } finally {
            // 确保释放所有临时Mat
            releaseMat(rawFace1);
            releaseMat(rawFace2);
            releaseMat(alignedFace1);
            releaseMat(alignedFace2);
        }
    }

    /**
     * 带边距的人脸裁剪
     *
     * @param image     原始图像
     * @param detection 检测结果
     * @param padding   边距扩展比例 (0.1 = 10%)
     * @return 裁剪后的人脸Mat（新Mat，需手动释放）
     */
    private Mat cropFaceWithPadding(Mat image, FaceDetection detection, float padding) {
        int imgH = image.rows();
        int imgW = image.cols();

        int faceW = detection.getWidth();
        int faceH = detection.getHeight();

        // 计算扩展边距
        int padW = (int) (faceW * padding);
        int padH = (int) (faceH * padding);

        // 边界安全检查
        int x1 = Math.max(0, detection.getX() - padW);
        int y1 = Math.max(0, detection.getY() - padH);
        int x2 = Math.min(imgW, detection.getX() + faceW + padW);
        int y2 = Math.min(imgH, detection.getY() + faceH + padH);

        int cropW = x2 - x1;
        int cropH = y2 - y1;

        if (cropW <= 0 || cropH <= 0) {
            throw new RuntimeException("人脸裁剪区域无效: x1=" + x1
                    + " y1=" + y1 + " x2=" + x2 + " y2=" + y2);
        }

        // 裁剪并克隆（避免ROI共享内存问题）
        Rect roi = new Rect(x1, y1, cropW, cropH);
        Mat cropped = new Mat(image, roi).clone();
        roi.close();

        return cropped;
    }

    /**
     * 人脸对齐归一化
     * 统一尺寸 + 直方图均衡化（增强光照鲁棒性）
     *
     * @param faceMat 裁剪的人脸图像
     * @return 对齐后的人脸Mat（新Mat，需手动释放）
     */
    private Mat alignFace(Mat faceMat) {
        Mat aligned = new Mat();

        // 1. 统一尺寸
        resize(faceMat, aligned,
                new Size(ALIGNED_FACE_SIZE, ALIGNED_FACE_SIZE), 0, 0, INTER_CUBIC);

        // 2. 直方图均衡化（增强光照鲁棒性）
        Mat gray = new Mat();
        Mat equalizedGray = new Mat();
        cvtColor(aligned, gray, COLOR_BGR2GRAY);
        equalizeHist(gray, equalizedGray);

        // 3. 将均衡化灰度图合并回BGR（保留颜色信息）
        Mat equalizedBGR = new Mat();
        cvtColor(equalizedGray, equalizedBGR, COLOR_GRAY2BGR);

        // 4. 加权融合: 原图60% + 均衡化40%
        Mat result = new Mat();
        addWeighted(aligned, 0.6, equalizedBGR, 0.4, 0, result);

        // 释放中间Mat
        gray.release();
        equalizedGray.release();
        equalizedBGR.release();
        aligned.release();

        return result;
    }

    /**
     * 获取置信度最高的人脸
     */
    private FaceDetection getBestFace(List<FaceDetection> faces) {
        return faces.stream()
                .max((a, b) -> Float.compare(a.getConfidence(), b.getConfidence()))
                .orElse(faces.get(0));
    }

    /**
     * 安全释放Mat
     */
    private void releaseMat(Mat mat) {
        if (mat != null && !mat.isNull()) {
            mat.release();
        }
    }

    /**
     * 保存调试图像（可选）
     */
    private void saveDebugImage(Mat mat, String path) {
        org.bytedeco.opencv.global.opencv_imgcodecs.imwrite(path, mat);
        System.out.println("  [Debug] 已保存: " + path);
    }

    @Override
    public void close() throws Exception {
        if (detector != null) detector.close();
        if (extractor != null) extractor.close();

        // 清理临时模型文件
        for (Path tempFile : tempFiles) {
            try {
                Files.deleteIfExists(tempFile);
                logger.info("临时模型文件已清理: {}", tempFile);
            } catch (IOException e) {
                logger.warn("临时模型文件清理失败: {}", tempFile, e);
            }
        }
    }
}