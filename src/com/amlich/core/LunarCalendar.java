package com.amlich.core;

/**
 * Pure, stateless Vietnamese Solar-Lunar calendar engine (Ho Ngoc Duc algorithm, UTC+7).
 *
 * Intentionally written using only public static pure methods (no clock, locale,
 * or mutable static state) so it is trivially portable to Rust via `rust-anything`
 * (Java JNI + binary wire).
 */
public final class LunarCalendar {
    public static final double DEFAULT_TIMEZONE = 7.0;
    public static final int MIN_YEAR = 1900;
    public static final int MAX_YEAR = 2100;

    private static final double PI = Math.PI;
    private static final double DR = PI / 180.0;

    private static final String[] CAN = {
            "Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý"
    };

    private static final String[] CHI = {
            "Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi"
    };

    private static final String[] HOUR_RANGES = {
            "23-1h", "1-3h", "3-5h", "5-7h", "7-9h", "9-11h",
            "11-13h", "13-15h", "15-17h", "17-19h", "19-21h", "21-23h"
    };

    private static final String[] WEEKDAYS = {
            "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật"
    };

    private static final String[] TIET_KHI = {
            "Xuân phân", "Thanh minh", "Cốc vũ", "Lập hạ", "Tiểu mãn", "Mang chủng",
            "Hạ chí", "Tiểu thử", "Đại thử", "Lập thu", "Xử thử", "Bạch lộ",
            "Thu phân", "Hàn lộ", "Sương giáng", "Lập đông", "Tiểu tuyết", "Đại tuyết",
            "Đông chí", "Tiểu hàn", "Đại hàn", "Lập xuân", "Vũ thủy", "Kinh trập"
    };

    // Index by dayChi % 6: (0=Ty/Ngo, 1=Suu/Mui, 2=Dan/Than, 3=Mao/Dau, 4=Thin/Tuat, 5=Ty/Hoi)
    private static final int[][] HOANG_DAO_TABLE = {
            {0, 1, 3, 6, 8, 9},
            {2, 3, 5, 8, 10, 11},
            {0, 1, 4, 5, 7, 10},
            {0, 2, 3, 6, 7, 9},
            {2, 4, 5, 8, 9, 11},
            {1, 4, 6, 7, 10, 11}
    };

    private LunarCalendar() {
    }

    public static boolean isLeapSolarYear(int yy) {
        return (yy % 4 == 0 && yy % 100 != 0) || (yy % 400 == 0);
    }

    public static int daysInSolarMonth(int mm, int yy) {
        if (mm < 1 || mm > 12) {
            throw new IllegalArgumentException("Invalid month: " + mm);
        }
        switch (mm) {
            case 2:
                return isLeapSolarYear(yy) ? 29 : 28;
            case 4:
            case 6:
            case 9:
            case 11:
                return 30;
            default:
                return 31;
        }
    }

    public static void validateSolarDate(int dd, int mm, int yy) {
        if (yy < MIN_YEAR || yy > MAX_YEAR) {
            throw new IllegalArgumentException("Year out of range (" + MIN_YEAR + "-" + MAX_YEAR + "): " + yy);
        }
        int maxDay = daysInSolarMonth(mm, yy);
        if (dd < 1 || dd > maxDay) {
            throw new IllegalArgumentException("Invalid day " + dd + " for " + mm + "/" + yy);
        }
    }

    /**
     * Converts a Gregorian date to its Julian Day Number.
     */
    public static int jdFromDate(int dd, int mm, int yy) {
        int a = (14 - mm) / 12;
        int y = yy + 4800 - a;
        int m = mm + 12 * a - 3;
        int jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045;
        if (jd < 2299161) {
            jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - 32083;
        }
        return jd;
    }

    /**
     * Converts a Julian Day Number back to Gregorian date {day, month, year}.
     */
    public static int[] jdToDate(int jd) {
        int a;
        int b;
        int c;
        if (jd > 2299160) {
            a = jd + 32044;
            b = (4 * a + 3) / 146097;
            c = a - (b * 146097) / 4;
        } else {
            b = 0;
            c = jd + 32082;
        }
        int d = (4 * c + 3) / 1461;
        int e = c - (1461 * d) / 4;
        int m = (5 * e + 2) / 153;
        int day = e - (153 * m + 2) / 5 + 1;
        int month = m + 3 - 12 * (m / 10);
        int year = b * 100 + d - 4800 + m / 10;
        return new int[]{day, month, year};
    }

