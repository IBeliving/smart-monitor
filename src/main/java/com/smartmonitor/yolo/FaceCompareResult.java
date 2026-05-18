package com.smartmonitor.yolo;

/**
 * 人脸对比结果
 */
public class FaceCompareResult {

    private boolean success;
    private String errorMessage;
    private FaceDetection face1Detection;
    private FaceDetection face2Detection;
    private float[] feature1;
    private float[] feature2;
    private double cosineSimilarity;
    private double euclideanSimilarity;
    private double comprehensiveSimilarity;
    private double threshold;
    private boolean samePerson;

    public static FaceCompareResult error(String message) {
        FaceCompareResult result = new FaceCompareResult();
        result.success = false;
        result.errorMessage = message;
        return result;
    }

    /**
     * 打印详细结果
     */
    public void printResult() {
        System.out.println("\n========================================");
        System.out.println("           人脸对比结果");
        System.out.println("========================================");

        if (!success) {
            System.out.println("❌ 对比失败: " + errorMessage);
            return;
        }

        System.out.printf("人脸1置信度:      %.3f%n", face1Detection.getConfidence());
        System.out.printf("人脸2置信度:      %.3f%n", face2Detection.getConfidence());
        System.out.println("----------------------------------------");
        System.out.printf("余弦相似度:       %.2f%%%n", cosineSimilarity);
        System.out.printf("欧氏相似度:       %.2f%%%n", euclideanSimilarity);
        System.out.printf("综合相似度:       %.2f%%%n", comprehensiveSimilarity);
        System.out.println("----------------------------------------");
        System.out.printf("判断阈值:         %.2f%%%n", threshold);
        System.out.println("最终结论: " + (samePerson
                ? "✅ 判断为同一人"
                : "❌ 判断为不同人"));
        System.out.println("========================================");
    }

    // Getter / Setter
    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }
    public String getErrorMessage() { return errorMessage; }
    public FaceDetection getFace1Detection() { return face1Detection; }
    public void setFace1Detection(FaceDetection face1Detection) { this.face1Detection = face1Detection; }
    public FaceDetection getFace2Detection() { return face2Detection; }
    public void setFace2Detection(FaceDetection face2Detection) { this.face2Detection = face2Detection; }
    public float[] getFeature1() { return feature1; }
    public void setFeature1(float[] feature1) { this.feature1 = feature1; }
    public float[] getFeature2() { return feature2; }
    public void setFeature2(float[] feature2) { this.feature2 = feature2; }
    public double getCosineSimilarity() { return cosineSimilarity; }
    public void setCosineSimilarity(double cosineSimilarity) { this.cosineSimilarity = cosineSimilarity; }
    public double getEuclideanSimilarity() { return euclideanSimilarity; }
    public void setEuclideanSimilarity(double euclideanSimilarity) { this.euclideanSimilarity = euclideanSimilarity; }
    public double getComprehensiveSimilarity() { return comprehensiveSimilarity; }
    public void setComprehensiveSimilarity(double comprehensiveSimilarity) { this.comprehensiveSimilarity = comprehensiveSimilarity; }
    public double getThreshold() { return threshold; }
    public void setThreshold(double threshold) { this.threshold = threshold; }
    public boolean isSamePerson() { return samePerson; }
    public void setSamePerson(boolean samePerson) { this.samePerson = samePerson; }
}