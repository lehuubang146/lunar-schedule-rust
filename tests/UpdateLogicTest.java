import com.amlich.core.UpdateLogic;

/**
 * Dependency-free unit tests for semantic version comparison and GitHub Releases parsing.
 */
public final class UpdateLogicTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        testVersionComparison();
        testFormatSize();
        testExtractReleaseFields();
        testPickApkAssetUrl();
        testNoApkAssetReturnsNull();
        testShouldAutoCheck();

        System.out.println("UPDATE LOGIC RESULTS: " + passed + " passed, " + failed + " failed");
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

    private static void testVersionComparison() {
        checkTrue("patchNewer", UpdateLogic.isNewerVersion("v1.0.1", "1.0.0"));
        checkTrue("minorMultiDigit", UpdateLogic.isNewerVersion("v1.10.0", "1.2.0"));
        checkTrue("majorNewer", UpdateLogic.isNewerVersion("2.0.0", "1.9.9"));
        checkTrue("sameNotNewer", !UpdateLogic.isNewerVersion("v1.0.0", "1.0.0"));
        checkTrue("sameNoPrefix", !UpdateLogic.isNewerVersion("1.0.0", "v1.0.0"));
        checkTrue("olderNotNewer", !UpdateLogic.isNewerVersion("v0.9.9", "1.0.0"));
        checkTrue("extraSegment", UpdateLogic.isNewerVersion("v1.0.0.1", "1.0.0"));
        checkTrue("nullSafe", !UpdateLogic.isNewerVersion(null, "1.0.0"));
        checkTrue("emptySafe", !UpdateLogic.isNewerVersion("", "1.0.0"));
        checkEq("normalizePrefix", "1.2.3", UpdateLogic.normalizeTag("V1.2.3"));
        checkEq("normalizePlain", "1.2.3", UpdateLogic.normalizeTag(" 1.2.3 "));
    }

    private static void testFormatSize() {
        checkEq("bytes", "512 B", UpdateLogic.formatSize(512));
        checkEq("kb", "42 KB", UpdateLogic.formatSize(42 * 1024));
        checkEq("mb", "1.5 MB", UpdateLogic.formatSize(1536 * 1024));
        checkEq("unknown", "", UpdateLogic.formatSize(0));
    }

    private static void testExtractReleaseFields() {
        String sample = "{\n"
                + "  \"tag_name\": \"v1.1.0\",\n"
                + "  \"name\": \"Âm Lịch 1.1.0\",\n"
                + "  \"body\": \"Sửa lỗi nhỏ\\nThêm tiện ích mới\",\n"
                + "  \"html_url\": \"https://github.com/lehuubang146/lunar-schedule-rust/releases/tag/v1.1.0\",\n"
                + "  \"assets\": [\n"
                + "    {\n"
                + "      \"name\": \"notes.txt\",\n"
                + "      \"size\": 120,\n"
                + "      \"browser_download_url\": \"https://example.com/notes.txt\"\n"
                + "    },\n"
                + "    {\n"
                + "      \"name\": \"am-lich-v1.1.0.apk\",\n"
                + "      \"size\": 48123,\n"
                + "      \"browser_download_url\": \"https://github.com/lehuubang146/lunar-schedule-rust/releases/download/v1.1.0/am-lich-v1.1.0.apk\"\n"
                + "    }\n"
                + "  ]\n"
                + "}";
        UpdateLogic.ReleaseInfo info = UpdateLogic.parseLatestReleaseJson(sample);
        checkTrue("parsedNotNull", info != null);
        checkEq("tag", "v1.1.0", info.tagName);
        checkEq("apkUrl",
                "https://github.com/lehuubang146/lunar-schedule-rust/releases/download/v1.1.0/am-lich-v1.1.0.apk",
                info.apkUrl);
        checkEq("apkName", "am-lich-v1.1.0.apk", info.apkName);
        checkEq("apkSize", 48123L, info.apkSize);
        checkEq("body", "Sửa lỗi nhỏ\nThêm tiện ích mới", info.notes);
    }

    private static void testPickApkAssetUrl() {
        String sample = "{\"tag_name\":\"v2.0.0\",\"body\":\"ok\",\"assets\":["
                + "{\"name\":\"app.APK\",\"size\":50000,\"browser_download_url\":\"https://x/app.APK\"}]}";
        UpdateLogic.ReleaseInfo info = UpdateLogic.parseLatestReleaseJson(sample);
        checkTrue("caseInsensitiveApk", info != null);
        checkEq("url", "https://x/app.APK", info.apkUrl);
    }

    private static void testNoApkAssetReturnsNull() {
        String sample = "{\"tag_name\":\"v1.0.1\",\"body\":\"source only\",\"assets\":[]}";
        checkEq("noAssets", null, UpdateLogic.parseLatestReleaseJson(sample));
        checkEq("nullJson", null, UpdateLogic.parseLatestReleaseJson(null));
        checkEq("emptyJson", null, UpdateLogic.parseLatestReleaseJson(""));
    }

    private static void testShouldAutoCheck() {
        long interval = UpdateLogic.AUTO_CHECK_INTERVAL_MS;
        // Must NOT lock out auto-checks for 24 hours; check interval should be <= 5 minutes
        checkTrue("intervalResponsive", interval > 0 && interval <= 5L * 60L * 1000L);
        checkTrue("neverChecked", UpdateLogic.shouldAutoCheck(0L, 1_000_000L));
        checkTrue("recentCheckSkips", !UpdateLogic.shouldAutoCheck(1_000_000L, 1_000_000L + 10_000L));
        checkTrue("elapsedTriggersCheck", UpdateLogic.shouldAutoCheck(1_000_000L, 1_000_000L + interval));
        checkTrue("clockRollbackTriggersCheck", UpdateLogic.shouldAutoCheck(2_000_000L, 1_000_000L));
    }
}
