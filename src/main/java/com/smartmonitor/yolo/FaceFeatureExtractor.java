package com.smartmonitor.yolo;

import org.bytedeco.javacpp.indexer.FloatIndexer;
import org.bytedeco.javacpp.indexer.UByteIndexer;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.Scalar;
import org.bytedeco.opencv.opencv_core.Size;
import org.bytedeco.opencv.opencv_dnn.Net;

import static org.bytedeco.opencv.global.opencv_core.BORDER_DEFAULT;
import static org.bytedeco.opencv.global.opencv_core.CV_32F;
import static org.bytedeco.opencv.global.opencv_dnn.*;
import static org.bytedeco.opencv.global.opencv_imgproc.*;

public class FaceFeatureExtractor implements AutoCloseable {

    public enum Mode {
        DEEP_LEARNING,
        HOG_HISTOGRAM
    }

    private final Mode mode;
    private Net featureNet;

    private static final int DL_INPUT_SIZE = 112;
    private static final int HOG_INPUT_SIZE = 128;

    /**
     * 深度学习模式
     */
    public FaceFeatureExtractor(String modelPath) {
        this.mode = Mode.DEEP_LEARNING;
        System.out.println("[FeatureExtractor] 加载深度特征模型: " + modelPath);
        this.featureNet = readNetFromONNX(modelPath);
        if (featureNet.empty()) {
            throw new RuntimeException("特征模型加载失败: " + modelPath);
        }
        featureNet.setPreferableBackend(DNN_BACKEND_OPENCV);
        featureNet.setPreferableTarget(DNN_TARGET_CPU);
        System.out.println("[FeatureExtractor] 模型加载成功");
    }

    /**
     * HOG模式
     */
    public FaceFeatureExtractor() {
        this.mode = Mode.HOG_HISTOGRAM;
        System.out.println("[FeatureExtractor] 使用HOG+LBP混合特征模式");
    }

    /**
     * 提取人脸特征向量
     */
    public float[] extractFeature(Mat faceMat) {
        if (faceMat == null || faceMat.empty()) {
            throw new IllegalArgumentException("人脸图像为空");
        }
        switch (mode) {
            case DEEP_LEARNING:
                return extractDeepFeature(faceMat);
            case HOG_HISTOGRAM:
                return extractHogHistogramFeature(faceMat);
            default:
                throw new IllegalStateException("未知模式");
        }
    }

    // ===================== 深度学习特征提取（完整修复版）=====================

    /**
     * 深度学习特征提取
     * 修复: 正确处理多维输出Mat，避免索引越界
     */
    private float[] extractDeepFeature(Mat faceMat) {
        Mat resized = new Mat();
        Mat blob = null;
        Mat output = null;

        try {
            // Step1: 预处理 resize
            resize(faceMat, resized, new Size(DL_INPUT_SIZE, DL_INPUT_SIZE));

            // Step2: 转blob
            blob = blobFromImage(
                    resized,
                    1.0 / 127.5,
                    new Size(DL_INPUT_SIZE, DL_INPUT_SIZE),
                    new Scalar(127.5, 127.5, 127.5, 0),
                    true,   // swapRB: BGR->RGB
                    false,  // crop
                    CV_32F
            );

            // Step3: 推理
            featureNet.setInput(blob);
            output = featureNet.forward();

            // ✅ Step4: 打印输出维度信息（调试用）
            printMatInfo("模型输出", output);

            // ✅ Step5: 正确提取特征向量
            float[] feature = extractFeatureFromOutput(output);

            System.out.printf("[FeatureExtractor] 特征维度: %d%n", feature.length);

            return l2Normalize(feature);

        } finally {
            // 确保资源释放
            if (resized != null) resized.release();
            if (blob != null) blob.release();
            if (output != null) output.release();
        }
    }

    /**
     * ✅ 核心修复: 从模型输出Mat中正确提取特征向量
     * 处理各种输出维度情况
     */
    private float[] extractFeatureFromOutput(Mat output) {
        int dims = output.dims();
        System.out.printf("[FeatureExtractor] 输出dims=%d, type=%d%n", dims, output.type());

        // 确保输出类型是 CV_32F
        Mat floatOutput = new Mat();
        try {
            if (output.type() != CV_32F) {
                output.convertTo(floatOutput, CV_32F);
            } else {
                floatOutput = output;
            }

            // 根据维度选择提取方式
            if (dims == 2) {
                // 输出形状: [1, featureLen] 最常见
                return extractFrom2D(floatOutput);

            } else if (dims == 3) {
                // 输出形状: [1, 1, featureLen] 或 [1, featureLen, 1]
                return extractFrom3D(floatOutput);

            } else if (dims == 4) {
                // 输出形状: [1, featureLen, 1, 1]
                return extractFrom4D(floatOutput);

            } else {
                // 通用方案: reshape为1D再提取
                return extractByReshape(floatOutput);
            }
        } finally {
            if (floatOutput != output && floatOutput != null) {
                floatOutput.release();
            }
        }
    }

