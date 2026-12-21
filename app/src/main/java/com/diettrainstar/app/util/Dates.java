package com.diettrainstar.app.util;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** 全部日期逻辑都使用手机本地时区，自然日边界为本地 00:00。 */
public final class Dates {
    private Dates() {}

    private static final DateTimeFormatter KEY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
    private static final ZoneId ZONE = ZoneId.systemDefault();

    public static String todayKey() {
        return LocalDate.now().format(KEY);
    }

    public static String key(LocalDate d) {
        return d.format(KEY);
    }

    public static LocalDate parse(String key) {
        try {
            return LocalDate.parse(key, KEY);
        } catch (Exception e) {
            return LocalDate.now();
        }
    }

    public static String dateOf(long timestamp) {
        return Instant.ofEpochMilli(timestamp).atZone(ZONE).toLocalDate().format(KEY);
    }

    public static String timeHM(long timestamp) {
        return Instant.ofEpochMilli(timestamp).atZone(ZONE).toLocalTime().format(HM);
    }

    public static String weekdayCN(LocalDate d) {
        DayOfWeek w = d.getDayOfWeek();
        switch (w) {
            case MONDAY: return "周一";
            case TUESDAY: return "周二";
            case WEDNESDAY: return "周三";
            case THURSDAY: return "周四";
            case FRIDAY: return "周五";
            case SATURDAY: return "周六";
            default: return "周日";
        }
    }

    /** 例：12月21日 周一 */
    public static String displayCN(LocalDate d) {
        return (d.getMonthValue()) + "月" + d.getDayOfMonth() + "日 " + weekdayCN(d);
    }

    /** 例：2026年12月21日 周一 */
    public static String displayFullCN(LocalDate d) {
        return d.getYear() + "年" + d.getMonthValue() + "月" + d.getDayOfMonth() + "日 " + weekdayCN(d);
    }

    /** 相对今天的友好名称：今天 / 昨天 / 12月19日 周六 */
    public static String friendly(LocalDate d) {
        LocalDate today = LocalDate.now();
        if (d.equals(today)) return "今天";
        if (d.equals(today.minusDays(1))) return "昨天";
        if (d.getYear() == today.getYear()) return (d.getMonthValue()) + "月" + d.getDayOfMonth() + "日 " + weekdayCN(d);
        return d.getYear() + "年" + d.getMonthValue() + "月" + d.getDayOfMonth() + "日";
    }

    /** 距离下一个本地零点（00:00）的毫秒数。 */
    public static long millisUntilNextMidnight() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next = LocalDateTime.of(now.toLocalDate().plusDays(1), LocalTime.MIDNIGHT);
        long ms = java.time.Duration.between(now, next).toMillis();
        return Math.max(500L, ms + 250L);
    }

    public static long daysBetween(String fromKey, String toKey) {
        return ChronoUnit.DAYS.between(parse(fromKey), parse(toKey));
    }
}
