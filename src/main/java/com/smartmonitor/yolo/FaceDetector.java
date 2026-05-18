package com.smartmonitor.yolo;

import org.bytedeco.javacpp.FloatPointer;
import org.bytedeco.javacpp.IntPointer;
import org.bytedeco.javacpp.indexer.FloatIndexer;
import org.bytedeco.opencv.opencv_core.*;
import org.bytedeco.opencv.opencv_dnn.Net;

import java.util.ArrayList;
import java.util.List;

import static org.bytedeco.opencv.global.opencv_core.CV_32F;
import static org.bytedeco.opencv.global.opencv_dnn.*;

/**
 * 基于YOLO的人脸检测器
 */
public class FaceDetector implements AutoCloseable {

    /** YOLO模型网络 */
    private final Net net;
    /** 输入尺寸 */
    private static final int INPUT_SIZE = 640;
    /** 置信度阈值 */
    private static final float CONF_THRESHOLD = 0.5f;
    /** NMS阈值 */
    private static final float NMS_THRESHOLD = 0.4f;

    /**
     * 构造函数 - 加载ONNX模型
     *
     * @param modelPath YOLO人脸检测模型路径 (yolov8n-face.onnx)
     */
    public FaceDetector(String modelPath) {
        System.out.println("[FaceDetector] 正在加载模型: " + modelPath);
        this.net = readNetFromONNX(modelPath);

        if (net.empty()) {
            throw new RuntimeException("模型加载失败: " + modelPath);
        }

        // 设置推理后端 - 优先GPU
        net.setPreferableBackend(DNN_BACKEND_OPENCV);
        net.setPreferableTarget(DNN_TARGET_CPU);

        System.out.println("[FaceDetector] 模型加载成功");
    }

    /**
     * 检测图像中的所有人脸
     *
     * @param image 输入图像 BGR格式
     * @return 检测到的人脸列表
     */
    public List<FaceDetection> detect(Mat image) {
        int imgHeight = image.rows();
        int imgWidth = image.cols();

        // 图像预处理 -> blob
        Mat blob = blobFromImage(
                image,
                1.0 / 255.0,          // 归一化因子
                new Size(INPUT_SIZE, INPUT_SIZE),  // 输入尺寸
                new Scalar(0, 0, 0, 0), // 均值
                true,                  // swapRB: BGR->RGB
                false,                 // crop
                CV_32F
        );

        // 前向推理
        net.setInput(blob);
        MatVector outputBlobs = new MatVector();
        net.forward(outputBlobs, getOutputLayerNames());

        // 解析输出
        List<FaceDetection> detections = parseOutput(
                outputBlobs, imgWidth, imgHeight
        );

        // 释放blob
        blob.release();
        outputBlobs.close();

        return detections;
    }

    /**
     * 解析YOLOv8输出
     * YOLOv8输出格式: [1, 5+landmarks, num_anchors]
     * 前4个为 cx,cy,w,h; 第5个为置信度
     */
    private List<FaceDetection> parseOutput(MatVector outputs,
                                             int imgWidth, int imgHeight) {
        List<FaceDetection> detections = new ArrayList<>();
        List<float[]> boxList = new ArrayList<>();
        List<Float> confidenceList = new ArrayList<>();

        Mat output = outputs.get(0);

        // YOLOv8 输出: [1, num_det, 5] 或 [1, 5, num_anchors]
        // 需要根据实际模型判断输出格式
        int rows, cols;

        // 压缩维度
        Mat reshapedOutput;
        if (output.dims() == 3) {
            // [1, channels, anchors] -> [channels, anchors]
            reshapedOutput = output.reshape(1, output.size(1));
        } else {
            reshapedOutput = output;
        }

        rows = reshapedOutput.rows();
        cols = reshapedOutput.cols();

        System.out.printf("[FaceDetector] 输出矩阵: rows=%d, cols=%d%n", rows, cols);

        FloatIndexer indexer = reshapedOutput.createIndexer();

        // YOLOv8格式: rows=5+kpts, cols=num_anchors
        // 逐列解析每个anchor
        if (rows < cols) {
            // [5, num_anchors] 格式
            for (int i = 0; i < cols; i++) {
                float cx = indexer.get(0, i);
                float cy = indexer.get(1, i);
                float w = indexer.get(2, i);
                float h = indexer.get(3, i);
                float conf = indexer.get(4, i);

                if (conf < CONF_THRESHOLD) continue;

                // 还原到原图坐标
                float scaleX = (float) imgWidth / INPUT_SIZE;
                float scaleY = (float) imgHeight / INPUT_SIZE;

                int x1 = (int) ((cx - w / 2) * scaleX);
                int y1 = (int) ((cy - h / 2) * scaleY);
                int bw = (int) (w * scaleX);
                int bh = (int) (h * scaleY);

                boxList.add(new float[]{x1, y1, bw, bh});
                confidenceList.add(conf);
            }
        } else {
            // [num_anchors, 5] 格式
            for (int i = 0; i < rows; i++) {
                float cx = indexer.get(i, 0);
                float cy = indexer.get(i, 1);
                float w = indexer.get(i, 2);
                float h = indexer.get(i, 3);
                float conf = indexer.get(i, 4);

                if (conf < CONF_THRESHOLD) continue;

                float scaleX = (float) imgWidth / INPUT_SIZE;
                float scaleY = (float) imgHeight / INPUT_SIZE;

                int x1 = (int) ((cx - w / 2) * scaleX);
                int y1 = (int) ((cy - h / 2) * scaleY);
                int bw = (int) (w * scaleX);
                int bh = (int) (h * scaleY);

                boxList.add(new float[]{x1, y1, bw, bh});
                confidenceList.add(conf);
            }
        }

        indexer.release();

        // 执行NMS去重
        detections = applyNMS(boxList, confidenceList);
        System.out.printf("[FaceDetector] 检测到 %d 张人脸%n", detections.size());

        return detections;
    }