    /**
     * 从2D输出提取: [1, featureLen]
     */
    private float[] extractFrom2D(Mat output) {
        int rows = output.rows(); // 通常为1
        int cols = output.cols(); // 特征维度

        System.out.printf("[FeatureExtractor] 2D输出: [%d, %d]%n", rows, cols);

        FloatIndexer indexer = (FloatIndexer) output.createIndexer();
        float[] feature = new float[cols];
        try {
            for (int i = 0; i < cols; i++) {
                // ✅ 使用 (row, col) 二维索引
                feature[i] = indexer.get(0, i);
            }
        } finally {
            indexer.release();
        }
        return feature;
    }

    /**
     * 从3D输出提取: [1, featureLen, 1] 或 [1, 1, featureLen]
     */
    private float[] extractFrom3D(Mat output) {
        int d0 = output.size(0);
        int d1 = output.size(1);
        int d2 = output.size(2);

        System.out.printf("[FeatureExtractor] 3D输出: [%d, %d, %d]%n", d0, d1, d2);

        // 找到最大维度作为特征长度
        int featureLen;
        FloatIndexer indexer = (FloatIndexer) output.createIndexer();
        float[] feature;

        try {
            if (d2 == 1) {
                // [1, featureLen, 1]
                featureLen = d1;
                feature = new float[featureLen];
                for (int i = 0; i < featureLen; i++) {
                    feature[i] = indexer.get(0, i, 0);
                }
            } else if (d1 == 1) {
                // [1, 1, featureLen]
                featureLen = d2;
                feature = new float[featureLen];
                for (int i = 0; i < featureLen; i++) {
                    feature[i] = indexer.get(0, 0, i);
                }
            } else {
                // 其他情况用reshape
                feature = extractByReshape(output);
            }
        } finally {
            indexer.release();
        }

        return feature;
    }

    /**
     * 从4D输出提取: [1, featureLen, 1, 1]
     */
    private float[] extractFrom4D(Mat output) {
        int d0 = output.size(0);
        int d1 = output.size(1);
        int d2 = output.size(2);
        int d3 = output.size(3);

        System.out.printf("[FeatureExtractor] 4D输出: [%d, %d, %d, %d]%n", d0, d1, d2, d3);

        int featureLen = d1;
        FloatIndexer indexer = (FloatIndexer) output.createIndexer();
        float[] feature = new float[featureLen];

        try {
            for (int i = 0; i < featureLen; i++) {
                feature[i] = indexer.get(0, i, 0, 0);
            }
        } finally {
            indexer.release();
        }

        return feature;
    }

    /**
     * ✅ 通用方案: reshape为行向量后提取
     * 适用于任意维度输出
     */
    private float[] extractByReshape(Mat output) {
        // 计算总元素数
        long total = output.total();
        System.out.printf("[FeatureExtractor] reshape提取, total=%d%n", total);

        // reshape为 [1, total] 的2D矩阵
        Mat reshaped = output.reshape(1, 1);

        int featureLen = reshaped.cols();
        FloatIndexer indexer = (FloatIndexer) reshaped.createIndexer();
        float[] feature = new float[featureLen];

        try {
            for (int i = 0; i < featureLen; i++) {
                // ✅ 使用二维索引 (0, i)
                feature[i] = indexer.get(0, i);
            }
        } finally {
            indexer.release();
            reshaped.release();
        }

        return feature;
    }

    /**
     * 打印Mat信息（调试用）
     */
    private void printMatInfo(String name, Mat mat) {
        System.out.printf("[MatInfo] %s: dims=%d, total=%d, type=%d%n",
                name, mat.dims(), mat.total(), mat.type());

        StringBuilder shape = new StringBuilder("[");
        for (int i = 0; i < mat.dims(); i++) {
            shape.append(mat.size(i));
            if (i < mat.dims() - 1) shape.append(", ");
        }
        shape.append("]");
        System.out.printf("[MatInfo] %s shape: %s%n", name, shape);
    }

    // ===================== HOG + LBP 特征提取 =====================

    private float[] extractHogHistogramFeature(Mat faceMat) {
        Mat resized = new Mat();
        Mat gray = new Mat();

        try {
            resize(faceMat, resized, new Size(HOG_INPUT_SIZE, HOG_INPUT_SIZE));
            cvtColor(resized, gray, COLOR_BGR2GRAY);

            float[] hogFeature   = extractHOG(gray);
            float[] lbpFeature   = extractLBP(gray);
            float[] colorFeature = extractColorHistogram(resized);

            return l2Normalize(concatFeatures(hogFeature, lbpFeature, colorFeature));
        } finally {
            resized.release();
            gray.release();
        }
    }