    /**
     * Computes the k-th new moon day (Julian Day Number) at the given timezone.
     */
    public static int getNewMoonDay(int k, double timeZone) {
        double t = k / 1236.85;
        double t2 = t * t;
        double t3 = t2 * t;
        double jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3;
        jd1 = jd1 + 0.00033 * Math.sin((166.56 + 132.87 * t - 0.009173 * t2) * DR);
        double m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3;
        double mpr = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3;
        double f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3;
        double c1 = (0.1734 - 0.000393 * t) * Math.sin(m * DR) + 0.0021 * Math.sin(2 * DR * m);
        c1 = c1 - 0.4068 * Math.sin(mpr * DR) + 0.0161 * Math.sin(DR * 2 * mpr);
        c1 = c1 - 0.0004 * Math.sin(DR * 3 * mpr);
        c1 = c1 + 0.0104 * Math.sin(DR * 2 * f) - 0.0051 * Math.sin(DR * (m + mpr));
        c1 = c1 - 0.0074 * Math.sin(DR * (m - mpr)) + 0.0004 * Math.sin(DR * (2 * f + m));
        c1 = c1 - 0.0004 * Math.sin(DR * (2 * f - m)) - 0.0006 * Math.sin(DR * (2 * f + mpr));
        c1 = c1 + 0.0010 * Math.sin(DR * (2 * f - mpr)) + 0.0005 * Math.sin(DR * (2 * mpr + m));
        double deltat;
        if (t < -11) {
            deltat = 0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3;
        } else {
            deltat = -0.000278 + 0.000265 * t + 0.000262 * t2;
        }
        double jdNew = jd1 + c1 - deltat;
        return (int) Math.floor(jdNew + 0.5 + timeZone / 24.0);
    }

    /**
     * Sun ecliptic longitude in degrees [0, 360) at Julian day jd (UTC).
     */
    private static double sunLongitudeDegrees(double jdnUtc) {
        double t = (jdnUtc - 2451545.0) / 36525.0;
        double t2 = t * t;
        double m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2;
        double l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2;
        double dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * Math.sin(DR * m);
        dl = dl + (0.019993 - 0.000101 * t) * Math.sin(DR * 2 * m) + 0.000290 * Math.sin(DR * 3 * m);
        double l = (l0 + dl) * DR;
        l = l - PI * 2.0 * Math.floor(l / (PI * 2.0));
        return l / DR;
    }

    /**
     * Major solar term sector (0..11, 30° each) at local midnight of dayNumber.
     */
    public static int getSunLongitude(int dayNumber, double timeZone) {
        double deg = sunLongitudeDegrees(dayNumber - 0.5 - timeZone / 24.0);
        return (int) Math.floor(deg / 30.0);
    }

    /**
     * Returns the Vietnamese solar term (Tiet Khi) name for Julian Day Number jd at UTC+7.
     */
    public static String getTietKhi(int jd) {
        // Evaluate at end of local day (24:00 UTC+7) so the term matches the day it begins on.
        double deg = sunLongitudeDegrees(jd + 0.5 - DEFAULT_TIMEZONE / 24.0);
        int idx = (int) Math.floor(deg / 15.0) % 24;
        if (idx < 0) {
            idx += 24;
        }
        return TIET_KHI[idx];
    }

    /**
     * Returns Julian Day Number of the start of the 11th lunar month of solar year yy.
     */
    public static int getLunarMonth11(int yy, double timeZone) {
        int off = jdFromDate(31, 12, yy) - 2415021;
        int k = (int) Math.floor(off / 29.530588853);
        int nm = getNewMoonDay(k, timeZone);
        int sunLong = getSunLongitude(nm, timeZone);
        if (sunLong >= 9) {
            nm = getNewMoonDay(k - 1, timeZone);
        }
        return nm;
    }

    /**
     * Returns the offset (1..13) of the leap month relative to month 11 starting at a11.
     */
    public static int getLeapMonthOffset(int a11, double timeZone) {
        int k = (int) Math.floor((a11 - 2415021.076998695) / 29.530588853 + 0.5);
        int last;
        int i = 1;
        int arc = getSunLongitude(getNewMoonDay(k + i, timeZone), timeZone);
        do {
            last = arc;
            i++;
            arc = getSunLongitude(getNewMoonDay(k + i, timeZone), timeZone);
        } while (arc != last && i < 14);
        return i - 1;
    }

    /**
     * Converts solar date to Vietnamese lunar date {day, month, year, isLeap (0|1)} at UTC+7.
     */
    public static int[] solarToLunar(int dd, int mm, int yy) {
        validateSolarDate(dd, mm, yy);
        return solarToLunarWithZone(dd, mm, yy, DEFAULT_TIMEZONE);
    }

    public static int[] solarToLunarWithZone(int dd, int mm, int yy, double timeZone) {
        int dayNumber = jdFromDate(dd, mm, yy);
        int k = (int) Math.floor((dayNumber - 2415021.076998695) / 29.530588853);
        int monthStart = getNewMoonDay(k + 1, timeZone);
        if (monthStart > dayNumber) {
            monthStart = getNewMoonDay(k, timeZone);
        }
        int a11 = getLunarMonth11(yy, timeZone);
        int b11 = a11;
        int lunarYear;
        if (a11 >= monthStart) {
            lunarYear = yy;
            a11 = getLunarMonth11(yy - 1, timeZone);
        } else {
            lunarYear = yy + 1;
            b11 = getLunarMonth11(yy + 1, timeZone);
        }
        int lunarDay = dayNumber - monthStart + 1;
        int diff = (monthStart - a11) / 29;
        int lunarLeap = 0;
        int lunarMonth = diff + 11;
        if (b11 - a11 > 365) {
            int leapMonthDiff = getLeapMonthOffset(a11, timeZone);
            if (diff >= leapMonthDiff) {
                lunarMonth = diff + 10;
                if (diff == leapMonthDiff) {
                    lunarLeap = 1;
                }
            }
        }
        if (lunarMonth > 12) {
            lunarMonth = lunarMonth - 12;
        }
        if (lunarMonth >= 11 && diff < 4) {
            lunarYear -= 1;
        }
        return new int[]{lunarDay, lunarMonth, lunarYear, lunarLeap};
    }

