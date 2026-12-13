package selfmc.service;

import selfmc.i18n.I18n;
import selfmc.util.FileUtil;
import selfmc.util.Json;
import selfmc.util.OsUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class JavaManager {
    private final DownloadService download;

    public JavaManager(DownloadService download) {
        this.download = download;
    }

    public int requiredJavaMajor(String mcVersionId, Path versionJsonPath) {
        return requiredJavaMajor(mcVersionId, versionJsonPath, null);
    }

    public int requiredJavaMajor(String mcVersionId, Path versionJsonPath, String profileId) {
        // Cleanroom (Forge fork for 1.12.2) requires Java 21+.
        String hint = ((profileId == null ? "" : profileId) + " " + (mcVersionId == null ? "" : mcVersionId)).toLowerCase(Locale.ROOT);
        if (hint.contains("cleanroom")) {
            return 21;
        }
        // Try to read from version json
        if (versionJsonPath != null && Files.exists(versionJsonPath)) {
            try {
                Object root = Json.parse(FileUtil.readString(versionJsonPath));
                Map<String, Object> m = Json.obj(root);
                if (m != null) {
                    // Also detect cleanroom from json id/inheritsFrom
                    String id = Json.getStr(m, "id");
                    String inh = Json.getStr(m, "inheritsFrom");
                    String combo = ((id == null ? "" : id) + " " + (inh == null ? "" : inh)).toLowerCase(Locale.ROOT);
                    if (combo.contains("cleanroom")) return 21;
                    Map<String, Object> jv = Json.obj(m.get("javaVersion"));
                    if (jv != null) {
                        int major = Json.numInt(jv.get("majorVersion"), 0);
                        if (major > 0) return major;
                    }
                }
            } catch (Exception ignored) {}
        }
        return heuristicJavaMajor(mcVersionId);
    }

    public static int heuristicJavaMajor(String mcVersion) {
        if (mcVersion == null) return 17;
        // parse like 1.20.4, 1.16.5, 24w10a etc.
        String v = mcVersion.trim();
        // snapshots like 24w... -> 21 (modern)
        if (v.matches("\\d{2}w.*")) return 21;
        // old style like 1.2.5
        String[] parts = v.split("\\.");
        try {
            if (parts.length >= 2) {
                int major = Integer.parseInt(parts[0]);
                int minor = Integer.parseInt(parts[1]);
                int patch = parts.length >= 3 ? parseIntSafe(parts[2]) : 0;
                if (major == 1) {
                    if (minor <= 16) return 8;
                    if (minor <= 17) return 17; // 1.17 needs 16+ but 17 is fine
                    if (minor <= 20) {
                        // 1.20.5+ needs 21
                        if (minor == 20 && patch >= 5) return 21;
                        return 17;
                    }
                    return 17;
                }
                // 26.x etc future
                if (major >= 21) return 21;
            }
        } catch (Exception ignored) {}
        // If it looks like a modern release (1.21+)
        if (v.startsWith("1.21") || v.startsWith("1.22") || v.startsWith("1.23")) return 21;
        return 17;
    }

    private static int parseIntSafe(String s) {
        try {
            StringBuilder sb = new StringBuilder();
            for (char c : s.toCharArray()) {
                if (Character.isDigit(c) || (sb.length() == 0 && c == '-')) sb.append(c);
                else break;
            }
            if (sb.length() == 0) return 0;
            return Integer.parseInt(sb.toString());
        } catch (Exception e) { return 0; }
    }

    public String resolveJava(int requiredMajor, String configuredPath) throws Exception {
        // 1. configured path
        if (configuredPath != null && !configuredPath.isBlank()) {
            if (isJavaUsable(configuredPath.trim(), requiredMajor)) return configuredPath.trim();
        }
        // 2. managed runtime
        Path managed = findManagedJava(requiredMajor);
        if (managed != null) return managed.toString();

        // 3. JAVA_HOME
        String javaHome = System.getenv("JAVA_HOME");
        if (javaHome != null && !javaHome.isBlank()) {
            Path p = Path.of(javaHome, "bin", OsUtil.getJavaExecutableName());
            if (isJavaUsable(p.toString(), requiredMajor)) return p.toString();
        }

        // 4. system java on PATH
        String sys = findSystemJava(requiredMajor);
        if (sys != null) return sys;

        return null;
    }

    public boolean isJavaUsable(String javaPath, int requiredMajor) {
        try {
            int major = readJavaMajor(javaPath);
            return major >= requiredMajor;
        } catch (Exception e) {
            return false;
        }
    }

    public int readJavaMajor(String javaPath) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(javaPath, "-version");
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String out;
        try (InputStream in = p.getInputStream()) {
            out = new String(in.readAllBytes());
        }
        p.waitFor(5, TimeUnit.SECONDS);
        return parseMajorFromVersionOutput(out);
    }

    public static int parseMajorFromVersionOutput(String out) {
        if (out == null) return 0;
        // look for "version \"1.8.0_...\"" or "version \"17.0.2\""
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("version\\s+\"([^\"]+)\"").matcher(out);
        if (m.find()) {
            String v = m.group(1);
            if (v.startsWith("1.")) {
                // 1.8.x -> 8
                String[] parts = v.split("\\.");
                if (parts.length >= 2) return parseIntSafe(parts[1]);
            } else {
                String[] parts = v.split("\\.");
                return parseIntSafe(parts[0]);
            }
        }
        // fallback: find a number
        java.util.regex.Matcher m2 = java.util.regex.Pattern.compile("(\\d+)").matcher(out);
        if (m2.find()) return parseIntSafe(m2.group(1));
        return 0;
    }

    private String findSystemJava(int requiredMajor) {
        // try 'java' on PATH
        String name = OsUtil.getJavaExecutableName();
        String candidate = name; // rely on PATH
        if (isJavaUsable(candidate, requiredMajor)) return candidate;
        // try common linux locations
        if (OsUtil.isLinux()) {
            String[] common = {
                    "/usr/lib/jvm/default-runtime/bin/java",
                    "/usr/lib/jvm/java-" + requiredMajor + "-openjdk/bin/java",
                    "/usr/lib/jvm/java-" + requiredMajor + "-jdk/bin/java",
                    "/usr/bin/java"
            };
            for (String c : common) {
                if (Files.exists(Path.of(c)) && isJavaUsable(c, requiredMajor)) return c;
            }
            // scan /usr/lib/jvm
            try {
                Path jvm = Path.of("/usr/lib/jvm");
                if (Files.isDirectory(jvm)) {
                    try (var stream = Files.list(jvm)) {
                        for (Path p : stream.sorted(Comparator.reverseOrder()).toList()) {
                            Path bin = p.resolve("bin/java");
                            if (Files.exists(bin) && isJavaUsable(bin.toString(), requiredMajor)) return bin.toString();
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    private Path findManagedJava(int requiredMajor) {
        Path base = OsUtil.getAppDir().resolve("runtime").resolve("java-" + requiredMajor);
        if (!Files.isDirectory(base)) return null;
        // look for bin/java inside
        Path direct = base.resolve("bin").resolve(OsUtil.getJavaExecutableName());
        if (Files.exists(direct)) return direct;
        // sometimes extracted into a single subdir
        try (var stream = Files.list(base)) {
            for (Path p : stream.toList()) {
                if (Files.isDirectory(p)) {
                    Path bin = p.resolve("bin").resolve(OsUtil.getJavaExecutableName());
                    if (Files.exists(bin)) return bin;
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    public String installJava(int major, Consumer<String> log, Consumer<Double> progress) throws Exception {
        String os = switch (OsUtil.getOs()) {
            case LINUX -> "linux";
            case WINDOWS -> "windows";
            case MACOS -> "mac";
            default -> "linux";
        };
        String arch = OsUtil.getArch();
        // Adoptium arch naming: x64, aarch64, x86
        String url = "https://api.adoptium.net/v3/binary/latest/" + major + "/ga/" + os + "/" + arch + "/jre/hotspot/normal/eclipse?project=jdk";
        log.accept(I18n.getLocale().get("svc.java_downloading", major, os, arch));
        log.accept(url);

        Path runtimeDir = OsUtil.getAppDir().resolve("runtime").resolve("java-" + major);
        FileUtil.deleteRecursive(runtimeDir);
        Files.createDirectories(runtimeDir);

        String ext = OsUtil.isWindows() ? ".zip" : ".tar.gz";
        Path archive = OsUtil.getAppDir().resolve("cache").resolve("java-" + major + ext);
        Files.createDirectories(archive.getParent());
        download.downloadToFile(url, archive, progress);

        log.accept(I18n.getLocale().get("svc.java_extracting", major));
        if (ext.equals(".zip")) {
            extractZip(archive, runtimeDir);
        } else {
            extractTarGz(archive, runtimeDir);
        }
        // make executable
        Path javaBin = findManagedJava(major);
        if (javaBin == null) {
            throw new IOException(I18n.getLocale().get("svc.java_not_found", runtimeDir));
        }
        javaBin.toFile().setExecutable(true);
        // also chmod bin/*
        Path binDir = javaBin.getParent();
        if (binDir != null && Files.isDirectory(binDir)) {
            try (var s = Files.list(binDir)) {
                s.forEach(p -> p.toFile().setExecutable(true));
            } catch (Exception ignored) {}
        }
        log.accept(I18n.getLocale().get("svc.java_ready", major, javaBin));
        try { Files.deleteIfExists(archive); } catch (Exception ignored) {}
        return javaBin.toString();
    }

    private void extractTarGz(Path archive, Path targetDir) throws Exception {
        // use system tar (available on linux)
        ProcessBuilder pb = new ProcessBuilder("tar", "-xzf", archive.toAbsolutePath().toString(), "-C", targetDir.toAbsolutePath().toString());
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String out;
        try (InputStream in = p.getInputStream()) { out = new String(in.readAllBytes()); }
        int code = p.waitFor();
        if (code != 0) {
            throw new IOException("tar failed (" + code + "): " + out);
        }
    }

    private void extractZip(Path archive, Path targetDir) throws Exception {
        try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(Files.newInputStream(archive))) {
            java.util.zip.ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                Path out = targetDir.resolve(e.getName()).normalize();
                if (!out.startsWith(targetDir)) throw new IOException("Zip entry outside target: " + e.getName());
                if (e.isDirectory()) {
                    Files.createDirectories(out);
                } else {
                    Files.createDirectories(out.getParent());
                    try (var os = Files.newOutputStream(out)) {
                        zis.transferTo(os);
                    }
                }
            }
        }
    }
}
