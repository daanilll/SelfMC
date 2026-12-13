package selfmc.model;

import selfmc.i18n.I18n;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class Account {
    public enum Type { OFFLINE, MICROSOFT }

    private String id;
    private String username;
    private Type type;
    private String uuid;
    private String accessToken;

    public Account() {}

    public static Account offline(String username) {
        Account a = new Account();
        a.id = UUID.randomUUID().toString();
        a.username = username;
        a.type = Type.OFFLINE;
        a.uuid = offlineUuid(username);
        a.accessToken = "0";
        return a;
    }

    public static String offlineUuid(String username) {
        // Deterministic offline UUID like Minecraft does
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public Type getType() { return type; }
    public void setType(Type type) { this.type = type; }
    public String getUuid() { return uuid; }
    public void setUuid(String uuid) { this.uuid = uuid; }
    public String getAccessToken() { return accessToken; }
    public void setAccessToken(String accessToken) { this.accessToken = accessToken; }

    public String getTypeLabel() {
        return type == Type.MICROSOFT ? "Microsoft" : I18n.getLocale().get("accounts.offline");
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("username", username);
        m.put("type", type == null ? "OFFLINE" : type.name());
        m.put("uuid", uuid);
        m.put("accessToken", accessToken);
        return m;
    }

    public static Account fromMap(Map<String, Object> m) {
        if (m == null) return null;
        Account a = new Account();
        a.id = str(m.get("id"));
        a.username = str(m.get("username"));
        String t = str(m.get("type"));
        try { a.type = t == null ? Type.OFFLINE : Type.valueOf(t); }
        catch (Exception e) { a.type = Type.OFFLINE; }
        a.uuid = str(m.get("uuid"));
        a.accessToken = str(m.get("accessToken"));
        return a;
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
}