    /**
     * 非极大值抑制 (NMS)
     */
    private List<FaceDetection> applyNMS(List<float[]> boxes,
                                          List<Float> confidences) {
        List<FaceDetection> result = new ArrayList<>();

        if (boxes.isEmpty()) return result;

        int size = boxes.size();

        // 构建OpenCV NMS所需数据
        RectVector rectVector = new RectVector();
        FloatPointer confPointer = new FloatPointer(size);

        for (int i = 0; i < size; i++) {
            float[] box = boxes.get(i);
            rectVector.push_back(new Rect(
                    (int) box[0], (int) box[1],
                    (int) box[2], (int) box[3]
            ));
            confPointer.put(i, confidences.get(i));
        }

        // 执行NMS
        IntPointer indices = new IntPointer();
        org.bytedeco.opencv.global.opencv_dnn.NMSBoxes(
                rectVector, confPointer, CONF_THRESHOLD, NMS_THRESHOLD, indices
        );

        // 收集结果
        for (int i = 0; i < indices.limit(); i++) {
            int idx = indices.get(i);
            float[] box = boxes.get(idx);
            result.add(new FaceDetection(
                    (int) box[0], (int) box[1],
                    (int) box[2], (int) box[3],
                    confidences.get(idx)
            ));
        }

        // 释放资源
        confPointer.deallocate();
        indices.deallocate();

        return result;
    }

    /**
     * 获取输出层名称
     */
    private StringVector getOutputLayerNames() {
        StringVector outNames = new StringVector();
        StringVector layerNames = net.getLayerNames();

        IntPointer ptr = net.getUnconnectedOutLayers();
        for (int i = 0; i < ptr.limit(); i++) {
            int idx = ptr.get(i) - 1;
            outNames.push_back(layerNames.get(idx));
        }

        return outNames;
    }

    /**
     * 裁剪人脸区域
     *
     * @param image      原图
     * @param detection  检测结果
     * @param padding    扩展边距比例
     * @return 裁剪的人脸Mat
     */
    public Mat cropFace(Mat image, FaceDetection detection, float padding) {
        int imgH = image.rows();
        int imgW = image.cols();

        int padW = (int) (detection.getWidth() * padding);
        int padH = (int) (detection.getHeight() * padding);

        int x1 = Math.max(0, detection.getX() - padW);
        int y1 = Math.max(0, detection.getY() - padH);
        int x2 = Math.min(imgW, detection.getX() + detection.getWidth() + padW);
        int y2 = Math.min(imgH, detection.getY() + detection.getHeight() + padH);

        Rect roi = new Rect(x1, y1, x2 - x1, y2 - y1);
        return new Mat(image, roi);
    }

    @Override
    public void close() {
        if (net != null) {
            net.close();
        }
    }
}