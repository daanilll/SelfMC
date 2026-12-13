package selfmc.service;

import selfmc.i18n.I18n;
import selfmc.model.VersionInfo;
import selfmc.util.FileUtil;
import selfmc.util.Json;
import selfmc.util.OsUtil;

import java.io.BufferedReader;
import java.io.InputStreamReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;

public class InstallService {
    private final DownloadService download;
    private final VersionService versionService;

    public InstallService(DownloadService download, VersionService versionService) {
        this.download = download;
        this.versionService = versionService;
    }

    public void installVanilla(String versionId, String manifestUrl, Path gameDir, Consumer<String> log) throws Exception {
        Path versionDir = gameDir.resolve("versions").resolve(versionId);
        Path jsonPath = versionDir.resolve(versionId + ".json");
        FileUtil.ensureDir(versionDir);
        if (manifestUrl == null || manifestUrl.isBlank()) {
            // try to find in cached manifest
            manifestUrl = findVanillaUrl(versionId);
        }
        if (manifestUrl == null || manifestUrl.isBlank()) {
            throw new IOException(I18n.getLocale().get("svc.manifest_not_found", versionId));
        }
        log.accept(I18n.getLocale().get("svc.downloading_manifest", versionId));
        download.downloadToFile(manifestUrl, jsonPath, null);
        log.accept(I18n.getLocale().get("svc.version_installed", versionId));
    }

    private String findVanillaUrl(String versionId) throws Exception {
        Path cache = OsUtil.getAppDir().resolve("cache/vanilla_manifest.json");
        if (!Files.exists(cache)) return null;
        Object root = Json.parse(FileUtil.readString(cache));
        List<Object> versions = Json.arr(Json.obj(root).get("versions"));
        if (versions == null) return null;
        for (Object o : versions) {
            Map<String, Object> m = Json.obj(o);
            if (m == null) continue;
            if (versionId.equals(Json.getStr(m, "id"))) return Json.getStr(m, "url");
        }
        return null;
    }

    public String installFabric(String gameVersion, Path gameDir, Consumer<String> log) throws Exception {
        // get loader versions
        log.accept(I18n.getLocale().get("svc.fabric_loader_list", gameVersion));
        String loadersJson = download.getString("https://meta.fabricmc.net/v2/versions/loader/" + gameVersion);
        List<Object> loaders = Json.arr(Json.parse(loadersJson));
        if (loaders == null || loaders.isEmpty()) {
            throw new IOException(I18n.getLocale().get("svc.fabric_not_found_for", gameVersion));
        }
        // pick first stable loader
        String loaderVersion = null;
        for (Object o : loaders) {
            Map<String, Object> m = Json.obj(o);
            if (m == null) continue;
            Map<String, Object> loader = Json.obj(m.get("loader"));
            if (loader == null) continue;
            boolean stable = Json.bool(loader.get("stable"), false);
            String ver = Json.getStr(loader, "version");
            if (ver != null && loaderVersion == null) loaderVersion = ver;
            if (ver != null && stable) { loaderVersion = ver; break; }
        }
        if (loaderVersion == null) throw new IOException(I18n.getLocale().get("svc.fabric_loader_pick_fail"));

        log.accept(I18n.getLocale().get("svc.fabric_using_loader", loaderVersion));
        String profileUrl = "https://meta.fabricmc.net/v2/versions/loader/" + gameVersion + "/" + loaderVersion + "/profile/json";
        String profileJson = download.getString(profileUrl);
        Map<String, Object> profile = Json.obj(Json.parse(profileJson));
        if (profile == null) throw new IOException(I18n.getLocale().get("svc.fabric_bad_profile"));
        String id = Json.getStr(profile, "id");
        if (id == null || id.isBlank()) id = "fabric-loader-" + loaderVersion + "-" + gameVersion;

        // Ensure base vanilla is installed
        ensureBaseVanilla(gameVersion, gameDir, log);

        Path versionDir = gameDir.resolve("versions").resolve(id);
        FileUtil.ensureDir(versionDir);
        FileUtil.writeString(versionDir.resolve(id + ".json"), Json.stringifyPretty(profile));
        log.accept(I18n.getLocale().get("svc.fabric_profile_installed", id));
        return id;
    }

