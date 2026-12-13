package selfmc.cloud;

import selfmc.i18n.I18n;
import selfmc.model.Account;
import selfmc.model.AppConfig;
import selfmc.util.Json;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class CloudSyncService {
    public static class BindResult {
        public final boolean ok;
        public final String message;
        public BindResult(boolean ok, String message) { this.ok = ok; this.message = message; }
        public static BindResult ok(String m) { return new BindResult(true, m); }
        public static BindResult err(String m) { return new BindResult(false, m); }
    }

    private final AuthService auth;
    private final HttpClient http = HttpClient.newHttpClient();

    public CloudSyncService(AuthService auth) {
        this.auth = auth;
    }

    public boolean isAvailable() {
        return auth.isLoggedIn() && CloudConfig.isConfigured();
    }

    public BindResult bindNickname(String nickname) throws Exception {
        if (!isAvailable()) return BindResult.err(I18n.getLocale().get("cloud.not_logged_in"));
        String nick = nickname == null ? "" : nickname.trim();
        if (!nick.matches("[A-Za-z0-9_]{3,16}")) return BindResult.err(I18n.getLocale().get("accounts.invalid_name"));
        String key = nick.toLowerCase(Locale.ROOT);
        String uid = auth.getSession().uid;
        String token = auth.getValidIdToken();

        // Check global registry
        Map<String, Object> existing = null;
        try {
            existing = getJson(path("/usernames/" + encPath(key)), token);
        } catch (Exception ignored) {
            // If read is denied, continue to attempt claim and map permission errors below.
        }
        String owner = existing == null ? null : Json.getStr(existing, "uid");
        if (owner != null && !owner.isBlank() && !owner.equals(uid)) {
            return BindResult.err(I18n.getLocale().get("cloud.nick_taken"));
        }

        // Enforce max 3
        List<String> mine = listMyNicknames();
        boolean alreadyMine = mine.stream().anyMatch(n -> n.equalsIgnoreCase(nick));
        if (!alreadyMine && mine.size() >= 3) {
            return BindResult.err(I18n.getLocale().get("cloud.nick_limit"));
        }

        // Reserve nickname -> uid
        Map<String, Object> reg = new HashMap<>();
        reg.put("uid", uid);
        reg.put("nick", nick);
        reg.put("updatedAt", System.currentTimeMillis());
        try {
            putJson(path("/usernames/" + encPath(key)), reg, token);
        } catch (Exception e) {
            if (isPermissionDenied(e)) return BindResult.err(I18n.getLocale().get("cloud.nick_taken"));
            throw e;
        }

        // Save under user profile
        Map<String, Object> entry = new HashMap<>();
        entry.put("nick", nick);
        entry.put("lower", key);
        entry.put("updatedAt", System.currentTimeMillis());
        try {
            putJson(path("/users/" + encPath(uid) + "/mc_accounts/" + encPath(key)), entry, token);
        } catch (Exception e) {
            if (isPermissionDenied(e)) return BindResult.err(I18n.getLocale().get("cloud.nick_taken"));
            throw e;
        }

        return BindResult.ok(I18n.getLocale().get("cloud.nick_bound"));
    }

    public void unbindNickname(String nickname) throws Exception {
        if (!isAvailable()) return;
        String key = nickname == null ? "" : nickname.trim().toLowerCase(Locale.ROOT);
        if (key.isEmpty()) return;
        String uid = auth.getSession().uid;
        String token = auth.getValidIdToken();
        try {
            Map<String, Object> existing = getJson(path("/usernames/" + encPath(key)), token);
            String owner = existing == null ? null : Json.getStr(existing, "uid");
            if (uid.equals(owner)) {
                delete(path("/usernames/" + encPath(key)), token);
            }
        } catch (Exception e) {
            if (!isPermissionDenied(e)) throw e;
        }
        try {
            delete(path("/users/" + encPath(uid) + "/mc_accounts/" + encPath(key)), token);
        } catch (Exception e) {
            if (!isPermissionDenied(e)) throw e;
        }
    }

    public void removeFriend(String friendUid) throws Exception {
        if (!isAvailable() || friendUid == null || friendUid.isBlank()) return;
        String uid = auth.getSession().uid;
        String token = auth.getValidIdToken();
        // Remove own record
        delete(path("/users/" + encPath(uid) + "/friends/" + encPath(friendUid)), token);
        // Two-sided: remove the current user from the friend's list too (allowed by Firebase rules when auth.uid == friendUid)
        deleteIgnorePermission(path("/users/" + encPath(friendUid) + "/friends/" + encPath(uid)), token);
        // Best-effort cleanup of outgoing/request markers (ignore permission denied)
        deleteIgnorePermission(path("/users/" + encPath(uid) + "/outgoing_requests/" + encPath(friendUid)), token);
        deleteIgnorePermission(path("/friend_requests/" + encPath(friendUid) + "/" + encPath(uid)), token);
        deleteIgnorePermission(path("/friend_requests/" + encPath(uid) + "/" + encPath(friendUid)), token);
    }

    private void deleteIgnorePermission(String url, String token) {
        try {
            delete(url, token);
        } catch (Exception e) {
            if (!isPermissionDenied(e)) {
                // ignore network/other transient issues in best-effort cleanup? keep silent for cleanup
            }
        }
    }

    private boolean isPermissionDenied(Exception e) {
        if (e == null) return false;
        String msg = String.valueOf(e.getMessage()).toLowerCase(Locale.ROOT);
        return msg.contains("permission denied") || msg.contains("http 401") || msg.contains("http 403");
    }

    public List<String> listMyNicknames() throws Exception {
        if (!isAvailable()) return Collections.emptyList();
        String uid = auth.getSession().uid;
        String token = auth.getValidIdToken();
        Map<String, Object> m = getJson(path("/users/" + encPath(uid) + "/mc_accounts"), token);
        List<String> out = new ArrayList<>();
        if (m != null) {
            for (Object v : m.values()) {
                Map<String, Object> o = Json.obj(v);
                String nick = o == null ? null : Json.getStr(o, "nick");
                if (nick != null && !nick.isBlank()) out.add(nick);
            }
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    public void syncLocalAccountsToCloud(AppConfig config) throws Exception {
        if (!isAvailable()) return;
        // push local accounts (respecting max 3 and uniqueness)
        for (Account a : new ArrayList<>(config.getAccounts())) {
            bindNickname(a.getUsername());
        }
    }

    public String friendCodeForUid(String uid) {
        if (uid == null) return "";
        String s = uid.replaceAll("[^A-Za-z0-9]", "");
        if (s.length() <= 10) return s;
        return s.substring(0, 10);
    }

    public String myFriendCode() {
        return auth.getSession() == null ? "" : friendCodeForUid(auth.getSession().uid);
    }

    public Map<String, Object> getJson(String url, String token) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url + authParam(url, token)))
                .GET().header("Accept", "application/json").build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400) throw new IOException("HTTP " + resp.statusCode() + ": " + resp.body());
        String b = resp.body();
        if (b == null || b.isBlank() || "null".equals(b.trim())) return null;
        Object parsed = Json.parse(b);
        return Json.obj(parsed);
    }

    public void putJson(String url, Object value, String token) throws Exception {
        String json = Json.stringify(value instanceof Map ? (Map<?,?>) value : toMap(value));
        HttpRequest req = HttpRequest.newBuilder(URI.create(url + authParam(url, token)))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json)).build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400) throw new IOException("HTTP " + resp.statusCode() + ": " + resp.body());
    }

    public void patchJson(String url, Map<String, Object> value, String token) throws Exception {
        String json = Json.stringify(value);
        HttpRequest req = HttpRequest.newBuilder(URI.create(url + authParam(url, token)))
                .header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(json)).build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400) throw new IOException("HTTP " + resp.statusCode() + ": " + resp.body());
    }

    public void delete(String url, String token) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url + authParam(url, token)))
                .DELETE().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400) throw new IOException("HTTP " + resp.statusCode() + ": " + resp.body());
    }

    private String path(String p) {
        String base = CloudConfig.firebaseDbUrl();
        if (base == null) throw new IllegalStateException("FIREBASE_DB_URL is not configured");
        return base + p + ".json";
    }

    private String authParam(String url, String token) {
        return (url.contains("?") ? "&" : "?") + "auth=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
    }

    private String encPath(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toMap(Object value) {
        if (value instanceof Map) return (Map<String, Object>) value;
        Map<String, Object> m = new HashMap<>();
        m.put("value", value);
        return m;
    }
}
