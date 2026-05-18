package com.smartmonitor.util;

/**
 * 密码生成工具
 * 用于生成加密后的密码
 */
public class PasswordGenerator {

    public static void main(String[] args) {
        String rawPassword = "admin123";
        String encryptedPassword = PasswordUtil.encrypt(rawPassword);
        
        System.out.println("明文密码: " + rawPassword);
        System.out.println("加密密码: " + encryptedPassword);
        System.out.println("验证结果: " + PasswordUtil.verify(rawPassword, encryptedPassword));
    }
}