    public String installQuilt(String gameVersion, Path gameDir, Consumer<String> log) throws Exception {
        log.accept(I18n.getLocale().get("svc.quilt_loader_list", gameVersion));
        String loadersJson = download.getString("https://meta.quiltmc.org/v3/versions/loader/" + gameVersion);
        List<Object> loaders = Json.arr(Json.parse(loadersJson));
        if (loaders == null || loaders.isEmpty()) {
            throw new IOException(I18n.getLocale().get("svc.quilt_not_found_for", gameVersion));
        }
        String loaderVersion = null;
        for (Object o : loaders) {
            Map<String, Object> m = Json.obj(o);
            if (m == null) continue;
            Map<String, Object> loader = Json.obj(m.get("loader"));
            if (loader == null) continue;
            String ver = Json.getStr(loader, "version");
            if (ver != null) { loaderVersion = ver; break; }
        }
        if (loaderVersion == null) throw new IOException(I18n.getLocale().get("svc.quilt_loader_pick_fail"));

        log.accept(I18n.getLocale().get("svc.quilt_using_loader", loaderVersion));
        String profileUrl = "https://meta.quiltmc.org/v3/versions/loader/" + gameVersion + "/" + loaderVersion + "/profile/json";
        String profileJson = download.getString(profileUrl);
        Map<String, Object> profile = Json.obj(Json.parse(profileJson));
        if (profile == null) throw new IOException(I18n.getLocale().get("svc.quilt_bad_profile"));
        String id = Json.getStr(profile, "id");
        if (id == null || id.isBlank()) id = "quilt-loader-" + loaderVersion + "-" + gameVersion;

        ensureBaseVanilla(gameVersion, gameDir, log);

        Path versionDir = gameDir.resolve("versions").resolve(id);
        FileUtil.ensureDir(versionDir);
        FileUtil.writeString(versionDir.resolve(id + ".json"), Json.stringifyPretty(profile));
        log.accept(I18n.getLocale().get("svc.quilt_profile_installed", id));
        return id;
    }

    private void ensureBaseVanilla(String gameVersion, Path gameDir, Consumer<String> log) throws Exception {
        Path baseJson = gameDir.resolve("versions").resolve(gameVersion).resolve(gameVersion + ".json");
        if (Files.exists(baseJson)) {
            log.accept(I18n.getLocale().get("svc.base_already", gameVersion));
            return;
        }
        log.accept(I18n.getLocale().get("svc.installing_base", gameVersion));
        installVanilla(gameVersion, null, gameDir, log);
    }

    private void ensureClientJar(String versionId, Path gameDir, Consumer<String> log) throws Exception {
        Path jarPath = gameDir.resolve("versions").resolve(versionId).resolve(versionId + ".jar");
        if (Files.exists(jarPath)) return;
        Path jsonPath = gameDir.resolve("versions").resolve(versionId).resolve(versionId + ".json");
        if (!Files.exists(jsonPath)) return;
        Object root = Json.parse(FileUtil.readString(jsonPath));
        Map<String, Object> m = Json.obj(root);
        if (m == null) return;
        Map<String, Object> downloads = Json.obj(m.get("downloads"));
        Map<String, Object> client = downloads == null ? null : Json.obj(downloads.get("client"));
        String url = client == null ? null : Json.getStr(client, "url");
        if (url == null || url.isBlank()) return;
        log.accept(I18n.getLocale().get("svc.downloading_client", versionId));
        FileUtil.ensureDir(jarPath.getParent());
        download.downloadToFile(url, jarPath, null);
    }

