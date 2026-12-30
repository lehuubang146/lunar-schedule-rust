package com.amlich.core;

import java.util.Locale;

/**
 * Pure, dependency-free version comparison and GitHub Releases JSON parsing.
 */
public final class UpdateLogic {
    public static final String GITHUB_OWNER = "lehuubang146";
    public static final String GITHUB_REPO = "lunar-schedule-rust";
    public static final String LATEST_RELEASE_API =
            "https://api.github.com/repos/" + GITHUB_OWNER + "/" + GITHUB_REPO + "/releases/latest";
    /** Check at most once every 2 minutes on open/resume (light on data, responsive on new releases). */
    public static final long AUTO_CHECK_INTERVAL_MS = 2L * 60L * 1000L;

    public static boolean shouldAutoCheck(long lastCheckMs, long nowMs) {
        if (lastCheckMs <= 0L) {
            return true;
        }
        long elapsed = nowMs - lastCheckMs;
        return elapsed < 0L || elapsed >= AUTO_CHECK_INTERVAL_MS;
    }

    private UpdateLogic() {
    }

    public static final class ReleaseInfo {
        public final String tagName;
        public final String apkName;
        public final String apkUrl;
        public final long apkSize;
        public final String notes;

        public ReleaseInfo(String tagName, String apkName, String apkUrl, long apkSize, String notes) {
            this.tagName = tagName;
            this.apkName = apkName;
            this.apkUrl = apkUrl;
            this.apkSize = apkSize;
            this.notes = notes == null ? "" : notes;
        }
    }

    public static String normalizeTag(String tag) {
        if (tag == null) {
            return "";
        }
        String t = tag.trim();
        if (t.startsWith("v") || t.startsWith("V")) {
            t = t.substring(1).trim();
        }
        return t;
    }

    /**
     * Returns true iff candidateTag represents a strictly newer numeric semver than currentVersion.
     */
    public static boolean isNewerVersion(String candidateTag, String currentVersion) {
        int[] cand = parseNumericParts(candidateTag);
        int[] curr = parseNumericParts(currentVersion);
        if (cand.length == 0 || curr.length == 0) {
            return false;
        }
        int n = Math.max(cand.length, curr.length);
        for (int i = 0; i < n; i++) {
            int a = i < cand.length ? cand[i] : 0;
            int b = i < curr.length ? curr[i] : 0;
            if (a != b) {
                return a > b;
            }
        }
        return false;
    }

    private static int[] parseNumericParts(String version) {
        String norm = normalizeTag(version);
        if (norm.isEmpty()) {
            return new int[0];
        }
        int dash = norm.indexOf('-');
        if (dash >= 0) {
            norm = norm.substring(0, dash);
        }
        String[] raw = norm.split("\\.");
        int[] parts = new int[raw.length];
        int count = 0;
        for (int i = 0; i < raw.length; i++) {
            String s = raw[i].trim();
            if (s.isEmpty()) {
                continue;
            }
            int val = 0;
            boolean hasDigit = false;
            for (int j = 0; j < s.length(); j++) {
                char c = s.charAt(j);
                if (c >= '0' && c <= '9') {
                    val = val * 10 + (c - '0');
                    hasDigit = true;
                } else {
                    break;
                }
            }
            if (!hasDigit) {
                break;
            }
            parts[count++] = val;
        }
        int[] out = new int[count];
        System.arraycopy(parts, 0, out, 0, count);
        return out;
    }

    public static String formatSize(long bytes) {
        if (bytes <= 0) {
            return "";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return Math.round(bytes / 1024.0) + " KB";
        }
        double mb = bytes / (1024.0 * 1024.0);
        return String.format(Locale.US, "%.1f MB", mb);
    }

    /**
     * Parses a GitHub Releases API JSON response and extracts the first .apk asset.
     * Returns null if malformed or if no .apk asset exists.
     */
    public static ReleaseInfo parseLatestReleaseJson(String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        String tag = extractTopLevelString(json, "tag_name");
        if (tag == null || tag.isEmpty()) {
            return null;
        }
        String body = extractTopLevelString(json, "body");

        int assetsStart = findTopLevelKeyValueStart(json, "assets");
        if (assetsStart < 0 || json.charAt(assetsStart) != '[') {
            return null;
        }
        int assetsEnd = findMatchingBracket(json, assetsStart, '[', ']');
        if (assetsEnd < 0) {
            return null;
        }

        int pos = assetsStart + 1;
        while (pos < assetsEnd) {
            int objStart = json.indexOf('{', pos);
            if (objStart < 0 || objStart >= assetsEnd) {
                break;
            }
            int objEnd = findMatchingBracket(json, objStart, '{', '}');
            if (objEnd < 0 || objEnd > assetsEnd) {
                break;
            }
            String obj = json.substring(objStart, objEnd + 1);
            String name = extractTopLevelString(obj, "name");
            String url = extractTopLevelString(obj, "browser_download_url");
            long size = extractTopLevelLong(obj, "size");
            if (name != null && url != null && name.toLowerCase(Locale.US).endsWith(".apk")) {
                return new ReleaseInfo(tag, name, url, size, body == null ? "" : body);
            }
            pos = objEnd + 1;
        }
        return null;
    }