    private float[] extractHOG(Mat grayMat) {
        int cellSize = 8;
        int numBins = 9;
        int rows = grayMat.rows() / cellSize;
        int cols = grayMat.cols() / cellSize;
        float[] hogFeature = new float[rows * cols * numBins];

        Mat gradX = new Mat();
        Mat gradY = new Mat();

        try {
            Sobel(grayMat, gradX, CV_32F, 1, 0, 3, 1, 0, BORDER_DEFAULT);
            Sobel(grayMat, gradY, CV_32F, 0, 1, 3, 1, 0, BORDER_DEFAULT);

            FloatIndexer gxIdx = (FloatIndexer) gradX.createIndexer();
            FloatIndexer gyIdx = (FloatIndexer) gradY.createIndexer();

            int featIdx = 0;
            try {
                for (int r = 0; r < rows; r++) {
                    for (int c = 0; c < cols; c++) {
                        float[] binVotes = new float[numBins];
                        for (int dy = 0; dy < cellSize; dy++) {
                            for (int dx = 0; dx < cellSize; dx++) {
                                int pr = r * cellSize + dy;
                                int pc = c * cellSize + dx;
                                float gx = gxIdx.get(pr, pc);
                                float gy = gyIdx.get(pr, pc);
                                double mag = Math.sqrt(gx * gx + gy * gy);
                                double ang = (Math.toDegrees(Math.atan2(gy, gx)) + 180) % 180;
                                binVotes[(int) (ang / 180.0 * numBins) % numBins] += mag;
                            }
                        }
                        System.arraycopy(binVotes, 0, hogFeature, featIdx, numBins);
                        featIdx += numBins;
                    }
                }
            } finally {
                gxIdx.release();
                gyIdx.release();
            }
        } finally {
            gradX.release();
            gradY.release();
        }

        return hogFeature;
    }

    private float[] extractLBP(Mat grayMat) {
        int[] histogram = new int[256];
        UByteIndexer indexer = (UByteIndexer) grayMat.createIndexer();

        int rows = grayMat.rows();
        int cols = grayMat.cols();
        int[] dx = {1, 1, 0, -1, -1, -1, 0, 1};
        int[] dy = {0, -1, -1, -1, 0, 1, 1, 1};

        try {
            for (int r = 1; r < rows - 1; r++) {
                for (int c = 1; c < cols - 1; c++) {
                    int center = indexer.get(r, c);
                    int lbpValue = 0;
                    for (int k = 0; k < 8; k++) {
                        if (indexer.get(r + dy[k], c + dx[k]) >= center) {
                            lbpValue |= (1 << k);
                        }
                    }
                    histogram[lbpValue]++;
                }
            }
        } finally {
            indexer.release();
        }

        float[] result = new float[256];
        int total = (rows - 2) * (cols - 2);
        for (int i = 0; i < 256; i++) {
            result[i] = total > 0 ? (float) histogram[i] / total : 0f;
        }
        return result;
    }

    private float[] extractColorHistogram(Mat bgrMat) {
        Mat hsv = new Mat();
        try {
            cvtColor(bgrMat, hsv, COLOR_BGR2HSV);

            int hBins = 30, sBins = 32;
            float[] feature = new float[hBins + sBins];
            UByteIndexer indexer = (UByteIndexer) hsv.createIndexer();

            int rows = hsv.rows();
            int cols = hsv.cols();
            int total = rows * cols;

            try {
                for (int r = 0; r < rows; r++) {
                    for (int c = 0; c < cols; c++) {
                        int h = indexer.get(r, c, 0);
                        int s = indexer.get(r, c, 1);
                        feature[Math.min((int) (h / 180.0 * hBins), hBins - 1)]++;
                        feature[hBins + Math.min((int) (s / 255.0 * sBins), sBins - 1)]++;
                    }
                }
            } finally {
                indexer.release();
            }

            for (int i = 0; i < feature.length; i++) {
                feature[i] /= total;
            }
            return feature;
        } finally {
            hsv.release();
        }
    }

    // ===================== 工具方法 =====================

    private float[] concatFeatures(float[]... features) {
        int totalLen = 0;
        for (float[] f : features) totalLen += f.length;
        float[] result = new float[totalLen];
        int offset = 0;
        for (float[] f : features) {
            System.arraycopy(f, 0, result, offset, f.length);
            offset += f.length;
        }
        return result;
    }

    private float[] l2Normalize(float[] feature) {
        double norm = 0;
        for (float v : feature) norm += v * v;
        norm = Math.sqrt(norm);
        if (norm == 0) return feature;
        float[] result = new float[feature.length];
        for (int i = 0; i < feature.length; i++) {
            result[i] = (float) (feature[i] / norm);
        }
        return result;
    }

    @Override
    public void close() {
        if (featureNet != null) {
            featureNet.close();
        }
    }
}