    public void ensureVersionInstalled(VersionInfo v, Path gameDir, Consumer<String> log) throws Exception {
        if (v.getLoader() == null || v.getLoader() == VersionInfo.Loader.VANILLA) {
            installVanilla(v.getGameVersion(), v.getUrl(), gameDir, log);
        } else if (v.getLoader() == VersionInfo.Loader.FABRIC) {
            installFabric(v.getGameVersion(), gameDir, log);
        } else if (v.getLoader() == VersionInfo.Loader.QUILT) {
            installQuilt(v.getGameVersion(), gameDir, log);
        } else if (v.getLoader() == VersionInfo.Loader.CLEANROOM) {
            installCleanroom(v.getGameVersion(), gameDir, log);
        } else {
            // Forge / NeoForge: we can at least install vanilla base and show message
            ensureBaseVanilla(v.getGameVersion(), gameDir, log);
            throw new IOException(I18n.getLocale().get("svc.loader_manual", v.getLoaderLabel(), gameDir));
        }
    }

    public String installCleanroom(String gameVersion, Path gameDir, Consumer<String> log) throws Exception {
        // Cleanroom is a Forge fork for 1.12.2 that runs on Java 21+.
        ensureBaseVanilla(gameVersion, gameDir, log);
        ensureClientJar(gameVersion, gameDir, log);

        log.accept(I18n.getLocale().get("svc.cleanroom_fetching"));
        String relJson = download.getString("https://api.github.com/repos/CleanroomMC/Cleanroom/releases?per_page=10");
        List<Object> rels = Json.arr(Json.parse(relJson));
        if (rels == null || rels.isEmpty()) throw new IOException(I18n.getLocale().get("svc.cleanroom_no_installer"));

        String installerUrl = null;
        String installerName = null;
        String tag = null;
        for (Object ro : rels) {
            Map<String, Object> rel = Json.obj(ro);
            if (rel == null) continue;
            List<Object> assets = Json.arr(rel.get("assets"));
            if (assets == null) continue;
            for (Object ao : assets) {
                Map<String, Object> a = Json.obj(ao);
                if (a == null) continue;
                String name = Json.getStr(a, "name");
                String url = Json.getStr(a, "browser_download_url");
                if (name != null && name.endsWith("-installer.jar") && url != null) {
                    installerUrl = url;
                    installerName = name;
                    tag = Json.getStr(rel, "tag_name");
                    break;
                }
            }
            if (installerUrl != null) break;
        }
        if (installerUrl == null || installerName == null) {
            throw new IOException(I18n.getLocale().get("svc.cleanroom_no_installer"));
        }

        Path cacheDir = OsUtil.getAppDir().resolve("cache/cleanroom");
        FileUtil.ensureDir(cacheDir);
        Path installer = cacheDir.resolve(installerName);
        if (!Files.exists(installer)) {
            log.accept(I18n.getLocale().get("svc.cleanroom_downloading", installerName));
            download.downloadToFile(installerUrl, installer, null);
        } else {
            log.accept(I18n.getLocale().get("svc.cleanroom_downloading", installerName) + " (cache)");
        }

        // Cleanroom requires Java 21+.
        log.accept(I18n.getLocale().get("svc.cleanroom_java21"));
        JavaManager jm = new JavaManager(download);
        String java = jm.resolveJava(21, null);
        if (java == null) {
            java = jm.installJava(21, log, p -> {});
        }
        log.accept("Java: " + java);

        // Run installer (Forge-style CLI).
        log.accept(I18n.getLocale().get("svc.cleanroom_running"));
        List<String> cmd = new ArrayList<>();
        cmd.add(java);
        cmd.add("-jar");
        cmd.add(installer.toAbsolutePath().toString());
        cmd.add("--installClient");
        cmd.add(gameDir.toAbsolutePath().toString());
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(gameDir.toFile());
        pb.redirectErrorStream(true);
        Process p = pb.start();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = br.readLine()) != null) {
                final String l = line;
                log.accept("[Cleanroom] " + l);
            }
        }
        int code = p.waitFor();
        if (code != 0) {
            throw new IOException(I18n.getLocale().get("svc.cleanroom_fail", code));
        }
        log.accept(I18n.getLocale().get("svc.cleanroom_done"));
        return tag != null ? tag : "cleanroom";
    }
}