    /**
     * Converts Vietnamese lunar date to solar date {day, month, year} at UTC+7.
     */
    public static int[] lunarToSolar(int lunarDay, int lunarMonth, int lunarYear, boolean isLeap) {
        if (lunarYear < MIN_YEAR || lunarYear > MAX_YEAR) {
            throw new IllegalArgumentException("Lunar year out of range: " + lunarYear);
        }
        if (lunarMonth < 1 || lunarMonth > 12) {
            throw new IllegalArgumentException("Invalid lunar month: " + lunarMonth);
        }
        if (lunarDay < 1 || lunarDay > 30) {
            throw new IllegalArgumentException("Invalid lunar day: " + lunarDay);
        }
        int a11;
        int b11;
        if (lunarMonth < 11) {
            a11 = getLunarMonth11(lunarYear - 1, DEFAULT_TIMEZONE);
            b11 = getLunarMonth11(lunarYear, DEFAULT_TIMEZONE);
        } else {
            a11 = getLunarMonth11(lunarYear, DEFAULT_TIMEZONE);
            b11 = getLunarMonth11(lunarYear + 1, DEFAULT_TIMEZONE);
        }
        int k = (int) Math.floor(0.5 + (a11 - 2415021.076998695) / 29.530588853);
        int off = lunarMonth - 11;
        if (off < 0) {
            off += 12;
        }
        if (b11 - a11 > 365) {
            int leapOff = getLeapMonthOffset(a11, DEFAULT_TIMEZONE);
            int leapMonth = leapOff - 2;
            if (leapMonth < 0) {
                leapMonth += 12;
            }
            if (isLeap && lunarMonth != leapMonth) {
                return new int[]{0, 0, 0};
            } else if (isLeap || off >= leapOff) {
                off += 1;
            }
        }
        int monthStart = getNewMoonDay(k + off, DEFAULT_TIMEZONE);
        return jdToDate(monthStart + lunarDay - 1);
    }

    /**
     * Weekday index where 0 = Monday .. 6 = Sunday.
     */
    public static int getWeekdayIndex(int jd) {
        return Math.floorMod(jd, 7);
    }

    public static String getWeekdayName(int jd) {
        return WEEKDAYS[getWeekdayIndex(jd)];
    }

    public static String getYearCanChi(int lunarYear) {
        return CAN[Math.floorMod(lunarYear + 6, 10)] + " " + CHI[Math.floorMod(lunarYear + 8, 12)];
    }

    public static String getMonthCanChi(int lunarMonth, int lunarYear) {
        return CAN[Math.floorMod(lunarYear * 12 + lunarMonth + 3, 10)]
                + " " + CHI[Math.floorMod(lunarMonth + 1, 12)];
    }

    public static String getDayCanChi(int jd) {
        return CAN[Math.floorMod(jd + 9, 10)] + " " + CHI[Math.floorMod(jd + 1, 12)];
    }

    public static String getHourTyCanChi(int jd) {
        int dayCan = Math.floorMod(jd + 9, 10);
        int hourTyCan = (dayCan % 5) * 2;
        return CAN[hourTyCan] + " Tý";
    }

    /**
     * Returns the 6 auspicious (Hoang Dao) 2-hour indices (0=Ty .. 11=Hoi) for Julian day jd.
     */
    public static int[] getHoangDaoHourIndices(int jd) {
        int dayChi = Math.floorMod(jd + 1, 12);
        int[] src = HOANG_DAO_TABLE[dayChi % 6];
        return new int[]{src[0], src[1], src[2], src[3], src[4], src[5]};
    }

    public static String getHoangDaoHoursText(int jd) {
        int[] indices = getHoangDaoHourIndices(jd);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < indices.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            int idx = indices[i];
            sb.append(CHI[idx]).append(" (").append(HOUR_RANGES[idx]).append(')');
        }
        return sb.toString();
    }

    /**
     * Returns 6 compact auspicious-hour labels for chip rendering (e.g. "Tý  23-1h").
     */
    public static String[] getHoangDaoChipLabels(int jd) {
        int[] indices = getHoangDaoHourIndices(jd);
        String[] out = new String[indices.length];
        for (int i = 0; i < indices.length; i++) {
            int idx = indices[i];
            out[i] = CHI[idx] + " " + HOUR_RANGES[idx];
        }
        return out;
    }

    public static LunarDate getLunarDate(int dd, int mm, int yy) {
        int[] l = solarToLunar(dd, mm, yy);
        int jd = jdFromDate(dd, mm, yy);
        return new LunarDate(dd, mm, yy, l[0], l[1], l[2], l[3] == 1, jd);
    }
}
