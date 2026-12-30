package com.amlich.core;

/**
 * Pure validation and formatting helpers for date-scoped notes and reminder times.
 */
public final class NoteValidation {
    public static final int DEFAULT_REMINDER_HOUR = 7;
    public static final int DEFAULT_REMINDER_MINUTE = 0;

    private NoteValidation() {
    }

    public static String normalizeTitle(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Nội dung ghi chú không được để trống");
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Nội dung ghi chú không được để trống");
        }
        return trimmed;
    }

    public static String formatDateKey(int day, int month, int year) {
        LunarCalendar.validateSolarDate(day, month, year);
        return pad4(year) + "-" + pad2(month) + "-" + pad2(day);
    }

    public static int[] parseDateKey(String key) {
        if (key == null || key.length() != 10 || key.charAt(4) != '-' || key.charAt(7) != '-') {
            throw new IllegalArgumentException("Invalid date key: " + key);
        }
        int year = Integer.parseInt(key.substring(0, 4));
        int month = Integer.parseInt(key.substring(5, 7));
        int day = Integer.parseInt(key.substring(8, 10));
        LunarCalendar.validateSolarDate(day, month, year);
        return new int[]{day, month, year};
    }

    public static String formatTime(int hour, int minute) {
        if (hour < 0 || hour > 23) {
            throw new IllegalArgumentException("Invalid hour: " + hour);
        }
        if (minute < 0 || minute > 59) {
            throw new IllegalArgumentException("Invalid minute: " + minute);
        }
        return pad2(hour) + ":" + pad2(minute);
    }

    private static String pad2(int n) {
        return n < 10 ? "0" + n : String.valueOf(n);
    }

    private static String pad4(int n) {
        if (n < 10) return "000" + n;
        if (n < 100) return "00" + n;
        if (n < 1000) return "0" + n;
        return String.valueOf(n);
    }
}
