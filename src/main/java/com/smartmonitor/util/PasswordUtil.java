package com.smartmonitor.util;

import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 密码加密工具
 * 使用 加盐MD5 方案（轻量级桌面应用，不引入额外BCrypt依赖）
 *
 * 存储格式: salt$hash
 * 其中 salt 为16字节随机值的Base64编码
 */
public final class PasswordUtil {

    private PasswordUtil() {}

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SEPARATOR = "$";
    private static final String GLOBAL_PEPPER = "SmartMonitor@2026#Secure";

    /**
     * 加密密码
     *
     * @param rawPassword 明文密码
     * @return 加密后的密码（格式: salt$hash）
     */
    public static String encrypt(String rawPassword) {
        // 生成随机盐
        byte[] saltBytes = new byte[16];
        RANDOM.nextBytes(saltBytes);
        String salt = Base64.getEncoder().encodeToString(saltBytes);

        // 计算哈希: MD5(pepper + salt + password + salt + pepper)
        String hash = doHash(salt, rawPassword);

        return salt + SEPARATOR + hash;
    }

    /**
     * 验证密码
     *
     * @param rawPassword     明文密码
     * @param encodedPassword 存储的加密密码
     * @return 是否匹配
     */
    public static boolean verify(String rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }

        // 兼容旧版无盐格式（步骤2中DatabaseInitializer生成的）
        if (!encodedPassword.contains(SEPARATOR)) {
            return verifyLegacy(rawPassword, encodedPassword);
        }

        String[] parts = encodedPassword.split("\\" + SEPARATOR, 2);
        if (parts.length != 2) {
            return false;
        }

        String salt = parts[0];
        String storedHash = parts[1];
        String computedHash = doHash(salt, rawPassword);

        return storedHash.equals(computedHash);
    }

    /**
     * 计算哈希值
     */
    private static String doHash(String salt, String rawPassword) {
        String input = GLOBAL_PEPPER + salt + rawPassword + salt + GLOBAL_PEPPER;
        // 双重MD5增加破解难度
        String firstHash = DigestUtils.md5DigestAsHex(
                input.getBytes(StandardCharsets.UTF_8));
        return DigestUtils.md5DigestAsHex(
                (firstHash + salt).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 兼容旧版密码验证（无盐MD5）
     */
    private static boolean verifyLegacy(String rawPassword, String encodedPassword) {
        String legacySalt = "SmartMonitor2026";
        String hash = DigestUtils.md5DigestAsHex(
                (legacySalt + rawPassword + legacySalt).getBytes(StandardCharsets.UTF_8));
        return hash.equals(encodedPassword);
    }

    /**
     * 判断是否为旧版格式（需要升级）
     */
    public static boolean isLegacyFormat(String encodedPassword) {
        return encodedPassword != null && !encodedPassword.contains(SEPARATOR);
    }

    /**
     * 密码强度检查
     *
     * @return 0=弱 1=中 2=强
     */
    public static int checkStrength(String password) {
        if (password == null || password.length() < 6) return 0;

        int score = 0;
        if (password.length() >= 8) score++;
        if (password.length() >= 12) score++;
        if (password.matches(".*[a-z].*")) score++;
        if (password.matches(".*[A-Z].*")) score++;
        if (password.matches(".*\\d.*")) score++;
        if (password.matches(".*[!@#$%^&*()_+\\-=\\[\\]{};':\",./<>?].*")) score++;

        if (score <= 2) return 0;
        if (score <= 4) return 1;
        return 2;
    }
}
