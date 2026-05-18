package com.smartmonitor.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 时间工具类
 */
public final class DateTimeUtil {

    private DateTimeUtil() {}

    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final DateTimeFormatter COMPACT_FMT =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private static final DateTimeFormatter DISPLAY_DATE_FMT =
            DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private static final DateTimeFormatter DISPLAY_TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm");

    private static final String[] WEEK_DAYS = {
            "星期一", "星期二", "星期三", "星期四",
            "星期五", "星期六", "星期日"
    };

    public static String formatDateTime(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(DATETIME_FMT);
    }

    public static String formatDate(LocalDate date) {
        return date == null ? "" : date.format(DATE_FMT);
    }

    public static String formatTime(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(TIME_FMT);
    }

    /** 紧凑格式，用于文件名：20260402_140832 */
    public static String formatCompact(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(COMPACT_FMT);
    }

    /** 显示格式日期：2026/04/02 */
    public static String formatDisplayDate(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(DISPLAY_DATE_FMT);
    }

    /** 显示格式时间：14:08 */
    public static String formatDisplayTime(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(DISPLAY_TIME_FMT);
    }

    /** 获取星期几 */
    public static String getWeekDay(LocalDateTime dateTime) {
        if (dateTime == null) return "";
        return WEEK_DAYS[dateTime.getDayOfWeek().getValue() - 1];
    }

    /** 当前时间的紧凑格式 */
    public static String nowCompact() {
        return formatCompact(LocalDateTime.now());
    }

    /** 解析日期时间字符串 */
    public static LocalDateTime parseDateTime(String text) {
        return LocalDateTime.parse(text, DATETIME_FMT);
    }

    /** 解析日期字符串 */
    public static LocalDate parseDate(String text) {
        return LocalDate.parse(text, DATE_FMT);
    }

    /**
     * 秒数格式化为 HH:mm:ss
     */
    public static String formatDuration(long totalSeconds) {
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        return String.format("%02d:%02d:%02d", hours, minutes, seconds);
    }
}
