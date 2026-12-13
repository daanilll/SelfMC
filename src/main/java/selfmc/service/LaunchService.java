package selfmc.service;

import selfmc.i18n.I18n;
import selfmc.model.Account;
import selfmc.model.AppConfig;
import selfmc.util.FileUtil;
import selfmc.util.Json;
import selfmc.util.OsUtil;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class LaunchService {
    private final DownloadService download;

    public LaunchService(DownloadService download) {
        this.download = download;
    }

    public static class LaunchPlan {
        public final List<String> command;
        public final Path workDir;
        public LaunchPlan(List<String> command, Path workDir) { this.command = command; this.workDir = workDir; }
    }

    public Process launch(AppConfig config, String versionId, String javaPath, Consumer<String> log,
                          BiConsumer<Integer, Integer> progress, BooleanSupplier cancel) throws Exception {
        if (progress == null) progress = (a,b) -> {};
        if (cancel == null) cancel = () -> false;
        Path gameDir = config.resolveGameDir();
        Path versionsDir = gameDir.resolve("versions");
        Path versionDir = versionsDir.resolve(versionId);
        Path versionJson = versionDir.resolve(versionId + ".json");
        if (!Files.exists(versionJson)) {
            throw new IOException(I18n.getLocale().get("svc.version_not_found", versionJson));
        }

        log.accept(I18n.getLocale().get("svc.reading_profile"));
        Map<String, Object> version = loadMergedVersion(versionJson, versionsDir);
        if (cancel.getAsBoolean()) throw new InterruptedException(I18n.getLocale().get("svc.launch_cancelled"));

        log.accept(I18n.getLocale().get("svc.checking_libs"));
        List<Path> classpath = ensureLibraries(version, gameDir, log, cancel);
        if (cancel.getAsBoolean()) throw new InterruptedException(I18n.getLocale().get("svc.launch_cancelled"));

        // client jar
        String jarId = Json.getStr(version, "jar");
        if (jarId == null || jarId.isBlank()) jarId = Json.getStr(version, "id");
        Path clientJar = versionsDir.resolve(jarId).resolve(jarId + ".jar");
        ensureClientJar(version, jarId, clientJar, log, cancel);
        if (Files.exists(clientJar)) classpath.add(clientJar);

        // natives
        Path nativesDir = versionDir.resolve("natives");
        FileUtil.ensureDir(nativesDir);
        extractNatives(version, gameDir, nativesDir, log, cancel);
        if (cancel.getAsBoolean()) throw new InterruptedException(I18n.getLocale().get("svc.launch_cancelled"));

        // assets
        log.accept(I18n.getLocale().get("svc.checking_assets"));
        ensureAssets(version, gameDir, log, progress, cancel);
        if (cancel.getAsBoolean()) throw new InterruptedException(I18n.getLocale().get("svc.launch_cancelled"));

        // build command
        Account account = config.getSelectedAccount();
        if (account == null) throw new IOException(I18n.getLocale().get("svc.no_account"));

        Map<String, String> vars = buildVars(config, version, gameDir, nativesDir, classpath, account, versionId);
        List<String> command = buildCommand(version, javaPath, vars, config);

        log.accept(I18n.getLocale().get("svc.starting_mc", versionId));
        log.accept("Java: " + javaPath);

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(gameDir.toFile());
        pb.redirectErrorStream(true);
        // Clean some env vars that can break launch
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        pb.environment().remove("_JAVA_OPTIONS");
        return pb.start();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadMergedVersion(Path versionJson, Path versionsDir) throws Exception {
        Map<String, Object> v = Json.obj(Json.parse(FileUtil.readString(versionJson)));
        if (v == null) throw new IOException(I18n.getLocale().get("svc.bad_version_json"));
        String inherits = Json.getStr(v, "inheritsFrom");
        if (inherits == null || inherits.isBlank()) return v;

        Path parentJson = versionsDir.resolve(inherits).resolve(inherits + ".json");
        if (!Files.exists(parentJson)) {
            throw new IOException(I18n.getLocale().get("svc.parent_not_found", inherits));
        }
        Map<String, Object> parent = Json.obj(Json.parse(FileUtil.readString(parentJson)));
        if (parent == null) throw new IOException(I18n.getLocale().get("svc.bad_parent_json"));
        return merge(parent, v);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> merge(Map<String, Object> parent, Map<String, Object> child) {
        Map<String, Object> out = new LinkedHashMap<>(parent);
        for (Map.Entry<String, Object> e : child.entrySet()) {
            String k = e.getKey();
            Object cv = e.getValue();
            if ("libraries".equals(k)) {
                List<Object> libs = new ArrayList<>();
                List<Object> pl = Json.arr(parent.get("libraries"));
                List<Object> cl = Json.arr(cv);
                if (pl != null) libs.addAll(pl);
                if (cl != null) libs.addAll(cl);
                out.put(k, libs);
            } else if ("arguments".equals(k) && cv instanceof Map && parent.get("arguments") instanceof Map) {
                Map<String, Object> pa = Json.obj(parent.get("arguments"));
                Map<String, Object> ca = Json.obj(cv);
                Map<String, Object> ma = new LinkedHashMap<>(pa);
                // merge game/jvm arrays
                mergeArgList(ma, pa, ca, "game");
                mergeArgList(ma, pa, ca, "jvm");
                out.put("arguments", ma);
            } else if ("minecraftArguments".equals(k)) {
                // older format; child overrides
                out.put(k, cv);
            } else {
                out.put(k, cv);
            }
        }
        // if child has no arguments but has minecraftArguments, keep as is
        return out;
    }

    @SuppressWarnings("unchecked")
    private void mergeArgList(Map<String, Object> target, Map<String, Object> pa, Map<String, Object> ca, String key) {
        List<Object> a = new ArrayList<>();
        List<Object> pl = pa == null ? null : Json.arr(pa.get(key));
        List<Object> cl = ca == null ? null : Json.arr(ca.get(key));
        if (pl != null) a.addAll(pl);
        if (cl != null) a.addAll(cl);
        if (!a.isEmpty()) target.put(key, a);
    }

    private List<Path> ensureLibraries(Map<String, Object> version, Path gameDir, Consumer<String> log, BooleanSupplier cancel) throws Exception {
        List<Path> result = new ArrayList<>();
        List<Object> libs = Json.arr(version.get("libraries"));
        if (libs == null) return result;
        Path libsDir = gameDir.resolve("libraries");
        for (Object o : libs) {
            if (cancel.getAsBoolean()) throw new InterruptedException(I18n.getLocale().get("svc.launch_cancelled"));
            Map<String, Object> lib = Json.obj(o);
            if (lib == null) continue;
            if (!rulesAllow(Json.arr(lib.get("rules")))) continue;

            // downloads.artifact
            Map<String, Object> downloads = Json.obj(lib.get("downloads"));
            if (downloads != null) {
                Map<String, Object> artifact = Json.obj(downloads.get("artifact"));
                if (artifact != null) {
                    String path = Json.getStr(artifact, "path");
                    String url = Json.getStr(artifact, "url");
                    String sha1 = Json.getStr(artifact, "sha1");
                    if (path != null) {
                        Path p = libsDir.resolve(path);
                        if (!isValid(p, sha1)) {
                            if (url != null && !url.isBlank()) {
                                log.accept(I18n.getLocale().get("svc.downloading_lib", p.getFileName()));
                                download.downloadToFile(url, p, null, cancel);
                            }
                        }
                        if (Files.exists(p)) result.add(p);
                    }
                }
                // native classifiers
                Map<String, Object> classifiers = Json.obj(downloads.get("classifiers"));
                if (classifiers != null) {
                    String key = nativeClassifier(lib);
                    if (key != null) {
                        Map<String, Object> nat = Json.obj(classifiers.get(key));
                        if (nat != null) {
                            String path = Json.getStr(nat, "path");
                            String url = Json.getStr(nat, "url");
                            String sha1 = Json.getStr(nat, "sha1");
                            if (path != null) {
                                Path p = libsDir.resolve(path);
                                if (!isValid(p, sha1)) {
                                    if (url != null && !url.isBlank()) {
                                        log.accept(I18n.getLocale().get("svc.downloading_native", p.getFileName()));
                                        download.downloadToFile(url, p, null, cancel);
                                    }
                                }
                                if (Files.exists(p)) result.add(p);
                            }
                        }
                    }
                }
            } else {
                // old-style library with "name" only and maybe maven url
                String name = Json.getStr(lib, "name");
                String baseUrl = Json.getStr(lib, "url");
                if (name != null) {
                    Path p = libsDir.resolve(mavenPath(name));
                    if (!Files.exists(p) && baseUrl != null) {
                        String url = baseUrl;
                        if (!url.endsWith("/")) url += "/";
                        url += mavenPath(name);
                        log.accept(I18n.getLocale().get("svc.downloading_lib", p.getFileName()));
                        try { download.downloadToFile(url, p, null, cancel); } catch (Exception e) { log.accept(I18n.getLocale().get("svc.download_failed", e.getMessage())); }
                    }
                    if (Files.exists(p)) result.add(p);
                }
            }
        }
        // de-dup while preserving order
        LinkedHashSet<Path> uniq = new LinkedHashSet<>(result);
        return new ArrayList<>(uniq);
    }

    private boolean isValid(Path p, String sha1) {
        if (!Files.exists(p)) return false;
        if (sha1 == null || sha1.isBlank()) return Files.exists(p) && p.toFile().length() > 0;
        try { return sha1.equalsIgnoreCase(FileUtil.sha1(p)); } catch (Exception e) { return p.toFile().length() > 0; }
    }

    private String nativeClassifier(Map<String, Object> lib) {
        Map<String, Object> natives = Json.obj(lib.get("natives"));
        if (natives == null) return null;
        String os = switch (OsUtil.getOs()) {
            case WINDOWS -> "windows";
            case LINUX -> "linux";
            case MACOS -> "osx";
            default -> "linux";
        };
        String key = Json.getStr(natives, os);
        if (key == null) return null;
        String arch = OsUtil.getArch();
        key = key.replace("${arch}", arch.contains("64") ? "64" : "32");
        return key;
    }

    private void extractNatives(Map<String, Object> version, Path gameDir, Path nativesDir, Consumer<String> log, BooleanSupplier cancel) throws Exception {
        List<Object> libs = Json.arr(version.get("libraries"));
        if (libs == null) return;
        Path libsDir = gameDir.resolve("libraries");
        for (Object o : libs) {
            if (cancel.getAsBoolean()) throw new InterruptedException(I18n.getLocale().get("svc.launch_cancelled"));
            Map<String, Object> lib = Json.obj(o);
            if (lib == null) continue;
            if (!rulesAllow(Json.arr(lib.get("rules")))) continue;
            Map<String, Object> downloads = Json.obj(lib.get("downloads"));
            if (downloads == null) continue;
            Map<String, Object> classifiers = Json.obj(downloads.get("classifiers"));
            if (classifiers == null) continue;
            String key = nativeClassifier(lib);
            if (key == null) continue;
            Map<String, Object> nat = Json.obj(classifiers.get(key));
            if (nat == null) continue;
            String path = Json.getStr(nat, "path");
            if (path == null) continue;
            Path jar = libsDir.resolve(path);
            if (!Files.exists(jar)) continue;
            extractNativeJar(jar, nativesDir, lib);
        }
    }

    private void extractNativeJar(Path jar, Path nativesDir, Map<String, Object> lib) throws Exception {
        List<String> exclude = new ArrayList<>();
        Map<String, Object> extract = Json.obj(lib.get("extract"));
        if (extract != null) {
            List<Object> ex = Json.arr(extract.get("exclude"));
            if (ex != null) for (Object e : ex) exclude.add(String.valueOf(e));
        }
        try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(jar))) {
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String name = e.getName();
                boolean excluded = false;
                for (String ex : exclude) { if (name.startsWith(ex)) { excluded = true; break; } }
                if (excluded) continue;
                // only extract native libs
                if (!(name.endsWith(".so") || name.endsWith(".dll") || name.endsWith(".dylib") || name.endsWith(".jnilib"))) continue;
                Path out = nativesDir.resolve(Path.of(name).getFileName().toString());
                try (OutputStream os = Files.newOutputStream(out, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
                    zis.transferTo(os);
                }
            }
        }
    }

    private void ensureClientJar(Map<String, Object> version, String jarId, Path clientJar, Consumer<String> log, BooleanSupplier cancel) throws Exception {
        if (Files.exists(clientJar) && clientJar.toFile().length() > 0) return;
        Map<String, Object> downloads = Json.obj(version.get("downloads"));
        if (downloads == null) {
            log.accept(I18n.getLocale().get("svc.no_client_url"));
            return;
        }
        Map<String, Object> client = Json.obj(downloads.get("client"));
        if (client == null) return;
        String url = Json.getStr(client, "url");
        if (url == null) return;
        if (cancel.getAsBoolean()) throw new InterruptedException(I18n.getLocale().get("svc.launch_cancelled"));
        log.accept(I18n.getLocale().get("svc.downloading_client", jarId));
        download.downloadToFile(url, clientJar, null, cancel);
    }

    private void ensureAssets(Map<String, Object> version, Path gameDir, Consumer<String> log,
                               BiConsumer<Integer, Integer> progress, BooleanSupplier cancel) throws Exception {
        Map<String, Object> assetIndex = Json.obj(version.get("assetIndex"));
        if (assetIndex == null) {
            // legacy versions may have "assets" string only
            log.accept(I18n.getLocale().get("svc.assets_index_missing"));
            return;
        }
        String id = Json.getStr(assetIndex, "id");
        String url = Json.getStr(assetIndex, "url");
        if (id == null || url == null) return;
        Path indexesDir = gameDir.resolve("assets/indexes");
        Path indexFile = indexesDir.resolve(id + ".json");
        if (!Files.exists(indexFile)) {
            if (cancel.getAsBoolean()) throw new InterruptedException(I18n.getLocale().get("svc.launch_cancelled"));
            log.accept(I18n.getLocale().get("svc.downloading_assets_index", id));
            download.downloadToFile(url, indexFile, null, cancel);
        }
        Map<String, Object> idx = Json.obj(Json.parse(FileUtil.readString(indexFile)));
        Map<String, Object> objects = idx == null ? null : Json.obj(idx.get("objects"));
        if (objects == null) return;
        Path objectsDir = gameDir.resolve("assets/objects");
        int total = objects.size();
        int done = 0;
        int downloaded = 0;
        progress.accept(0, total);
        for (Map.Entry<String, Object> e : objects.entrySet()) {
            if (cancel.getAsBoolean()) throw new InterruptedException(I18n.getLocale().get("svc.launch_cancelled"));
            Map<String, Object> obj = Json.obj(e.getValue());
            if (obj == null) { done++; continue; }
            String hash = Json.getStr(obj, "hash");
            if (hash == null || hash.length() < 2) { done++; continue; }
            String sub = hash.substring(0, 2) + "/" + hash;
            Path target = objectsDir.resolve(sub);
            if (!Files.exists(target)) {
                String objUrl = "https://resources.download.minecraft.net/" + sub;
                try {
                    download.downloadToFile(objUrl, target, null, cancel);
                    downloaded++;
                } catch (Exception ex) {
                    if (cancel.getAsBoolean()) throw new InterruptedException(I18n.getLocale().get("svc.launch_cancelled"));
                    // try once more
                    try { download.downloadToFile(objUrl, target, null, cancel); downloaded++; } catch (Exception ignored2) {
                        if (cancel.getAsBoolean()) throw new InterruptedException(I18n.getLocale().get("svc.launch_cancelled"));
                    }
                }
            }
            done++;
            if (done % 50 == 0 || done == total) {
                progress.accept(done, total);
            }
            if (done % 200 == 0) log.accept(I18n.getLocale().get("svc.assets_progress", done, total, downloaded));
        }
        log.accept(I18n.getLocale().get("svc.assets_done", done, total, downloaded));
        progress.accept(total, total);
    }

    private boolean rulesAllow(List<Object> rules) {
        if (rules == null || rules.isEmpty()) return true;
        // default: disallow if there are rules? Mojang: if rules present, start with no match? 
        // Actually: rules are evaluated in order; last match wins. Default is disallow when rules exist.
        Boolean allow = null;
        for (Object o : rules) {
            Map<String, Object> rule = Json.obj(o);
            if (rule == null) continue;
            String action = Json.getStr(rule, "action");
            boolean matches = ruleMatches(rule);
            if (matches) allow = "allow".equals(action);
        }
        return allow != null && allow;
    }

    private boolean ruleMatches(Map<String, Object> rule) {
        Map<String, Object> os = Json.obj(rule.get("os"));
        if (os != null) {
            String name = Json.getStr(os, "name");
            if (name != null && !name.equals(currentOsName())) return false;
            String arch = Json.getStr(os, "arch");
            if (arch != null && !OsUtil.getArch().contains(arch)) return false;
            // version regex ignored
        }
        Map<String, Object> features = Json.obj(rule.get("features"));
        if (features != null && !features.isEmpty()) {
            // we don't set custom resolution/demo etc by default
            return false;
        }
        return true;
    }

    private String currentOsName() {
        return switch (OsUtil.getOs()) {
            case WINDOWS -> "windows";
            case LINUX -> "linux";
            case MACOS -> "osx";
            default -> "linux";
        };
    }

    private String mavenPath(String name) {
        // group:artifact:version[:classifier]
        String[] parts = name.split(":");
        if (parts.length < 3) return name.replace(':', '/');
        String group = parts[0].replace('.', '/');
        String artifact = parts[1];
        String version = parts[2];
        String classifier = parts.length >= 4 ? "-" + parts[3] : "";
        return group + "/" + artifact + "/" + version + "/" + artifact + "-" + version + classifier + ".jar";
    }

    private Map<String, String> buildVars(AppConfig config, Map<String, Object> version, Path gameDir, Path nativesDir,
                                          List<Path> classpath, Account account, String versionId) {
        Map<String, String> vars = new HashMap<>();
        vars.put("auth_player_name", account.getUsername());
        vars.put("version_name", versionId);
        vars.put("game_directory", gameDir.toAbsolutePath().toString());
        vars.put("assets_root", gameDir.resolve("assets").toAbsolutePath().toString());
        vars.put("assets_index_name", getAssetsIndexName(version));
        vars.put("auth_uuid", account.getUuid().replace("-", ""));
        vars.put("auth_access_token", account.getAccessToken() == null ? "0" : account.getAccessToken());
        vars.put("clientid", "selfmc");
        vars.put("auth_xuid", "0");
        vars.put("user_type", account.getType() == Account.Type.MICROSOFT ? "msa" : "legacy");
        vars.put("version_type", Json.str(version.get("type"), "release"));
        vars.put("natives_directory", nativesDir.toAbsolutePath().toString());
        vars.put("launcher_name", "SelfMC");
        vars.put("launcher_version", "1.0.0");
        vars.put("classpath", buildClasspathString(classpath));
        // legacy
        vars.put("user_properties", "{}");
        vars.put("auth_session", "token:" + (account.getAccessToken() == null ? "0" : account.getAccessToken()) + ":" + account.getUuid().replace("-", ""));
        vars.put("game_assets", gameDir.resolve("assets").toAbsolutePath().toString());
        return vars;
    }

    private String getAssetsIndexName(Map<String, Object> version) {
        Map<String, Object> idx = Json.obj(version.get("assetIndex"));
        if (idx != null && Json.getStr(idx, "id") != null) return Json.getStr(idx, "id");
        String assets = Json.getStr(version, "assets");
        return assets != null ? assets : "legacy";
    }

    private String buildClasspathString(List<Path> classpath) {
        String sep = OsUtil.isWindows() ? ";" : ":";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < classpath.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(classpath.get(i).toAbsolutePath());
        }
        return sb.toString();
    }

    private List<String> buildCommand(Map<String, Object> version, String javaPath, Map<String, String> vars, AppConfig config) {
        List<String> cmd = new ArrayList<>();
        cmd.add(javaPath);

        // JVM args
        cmd.add("-Xmx" + Math.max(512, config.getMemoryMb()) + "M");
        cmd.add("-Xms" + Math.min(512, Math.max(256, config.getMemoryMb() / 4)) + "M");
        cmd.add("-Dfile.encoding=UTF-8");

        Map<String, Object> args = Json.obj(version.get("arguments"));
        if (args != null) {
            // modern format
            List<Object> jvm = Json.arr(args.get("jvm"));
            if (jvm != null) {
                addArgs(jvm, cmd, vars);
            } else {
                addDefaultJvmArgs(cmd, vars);
            }
            // main class
            String mainClass = Json.getStr(version, "mainClass");
            if (mainClass == null) mainClass = "net.minecraft.client.main.Main";
            cmd.add(mainClass);
            List<Object> game = Json.arr(args.get("game"));
            if (game != null) addArgs(game, cmd, vars);
        } else {
            // legacy format
            addDefaultJvmArgs(cmd, vars);
            String mainClass = Json.getStr(version, "mainClass");
            if (mainClass == null) mainClass = "net.minecraft.client.main.Main";
            cmd.add(mainClass);
            String mcArgs = Json.getStr(version, "minecraftArguments");
            if (mcArgs != null) {
                for (String part : splitArgs(mcArgs)) {
                    cmd.add(replaceVars(part, vars));
                }
            } else {
                // minimal fallback
                cmd.addAll(List.of("--username", vars.get("auth_player_name"),
                        "--version", vars.get("version_name"),
                        "--gameDir", vars.get("game_directory"),
                        "--assetsDir", vars.get("assets_root"),
                        "--assetIndex", vars.get("assets_index_name"),
                        "--uuid", vars.get("auth_uuid"),
                        "--accessToken", vars.get("auth_access_token")));
            }
        }
        return cmd;
    }

    private void addDefaultJvmArgs(List<String> cmd, Map<String, String> vars) {
        cmd.add("-Djava.library.path=" + vars.get("natives_directory"));
        cmd.add("-Dminecraft.launcher.brand=" + vars.get("launcher_name"));
        cmd.add("-Dminecraft.launcher.version=" + vars.get("launcher_version"));
        cmd.add("-cp");
        cmd.add(vars.get("classpath"));
    }

    private void addArgs(List<Object> args, List<String> cmd, Map<String, String> vars) {
        for (Object o : args) {
            if (o instanceof String s) {
                addArgIfNotDuplicate(cmd, replaceVars(s, vars));
            } else if (o instanceof Map) {
                Map<String, Object> m = Json.obj(o);
                if (m == null) continue;
                if (!rulesAllow(Json.arr(m.get("rules")))) continue;
                Object value = m.get("value");
                if (value instanceof String s) {
                    addArgIfNotDuplicate(cmd, replaceVars(s, vars));
                } else if (value instanceof List<?> list) {
                    for (Object v : list) addArgIfNotDuplicate(cmd, replaceVars(String.valueOf(v), vars));
                }
            }
        }
    }

    private void addArgIfNotDuplicate(List<String> cmd, String arg) {
        if (arg == null) return;
        // avoid duplicate memory/encoding args (we set sane defaults ourselves)
        if (arg.startsWith("-Xmx")) {
            for (String existing : cmd) if (existing.startsWith("-Xmx")) return;
        }
        if (arg.startsWith("-Xms")) {
            for (String existing : cmd) if (existing.startsWith("-Xms")) return;
        }
        if (arg.startsWith("-Dfile.encoding=")) {
            for (String existing : cmd) if (existing.startsWith("-Dfile.encoding=")) return;
        }
        cmd.add(arg);
    }

    private String replaceVars(String s, Map<String, String> vars) {
        String out = s;
        for (Map.Entry<String, String> e : vars.entrySet()) {
            out = out.replace("${" + e.getKey() + "}", e.getValue() == null ? "" : e.getValue());
        }
        return out;
    }

    private List<String> splitArgs(String s) {
        List<String> out = new ArrayList<>();
        for (String part : s.trim().split("\\s+")) {
            if (!part.isBlank()) out.add(part);
        }
        return out;
    }
}
