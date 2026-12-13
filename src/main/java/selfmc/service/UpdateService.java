package selfmc.service;

import selfmc.i18n.I18n;
import selfmc.util.Json;
import selfmc.util.OsUtil;

import java.nio.file.Path;
import java.util.*;
import java.util.Locale;

public class UpdateService {
    public static final String CURRENT_VERSION = "11.0_BETA";
    public static final String REPO = "daanilll/SelfMC";
    public static final String RELEASES_URL = "https://api.github.com/repos/" + REPO + "/releases";

    private final DownloadService download;

    public UpdateService(DownloadService download) {
        this.download = download;
    }

    public static class ReleaseInfo {
        public String tag;
        public String version; // normalized without v
        public String name;
        public String body;
        public boolean prerelease;
        public String htmlUrl;
        public String assetName;
        public String assetUrl;
        public long assetSize;
        public String publishedAt;

        public String displayVersion() { return tag != null ? tag : version; }
    }

    public static class UpdateCheckResult {
        public ReleaseInfo latestStable;
        public ReleaseInfo latestBeta;
        public String error;
    }

    public UpdateCheckResult check() {
        UpdateCheckResult r = new UpdateCheckResult();
        try {
            String json = download.getString(RELEASES_URL);
            Object root = Json.parse(json);
            List<Object> arr = Json.arr(root);
            if (arr == null) {
                r.error = I18n.getLocale().get("svc.github_parse_error");
                return r;
            }
            for (Object o : arr) {
                Map<String, Object> m = Json.obj(o);
                if (m == null) continue;
                ReleaseInfo info = parseRelease(m);
                if (info == null || info.version == null) continue;
                // Do not show releases without a downloadable Arch package asset
                if (info.assetUrl == null || info.assetUrl.isBlank() || info.assetName == null || info.assetName.isBlank()) continue;
                if (info.prerelease || isBetaTag(info.tag)) {
                    if (r.latestBeta == null || compareVersions(info.version, r.latestBeta.version) > 0) r.latestBeta = info;
                } else {
                    if (r.latestStable == null || compareVersions(info.version, r.latestStable.version) > 0) r.latestStable = info;
                }
            }
        } catch (Exception e) {
            r.error = e.getMessage();
        }
        return r;
    }

    private ReleaseInfo parseRelease(Map<String, Object> m) {
        ReleaseInfo r = new ReleaseInfo();
        r.tag = Json.getStr(m, "tag_name");
        r.name = Json.getStr(m, "name");
        r.body = Json.getStr(m, "body");
        r.prerelease = Json.getBool(m, false, "prerelease");
        r.htmlUrl = Json.getStr(m, "html_url");
        r.publishedAt = Json.getStr(m, "published_at");
        r.version = normalizeVersion(r.tag);
        // find pkg asset
        List<Object> assets = Json.arr(m.get("assets"));
        if (assets != null) {
            for (Object ao : assets) {
                Map<String, Object> am = Json.obj(ao);
                if (am == null) continue;
                String name = Json.getStr(am, "name");
                String url = Json.getStr(am, "browser_download_url");
                if (name != null && name.endsWith(".pkg.tar.zst")) {
                    r.assetName = name;
                    r.assetUrl = url;
                    r.assetSize = Json.numLong(am.get("size"), 0);
                    break;
                }
            }
        }
        return r;
    }

    public static boolean isBetaTag(String tag) {
        if (tag == null) return false;
        String u = tag.toUpperCase(Locale.ROOT);
        return u.contains("BETA");
    }

    public static String normalizeVersion(String tag) {
        if (tag == null) return null;
        String v = tag.trim();
        if (v.startsWith("v") || v.startsWith("V")) v = v.substring(1);
        return v;
    }

    public static int compareVersions(String a, String b) {
        if (a == null && b == null) return 0;
        if (a == null) return -1;
        if (b == null) return 1;
        // split numeric and suffix (e.g. 1.2-BETA)
        String[] ap = splitVersion(a);
        String[] bp = splitVersion(b);
        int[] an = nums(ap[0]);
        int[] bn = nums(bp[0]);
        int n = Math.max(an.length, bn.length);
        for (int i = 0; i < n; i++) {
            int va = i < an.length ? an[i] : 0;
            int vb = i < bn.length ? bn[i] : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        // same numeric: release > beta
        boolean aBeta = ap[1].toLowerCase(Locale.ROOT).contains("beta");
        boolean bBeta = bp[1].toLowerCase(Locale.ROOT).contains("beta");
        if (aBeta == bBeta) return ap[1].compareToIgnoreCase(bp[1]);
        return aBeta ? -1 : 1;
    }

    private static String[] splitVersion(String v) {
        String s = v.trim();
        int idx = -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '-' || c == '_' || (Character.isLetter(c) && i > 0)) { idx = i; break; }
        }
        if (idx < 0) return new String[]{s, ""};
        String suffix = s.substring(idx).replaceFirst("^[\\-_]+", "");
        return new String[]{s.substring(0, idx), suffix};
    }

    private static int[] nums(String s) {
        String[] p = s.split("[^0-9]+");
        List<Integer> out = new ArrayList<>();
        for (String x : p) {
            if (x.isEmpty()) continue;
            try { out.add(Integer.parseInt(x)); } catch (Exception ignored) {}
        }
        return out.stream().mapToInt(i -> i).toArray();
    }

    public static boolean isUpdateAvailable(String current, String candidate) {
        return compareVersions(candidate, current) > 0;
    }

    public Path defaultDownloadPath(String assetName) {
        String name = (assetName == null || assetName.isBlank()) ? "selfmc-update.pkg.tar.zst" : assetName;
        return OsUtil.getAppDir().resolve("updates").resolve(name);
    }
}