    private static String extractTopLevelString(String obj, String key) {
        int valStart = findTopLevelKeyValueStart(obj, key);
        if (valStart < 0 || valStart >= obj.length() || obj.charAt(valStart) != '"') {
            return null;
        }
        return readJsonString(obj, valStart, null);
    }

    private static long extractTopLevelLong(String obj, String key) {
        int valStart = findTopLevelKeyValueStart(obj, key);
        if (valStart < 0 || valStart >= obj.length()) {
            return 0L;
        }
        long val = 0L;
        boolean any = false;
        int i = valStart;
        while (i < obj.length()) {
            char c = obj.charAt(i);
            if (c >= '0' && c <= '9') {
                val = val * 10L + (c - '0');
                any = true;
                i++;
            } else {
                break;
            }
        }
        return any ? val : 0L;
    }

    /**
     * Finds the index of the first non-whitespace char of the value for a depth-1 JSON object key.
     */
    private static int findTopLevelKeyValueStart(String json, String targetKey) {
        int i = skipWs(json, 0);
        if (i >= json.length() || json.charAt(i) != '{') {
            return -1;
        }
        i++;
        int depth = 1;
        int[] nextPos = new int[1];
        while (i < json.length()) {
            char c = json.charAt(i);
            if (depth == 1 && c == '"') {
                String key = readJsonString(json, i, nextPos);
                int afterKey = skipWs(json, nextPos[0]);
                if (afterKey < json.length() && json.charAt(afterKey) == ':') {
                    int valStart = skipWs(json, afterKey + 1);
                    if (targetKey.equals(key)) {
                        return valStart;
                    }
                    i = skipJsonValue(json, valStart);
                    continue;
                }
                i = afterKey;
                continue;
            } else if (c == '"') {
                readJsonString(json, i, nextPos);
                i = nextPos[0];
                continue;
            } else if (c == '{' || c == '[') {
                depth++;
            } else if (c == '}' || c == ']') {
                depth--;
                if (depth == 0) {
                    return -1;
                }
            }
            i++;
        }
        return -1;
    }

    private static int skipJsonValue(String json, int start) {
        if (start >= json.length()) {
            return json.length();
        }
        char c = json.charAt(start);
        if (c == '"') {
            int[] next = new int[1];
            readJsonString(json, start, next);
            return next[0];
        }
        if (c == '{') {
            int end = findMatchingBracket(json, start, '{', '}');
            return end >= 0 ? end + 1 : json.length();
        }
        if (c == '[') {
            int end = findMatchingBracket(json, start, '[', ']');
            return end >= 0 ? end + 1 : json.length();
        }
        int i = start;
        while (i < json.length()) {
            char ch = json.charAt(i);
            if (ch == ',' || ch == '}' || ch == ']') {
                return i;
            }
            i++;
        }
        return i;
    }

    private static int findMatchingBracket(String json, int start, char open, char close) {
        int depth = 0;
        int i = start;
        int[] next = new int[1];
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '"') {
                readJsonString(json, i, next);
                i = next[0];
                continue;
            }
            if (c == open) {
                depth++;
            } else if (c == close) {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
            i++;
        }
        return -1;
    }

    private static String readJsonString(String json, int quoteIndex, int[] outNextIndex) {
        StringBuilder sb = new StringBuilder();
        int i = quoteIndex + 1;
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '"') {
                if (outNextIndex != null) {
                    outNextIndex[0] = i + 1;
                }
                return sb.toString();
            }
            if (c == '\\' && i + 1 < json.length()) {
                char esc = json.charAt(i + 1);
                switch (esc) {
                    case '"': sb.append('"'); i += 2; break;
                    case '\\': sb.append('\\'); i += 2; break;
                    case '/': sb.append('/'); i += 2; break;
                    case 'n': sb.append('\n'); i += 2; break;
                    case 'r': sb.append('\r'); i += 2; break;
                    case 't': sb.append('\t'); i += 2; break;
                    case 'b': sb.append('\b'); i += 2; break;
                    case 'f': sb.append('\f'); i += 2; break;
                    case 'u':
                        if (i + 5 < json.length()) {
                            String hex = json.substring(i + 2, i + 6);
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                                i += 6;
                            } catch (NumberFormatException e) {
                                sb.append(esc);
                                i += 2;
                            }
                        } else {
                            sb.append(esc);
                            i += 2;
                        }
                        break;
                    default:
                        sb.append(esc);
                        i += 2;
                        break;
                }
            } else {
                sb.append(c);
                i++;
            }
        }
        if (outNextIndex != null) {
            outNextIndex[0] = json.length();
        }
        return sb.toString();
    }

    private static int skipWs(String s, int i) {
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') {
                i++;
            } else {
                break;
            }
        }
        return i;
    }
}
