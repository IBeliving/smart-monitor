package com.smartmonitor;

import org.bytedeco.javacv.FFmpegFrameGrabber;
import org.bytedeco.javacv.FFmpegLogCallback;

public class CameraTest {
    public static void main(String[] args) throws Exception {
        // 🔑 1. 开启 FFmpeg 底层日志（关键！能直接看到拒绝原因）
        FFmpegLogCallback.set();

        // 2. 输入字符串格式固定
        String deviceUrl = "video=Lanseyaoji";
        FFmpegFrameGrabber grabber = new FFmpegFrameGrabber(deviceUrl);

        // 🔑 3. 【必须调用】Windows DirectShow 必须显式指定格式
        grabber.setFormat("dshow");

        // 可选：显式设置参数避免 FFmpeg 协商失败
        grabber.setImageWidth(640);
        grabber.setImageHeight(480);
        grabber.setFrameRate(30.0);

        try {
            grabber.start();
            System.out.println("✅ 成功连接摄像头");
        } finally {
            grabber.stop();
            grabber.release();
        }
    }
}