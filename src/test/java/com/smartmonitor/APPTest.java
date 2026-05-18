package com.smartmonitor;


import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.concurrent.TimeUnit;

@Slf4j
public class APPTest {

    public static void main(String[] args) {
        listFFmpegAudioDevices();
    }

    /**
     * 在应用启动时调用此方法，查看日志确认真实设备名
     */
    public static void listFFmpegAudioDevices() {
        try {
            // Windows 下 FFmpeg 枚举 dshow 设备
            ProcessBuilder pb = new ProcessBuilder(
                    "ffmpeg", "-list_devices", "true", "-f", "dshow", "-i", "dummy"
            );
            pb.redirectErrorStream(true);
            Process process = pb.start();

            log.info("========== FFmpeg dshow 设备列表 ==========");
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(),
                            Charset.forName("UTF-8")))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.info("{}", line);
                }
            }
            process.waitFor(5, TimeUnit.SECONDS);
            log.info("==========================================");

        } catch (Exception e) {
            log.error("FFmpeg 枚举设备失败: {}", e.getMessage());
        }
    }
}
