package com.smartmonitor.yolo;

/**
 * 人脸检测结果
 */
public class FaceDetection {
    /** 人脸边界框 x坐标 */
    private int x;
    /** 人脸边界框 y坐标 */
    private int y;
    /** 宽度 */
    private int width;
    /** 高度 */
    private int height;
    /** 置信度 */
    private float confidence;
    /** 裁剪的人脸图像 */
    private org.bytedeco.opencv.opencv_core.Mat faceMat;

    public FaceDetection(int x, int y, int width, int height, float confidence) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.confidence = confidence;
    }

    // Getter / Setter
    public int getX() { return x; }
    public int getY() { return y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public float getConfidence() { return confidence; }
    public org.bytedeco.opencv.opencv_core.Mat getFaceMat() { return faceMat; }
    public void setFaceMat(org.bytedeco.opencv.opencv_core.Mat faceMat) {
        this.faceMat = faceMat;
    }

    @Override
    public String toString() {
        return String.format("FaceDetection{x=%d, y=%d, w=%d, h=%d, conf=%.3f}",
                x, y, width, height, confidence);
    }
}