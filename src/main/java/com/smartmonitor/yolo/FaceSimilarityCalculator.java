package com.smartmonitor.yolo;

/**
 * 人脸相似度计算器
 */
public class FaceSimilarityCalculator {

    /**
     * 余弦相似度计算
     * 适用于L2归一化后的特征向量
     *
     * @param feature1 特征向量1
     * @param feature2 特征向量2
     * @return 相似度 [0, 1]
     */
    public static double cosineSimilarity(float[] feature1, float[] feature2) {
        if (feature1.length != feature2.length) {
            throw new IllegalArgumentException(
                    "特征维度不匹配: " + feature1.length + " vs " + feature2.length
            );
        }

        double dotProduct = 0;
        double norm1 = 0;
        double norm2 = 0;

        for (int i = 0; i < feature1.length; i++) {
            dotProduct += feature1[i] * feature2[i];
            norm1 += feature1[i] * feature1[i];
            norm2 += feature2[i] * feature2[i];
        }

        if (norm1 == 0 || norm2 == 0) return 0;

        double similarity = dotProduct / (Math.sqrt(norm1) * Math.sqrt(norm2));
        // 限制范围 [0, 1]
        return Math.max(0, Math.min(1, (similarity + 1) / 2));
    }

    /**
     * 欧氏距离相似度
     *
     * @param feature1 特征向量1
     * @param feature2 特征向量2
     * @return 相似度 [0, 1]
     */
    public static double euclideanSimilarity(float[] feature1, float[] feature2) {
        double distance = 0;
        for (int i = 0; i < feature1.length; i++) {
            double diff = feature1[i] - feature2[i];
            distance += diff * diff;
        }
        distance = Math.sqrt(distance);

        // 转换为相似度: 距离越小相似度越高
        return 1.0 / (1.0 + distance);
    }

    /**
     * 综合相似度 (余弦 + 欧氏加权)
     *
     * @param feature1 特征向量1
     * @param feature2 特征向量2
     * @return 相似度百分比 [0, 100]
     */
    public static double comprehensiveSimilarity(float[] feature1, float[] feature2) {
        double cosine = cosineSimilarity(feature1, feature2);
        double euclidean = euclideanSimilarity(feature1, feature2);

        // 加权综合
        double score = cosine * 0.7 + euclidean * 0.3;
        return score * 100;
    }

    /**
     * 判断是否为同一人
     *
     * @param similarity 相似度百分比
     * @param threshold  阈值
     * @return 判断结果
     */
    public static String judgeResult(double similarity, double threshold) {
        if (similarity >= threshold) {
            return String.format("✅ 同一人 (相似度: %.2f%% >= 阈值: %.2f%%)",
                    similarity, threshold);
        } else {
            return String.format("❌ 非同一人 (相似度: %.2f%% < 阈值: %.2f%%)",
                    similarity, threshold);
        }
    }
}