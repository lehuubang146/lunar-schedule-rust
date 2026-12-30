package com.amlich.core;

/**
 * Immutable representation of a paired Solar and Vietnamese Lunar date.
 */
public final class LunarDate {
    public final int solarDay;
    public final int solarMonth;
    public final int solarYear;
    public final int lunarDay;
    public final int lunarMonth;
    public final int lunarYear;
    public final boolean leapMonth;
    public final int jd;

    public LunarDate(int solarDay, int solarMonth, int solarYear,
                       int lunarDay, int lunarMonth, int lunarYear,
                       boolean leapMonth, int jd) {
        this.solarDay = solarDay;
        this.solarMonth = solarMonth;
        this.solarYear = solarYear;
        this.lunarDay = lunarDay;
        this.lunarMonth = lunarMonth;
        this.lunarYear = lunarYear;
        this.leapMonth = leapMonth;
        this.jd = jd;
    }

    public boolean isMung1() {
        return lunarDay == 1;
    }

    public boolean isRam() {
        return lunarDay == 15;
    }

    /**
     * Compact label for calendar grid cells: "1/M" on Mung 1 (with "N" if leap), else just day.
     */
    public String shortLabel() {
        if (lunarDay == 1) {
            return "1/" + lunarMonth + (leapMonth ? "N" : "");
        }
        return String.valueOf(lunarDay);
    }

    public String monthText() {
        return "Tháng " + lunarMonth + (leapMonth ? " (nhuận)" : "");
    }

    public String fullDateText() {
        return lunarDay + "/" + lunarMonth + (leapMonth ? " nhuận" : "")
                + " năm " + LunarCalendar.getYearCanChi(lunarYear);
    }

    public String weekdayName() {
        return LunarCalendar.getWeekdayName(jd);
    }
}
