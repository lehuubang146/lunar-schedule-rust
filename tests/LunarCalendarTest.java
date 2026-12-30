import com.amlich.core.LunarCalendar;
import com.amlich.core.LunarDate;
import com.amlich.core.NoteValidation;
import com.amlich.core.ThemePalette;

/**
 * Dependency-free unit tests for the Vietnamese Lunar Calendar core,
 * pure-black/white monochrome theme palette, and note/reminder helpers.
 * Runs directly on the JDK: exit code 0 iff every assertion passes.
 */
public final class LunarCalendarTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        testKnownTetDates();
        testLeapMonths();
        testRoundTrip1900To2100();
        testCanChi();
        testHoangDaoHours();
        testTietKhi();
        testRamAndMung1Flags();
        testMonthLength();
        testInvalidInputThrows();
        testThemePalettePureBlackAndWhite();
        testNoteValidation();
        testLunarDateFormatting();

        System.out.println("RESULTS: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void checkEq(String name, Object expected, Object actual) {
        if ((expected == null && actual == null) || (expected != null && expected.equals(actual))) {
            passed++;
        } else {
            failed++;
            System.err.println("FAIL [" + name + "]: expected=<" + expected + "> actual=<" + actual + ">");
        }
    }

    private static void checkTrue(String name, boolean cond) {
        if (cond) {
            passed++;
        } else {
            failed++;
            System.err.println("FAIL [" + name + "]: expected true");
        }
    }

    private static void checkThrows(String name, Class<? extends Throwable> exType, Runnable r) {
        try {
            r.run();
            failed++;
            System.err.println("FAIL [" + name + "]: expected exception " + exType.getSimpleName());
        } catch (Throwable t) {
            if (exType.isInstance(t)) {
                passed++;
            } else {
                failed++;
                System.err.println("FAIL [" + name + "]: expected " + exType.getSimpleName() + ", got " + t);
            }
        }
    }

    private static void checkLunar(String name, int dd, int mm, int yy,
                                   int expDay, int expMonth, int expYear, boolean expLeap) {
        int[] l = LunarCalendar.solarToLunar(dd, mm, yy);
        checkEq(name + ".day", expDay, l[0]);
        checkEq(name + ".month", expMonth, l[1]);
        checkEq(name + ".year", expYear, l[2]);
        checkEq(name + ".leap", expLeap ? 1 : 0, l[3]);
    }

    private static void testKnownTetDates() {
        // Verified Vietnamese Tết (Mùng 1 tháng 1 âm lịch, UTC+7)
        checkLunar("Tet2020", 25, 1, 2020, 1, 1, 2020, false);
        checkLunar("Tet2021", 12, 2, 2021, 1, 1, 2021, false);
        checkLunar("Tet2022", 1, 2, 2022, 1, 1, 2022, false);
        checkLunar("Tet2023", 22, 1, 2023, 1, 1, 2023, false);
        checkLunar("Tet2024", 10, 2, 2024, 1, 1, 2024, false);
        checkLunar("Tet2025", 29, 1, 2025, 1, 1, 2025, false);
        checkLunar("Tet2026", 17, 2, 2026, 1, 1, 2026, false);
        checkLunar("Tet2027", 6, 2, 2027, 1, 1, 2027, false);
        // Day before Tet 2026 (29 tháng Chạp năm Ất Tỵ — 2025 lunar year had 29-day Chạp)
        checkLunar("GiaoThua2026", 16, 2, 2026, 29, 12, 2025, false);
        // Current date from session: 2026-12-30
        checkLunar("Today2026_12_30", 30, 12, 2026, 22, 11, 2026, false);
    }

    private static void testLeapMonths() {
        // 2020 had leap month 4 (tháng 4 nhuận starts 23/05/2020)
        checkLunar("Leap2020Start", 23, 5, 2020, 1, 4, 2020, true);
        checkLunar("Leap2020Before", 22, 5, 2020, 30, 4, 2020, false);
        // 2023 had leap month 2 (tháng 2 nhuận starts 22/03/2023)
        checkLunar("Leap2023Start", 22, 3, 2023, 1, 2, 2023, true);
        // 2025 had leap month 6 (tháng 6 nhuận starts 25/07/2025)
        checkLunar("Leap2025Start", 25, 7, 2025, 1, 6, 2025, true);
        // 2028 has leap month 5 (tháng 5 nhuận starts 23/06/2028)
        checkLunar("Leap2028Start", 23, 6, 2028, 1, 5, 2028, true);
    }

    private static void testRoundTrip1900To2100() {
        // Test every 7th day from 1950-01-01 to 2060-12-31 for exact solar->lunar->solar round-trip
        int startJd = LunarCalendar.jdFromDate(1, 1, 1950);
        int endJd = LunarCalendar.jdFromDate(31, 12, 2060);
        int checked = 0;
        for (int jd = startJd; jd <= endJd; jd += 7) {
            int[] s = LunarCalendar.jdToDate(jd);
            int[] l = LunarCalendar.solarToLunar(s[0], s[1], s[2]);
            int[] back = LunarCalendar.lunarToSolar(l[0], l[1], l[2], l[3] == 1);
            if (s[0] != back[0] || s[1] != back[1] || s[2] != back[2]) {
                failed++;
                System.err.println("FAIL [roundTrip]: " + s[0] + "/" + s[1] + "/" + s[2]
                        + " -> lunar " + l[0] + "/" + l[1] + "/" + l[2] + (l[3] == 1 ? "N" : "")
                        + " -> solar " + back[0] + "/" + back[1] + "/" + back[2]);
                return;
            }
            checked++;
        }
        checkTrue("roundTripCheckedMany", checked > 5000);
    }

    private static void testCanChi() {
        checkEq("year2024", "Giáp Thìn", LunarCalendar.getYearCanChi(2024));
        checkEq("year2025", "Ất Tỵ", LunarCalendar.getYearCanChi(2025));
        checkEq("year2026", "Bính Ngọ", LunarCalendar.getYearCanChi(2026));
        checkEq("year2027", "Đinh Mùi", LunarCalendar.getYearCanChi(2027));
        // Month 1 of Bính Ngọ (2026) -> Canh Dần (Bính/Tân -> Canh Dần)
        checkEq("month1_2026", "Canh Dần", LunarCalendar.getMonthCanChi(1, 2026));
        // Month 11 of Bính Ngọ (2026) -> Canh Tý
        checkEq("month11_2026", "Canh Tý", LunarCalendar.getMonthCanChi(11, 2026));
        // Tet 2026 (17/02/2026) day jd = 2461089 -> Can=(jd+9)%10=8 (Nhâm), Chi=(jd+1)%12=10 (Tuất)
        int jdTet2026 = LunarCalendar.jdFromDate(17, 2, 2026);
        checkEq("weekdayTet2026", "Thứ Ba", LunarCalendar.getWeekdayName(jdTet2026));
        checkEq("dayCanChiTet2026", "Nhâm Tuất", LunarCalendar.getDayCanChi(jdTet2026));
        // Giờ Tý of Nhâm day (Đinh/Nhâm -> Canh Tý)
        checkEq("hourTyTet2026", "Canh Tý", LunarCalendar.getHourTyCanChi(jdTet2026));
        // Known reference: 2000-01-01 is Mậu Ngọ
        int jd2000 = LunarCalendar.jdFromDate(1, 1, 2000);
        checkEq("dayCanChi2000_01_01", "Mậu Ngọ", LunarCalendar.getDayCanChi(jd2000));
    }

    private static void testHoangDaoHours() {
        // There are always exactly 6 auspicious hours in a Vietnamese lunar day
        // For Tuất day (17/02/2026, chi=10, Thìn/Tuất group): Dần(2), Thìn(4), Tỵ(5), Thân(8), Dậu(9), Hợi(11)
        int jdTuat = LunarCalendar.jdFromDate(17, 2, 2026);
        int[] tuatIdx = LunarCalendar.getHoangDaoHourIndices(jdTuat);
        checkEq("hoangDaoTuatCount", 6, tuatIdx.length);
        checkEq("hoangDaoTuat0", 2, tuatIdx[0]);
        checkEq("hoangDaoTuat1", 4, tuatIdx[1]);
        checkEq("hoangDaoTuat2", 5, tuatIdx[2]);
        checkEq("hoangDaoTuat3", 8, tuatIdx[3]);
        checkEq("hoangDaoTuat4", 9, tuatIdx[4]);
        checkEq("hoangDaoTuat5", 11, tuatIdx[5]);
        String formatted = LunarCalendar.getHoangDaoHoursText(jdTuat);
        checkTrue("hoangDaoTextHasDan", formatted.contains("Dần (3-5h)"));
        checkTrue("hoangDaoTextHasHoi", formatted.contains("Hợi (21-23h)"));

        String[] chips = LunarCalendar.getHoangDaoChipLabels(jdTuat);
        checkEq("hoangDaoChipCount", 6, chips.length);
        checkEq("hoangDaoChip0", "Dần 3-5h", chips[0]);
        checkEq("hoangDaoChip5", "Hợi 21-23h", chips[5]);

        // For Ngọ day (01/01/2000, chi=6, Tý/Ngọ group): Tý(0), Sửu(1), Mão(3), Ngọ(6), Thân(8), Dậu(9)
        int jdNgo = LunarCalendar.jdFromDate(1, 1, 2000);
        int[] ngoIdx = LunarCalendar.getHoangDaoHourIndices(jdNgo);
        checkEq("hoangDaoNgo0", 0, ngoIdx[0]);
        checkEq("hoangDaoNgo1", 1, ngoIdx[1]);
        checkEq("hoangDaoNgo2", 3, ngoIdx[2]);
        checkEq("hoangDaoNgo3", 6, ngoIdx[3]);
        checkEq("hoangDaoNgo4", 8, ngoIdx[4]);
        checkEq("hoangDaoNgo5", 9, ngoIdx[5]);
    }

    private static void testTietKhi() {
        // 2026-12-22 is Đông Chí (Winter Solstice, sun longitude 270°)
        int jdSolstice = LunarCalendar.jdFromDate(22, 12, 2026);
        checkEq("dongChi2026", "Đông chí", LunarCalendar.getTietKhi(jdSolstice));
        // 2026-06-21 is Hạ Chí
        int jdSummer = LunarCalendar.jdFromDate(21, 6, 2026);
        checkEq("haChi2026", "Hạ chí", LunarCalendar.getTietKhi(jdSummer));
    }

    private static void testRamAndMung1Flags() {
        LunarDate tet = LunarCalendar.getLunarDate(17, 2, 2026);
        checkTrue("tetIsMung1", tet.isMung1());
        checkTrue("tetNotRam", !tet.isRam());
        checkEq("tetShortLabel", "1/1", tet.shortLabel());

        LunarDate ram = LunarCalendar.getLunarDate(3, 3, 2026); // 15/1 Bính Ngọ
        checkTrue("ramIsRam", ram.isRam());
        checkTrue("ramNotMung1", !ram.isMung1());
        checkEq("ramShortLabel", "15", ram.shortLabel());
    }

    private static void testMonthLength() {
        checkEq("feb2024Leap", 29, LunarCalendar.daysInSolarMonth(2, 2024));
        checkEq("feb2026Common", 28, LunarCalendar.daysInSolarMonth(2, 2026));
        checkEq("dec2026", 31, LunarCalendar.daysInSolarMonth(12, 2026));
        checkEq("apr2026", 30, LunarCalendar.daysInSolarMonth(4, 2026));
        checkEq("feb2000", 29, LunarCalendar.daysInSolarMonth(2, 2000));
        checkEq("feb1900", 28, LunarCalendar.daysInSolarMonth(2, 1900));
    }

    private static void testInvalidInputThrows() {
        checkThrows("badMonth", IllegalArgumentException.class,
                () -> LunarCalendar.solarToLunar(1, 13, 2026));
        checkThrows("badDay", IllegalArgumentException.class,
                () -> LunarCalendar.solarToLunar(30, 2, 2026));
        checkThrows("badYearLow", IllegalArgumentException.class,
                () -> LunarCalendar.solarToLunar(1, 1, 1800));
        checkThrows("badLunarMonth", IllegalArgumentException.class,
                () -> LunarCalendar.lunarToSolar(1, 0, 2026, false));
    }

    private static void checkPureGrayscale(String name, int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        checkTrue(name + " is pure neutral gray (no blue tint)", r == g && g == b);
    }

    private static double relativeLuminance(int argb) {
        double r = channelLin(((argb >> 16) & 0xFF) / 255.0);
        double g = channelLin(((argb >> 8) & 0xFF) / 255.0);
        double b = channelLin((argb & 0xFF) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double channelLin(double c) {
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double contrastRatio(int fg, int bg) {
        double l1 = relativeLuminance(fg);
        double l2 = relativeLuminance(bg);
        double hi = Math.max(l1, l2);
        double lo = Math.min(l1, l2);
        return (hi + 0.05) / (lo + 0.05);
    }

    private static void testThemePalettePureBlackAndWhite() {
        // Dark mode MUST use true black #000000 and ZERO blue tint anywhere!
        checkEq("darkBgIsTrueBlack", 0xFF000000, ThemePalette.DARK.background);
        checkEq("lightBgIsWhite", 0xFFFFFFFF, ThemePalette.LIGHT.background);
        checkEq("darkTextPrimaryIsWhite", 0xFFFFFFFF, ThemePalette.DARK.textPrimary);
        checkEq("lightTextPrimaryIsBlack", 0xFF000000, ThemePalette.LIGHT.textPrimary);

        ThemePalette[] palettes = { ThemePalette.DARK, ThemePalette.LIGHT };
        for (int i = 0; i < palettes.length; i++) {
            ThemePalette p = palettes[i];
            String tag = i == 0 ? "dark" : "light";
            checkPureGrayscale(tag + ".bg", p.background);
            checkPureGrayscale(tag + ".surface", p.surface);
            checkPureGrayscale(tag + ".surfaceElevated", p.surfaceElevated);
            checkPureGrayscale(tag + ".border", p.border);
            checkPureGrayscale(tag + ".ripple", p.ripple);
            checkPureGrayscale(tag + ".textPrimary", p.textPrimary);
            checkPureGrayscale(tag + ".textSecondary", p.textSecondary);
            checkPureGrayscale(tag + ".textMuted", p.textMuted);
            checkPureGrayscale(tag + ".textDisabled", p.textDisabled);
            checkPureGrayscale(tag + ".accentBg", p.accentBg);
            checkPureGrayscale(tag + ".accentText", p.accentText);

            // WCAG 2.1 AA >= 4.5:1 on BOTH background and surface
            checkTrue(tag + ".textPrimary>=4.5bg", contrastRatio(p.textPrimary, p.background) >= 4.5);
            checkTrue(tag + ".textSecondary>=4.5bg", contrastRatio(p.textSecondary, p.background) >= 4.5);
            checkTrue(tag + ".textMuted>=4.5bg", contrastRatio(p.textMuted, p.background) >= 4.5);
            checkTrue(tag + ".textMuted>=4.5surface", contrastRatio(p.textMuted, p.surface) >= 4.5);
            checkTrue(tag + ".accentContrast>=4.5", contrastRatio(p.accentText, p.accentBg) >= 4.5);
        }
    }

    private static void testNoteValidation() {
        checkEq("validTitle", "Mua hoa cúng rằm", NoteValidation.normalizeTitle("  Mua hoa cúng rằm  "));
        checkThrows("emptyTitle", IllegalArgumentException.class,
                () -> NoteValidation.normalizeTitle("   "));
        checkEq("dateKey", "2026-12-30", NoteValidation.formatDateKey(30, 12, 2026));
        checkEq("dateKeyPad", "2026-01-05", NoteValidation.formatDateKey(5, 1, 2026));
        checkEq("validTime", "07:30", NoteValidation.formatTime(7, 30));
        checkThrows("badHour", IllegalArgumentException.class,
                () -> NoteValidation.formatTime(24, 0));
        checkThrows("badMinute", IllegalArgumentException.class,
                () -> NoteValidation.formatTime(7, 60));
    }

    private static void testLunarDateFormatting() {
        LunarDate d = LunarCalendar.getLunarDate(30, 12, 2026);
        checkEq("weekdayWed", "Thứ Tư", LunarCalendar.getWeekdayName(d.jd));
        checkTrue("fullTextHasYear", d.fullDateText().contains("Bính Ngọ"));
        checkTrue("fullTextHasDayMonth", d.fullDateText().contains("22/11"));
    }
}
