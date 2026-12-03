package com.proy.kchada.offline;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.proy.kchada.security.SessionManager;

import java.nio.charset.StandardCharsets;
import android.util.Base64;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class OfflineSnapshotStore {
    private static final String PREFS = "kchada_offline_snapshots_v2";
    private static final int MAX_BYTES = 2000000;
    private final SharedPreferences preferences;
    private final Context context;
    private final OfflineCacheDb database;

    public OfflineSnapshotStore(Context context) {
        this.context = context.getApplicationContext();
        preferences = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        database = OfflineCacheDb.get(this.context);
    }

    public static String currentUserId(Context context) {
        String token = new SessionManager(context.getApplicationContext()).getToken();
        if (token == null || token.isBlank()) return "";
        try {
            String[] segments = token.split("\\.");
            if (segments.length >= 2) {
                String json = new String(Base64.decode(segments[1],
                        Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING), StandardCharsets.UTF_8);
                JsonObject payload = JsonParser.parseString(json).getAsJsonObject();
                return field(payload, "sub");
            }
        } catch (Exception ignored) {}
        return "";
    }

    public static String account(Context context) {
        String token = new SessionManager(context.getApplicationContext()).getToken();
        if (token == null || token.isBlank()) return "guest";
        String stableId = currentUserId(context);
        if (!stableId.isBlank()) {
            String stable = hash(stableId).substring(0, 24);
            migrateLegacy(context.getApplicationContext(), hash(token).substring(0, 24), stable);
            return stable;
        }
        return hash(token).substring(0, 24);
    }

    private static final String[] LEGACY_PREFS = {
            "kchada_offline_snapshots_v2", "kchada_pending_posts_v1",
            "kchada_pending_messages_v1", "kchada_reactions_v1", "kchada_chat_identity_v1"
    };

    private static synchronized void migrateLegacy(Context context, String previous, String stable) {
        if (previous.equals(stable)) return;
        SharedPreferences completed = context.getSharedPreferences("kchada_cache_migration", Context.MODE_PRIVATE);
        String marker = "done:" + stable;
        if (completed.getBoolean(marker, false)) return;
        for (String file : LEGACY_PREFS) {
            SharedPreferences values = context.getSharedPreferences(file, Context.MODE_PRIVATE);
            SharedPreferences.Editor editor = values.edit();
            for (Map.Entry<String, ?> entry : values.getAll().entrySet()) {
                String key = entry.getKey();
                String migrated = key.equals(previous) ? stable : key.replace(":" + previous + ":", ":" + stable + ":");
                if (migrated.equals(key) && key.endsWith(":" + previous)) {
                    migrated = key.substring(0, key.length() - previous.length()) + stable;
                }
                if (migrated.equals(key) || values.contains(migrated)) continue;
                Object value = entry.getValue();
                if (value instanceof String) editor.putString(migrated, (String) value);
                else if (value instanceof Boolean) editor.putBoolean(migrated, (Boolean) value);
                else if (value instanceof Long) editor.putLong(migrated, (Long) value);
                else if (value instanceof Integer) editor.putInt(migrated, (Integer) value);
                else if (value instanceof Float) editor.putFloat(migrated, (Float) value);
            }
            editor.commit();
        }
        completed.edit().putBoolean(marker, true).commit();
    }

    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte item : digest) result.append(String.format(java.util.Locale.ROOT, "%02x", item & 0xff));
            return result.toString();
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private String key(String url) {
        return "json:" + account(context) + ":" + hash(url);
    }

    public synchronized void put(String url, String json) {
        if (json == null || json.length() > MAX_BYTES || json.isBlank()) return;
        try {
            JsonParser.parseString(json);
            database.put(account(context), url, json);
        } catch (Exception ignored) {
        }
    }

    public synchronized String get(String url) {
        String value = database.get(account(context), url);
        if (value == null) {
            value = preferences.getString(key(url), null);
            if (value != null) database.put(account(context), url, value);
        }
        if (value == null) return null;
        try {
            JsonElement parsed = JsonParser.parseString(value);
            if (parsed.isJsonObject() && isRemoved(parsed)) return null;
        } catch (Exception ignored) {
        }
        return scrubDeleted(value);
    }

    public synchronized void rememberComment(String path, String json) {
        String url = com.proy.kchada.network.ApiConfig.BASE_URL + path.substring(1);
        try {
            JsonObject created = JsonParser.parseString(json).getAsJsonObject();
            String createdId = field(created, "id");
            String previous = get(url);
            JsonArray list = previous == null ? new JsonArray() : JsonParser.parseString(previous).getAsJsonArray();
            JsonArray combined = new JsonArray();
            combined.add(created);
            for (JsonElement item : list) {
                if (item.isJsonObject() && createdId.equals(field(item.getAsJsonObject(), "id"))) continue;
                combined.add(item);
            }
            put(url, combined.toString());
        } catch (Exception ignored) {}
    }

    public synchronized void invalidateAfterMutation(String path) {
        String accountId = account(context);
        if (path.contains("/comments")) database.deleteMatching(accountId, path);
        else if (path.equals("/api/profile/me")) database.deleteMatching(accountId, path);
        else if (path.startsWith("/api/posts/")) database.deleteMatching(accountId, "/api/posts");
        SharedPreferences.Editor editor = preferences.edit();
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            if (!entry.getKey().startsWith("url:" + accountId + ":")
                    || !(entry.getValue() instanceof String)) continue;
            String url = (String) entry.getValue();
            if (path.contains("/comments") && url.contains(path.replaceFirst("/comments$", "/comments"))) {
                editor.remove(key(url));
            } else if (path.equals("/api/profile/me") && url.contains("/api/profile/me")) {
                editor.remove(key(url));
            } else if (path.startsWith("/api/posts/") && !path.contains("/comments")
                    && url.contains("/api/posts")) {
                editor.remove(key(url));
            }
        }
        editor.apply();
    }

    public synchronized void rememberHome(JsonArray posts) {
        if (posts == null) return;
        String key = "feed:" + account(context);
        if (posts.toString().length() <= MAX_BYTES) {
            database.put(account(context), "local://home-feed", posts.toString());
            if (posts.toString().length() < 1500000) {
                preferences.edit().putString(key, posts.toString()).commit();
            }
        }
    }

    public synchronized JsonArray home() {
        String raw = database.get(account(context), "local://home-feed");
        if (raw == null) raw = preferences.getString("feed:" + account(context), "[]");
        try {
            JsonElement json = JsonParser.parseString(scrubDeleted(raw));
            return json.isJsonArray() ? json.getAsJsonArray() : new JsonArray();
        } catch (Exception exception) {
            return new JsonArray();
        }
    }

    public synchronized void rememberPost(JsonObject post) {
        if (post == null || !post.has("id")) return;
        String id;
        try { id = post.get("id").getAsString(); }
        catch (Exception ignored) { return; }
        if (id.isBlank()) return;
        allowPost(id);
        JsonArray posts = home();
        JsonArray combined = new JsonArray();
        combined.add(post);
        for (JsonElement old : posts) {
            if (old.isJsonObject() && old.getAsJsonObject().has("id")
                    && id.equals(old.getAsJsonObject().get("id").getAsString())) continue;
            combined.add(old);
        }
        rememberHome(combined);
    }

    public synchronized void markDeleted(String postId) {
        if (postId == null || postId.isBlank()) return;
        preferences.edit().putBoolean("deleted:" + account(context) + ":" + postId, true).commit();
        JsonArray existing = home();
        JsonArray filtered = new JsonArray();
        for (JsonElement item : existing) {
            if (item.isJsonObject() && postId.equals(field(item.getAsJsonObject(), "id"))) continue;
            filtered.add(item);
        }
        rememberHome(filtered);
        String prefix = "json:" + account(context) + ":";
        SharedPreferences.Editor edit = preferences.edit();
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            if (entry.getKey().startsWith(prefix) && entry.getValue() instanceof String) {
                edit.putString(entry.getKey(), scrubDeleted((String) entry.getValue()));
            }
        }
        edit.apply();
    }

    public synchronized boolean isDeleted(String postId) {
        return postId != null && preferences.getBoolean(
                "deleted:" + account(context) + ":" + postId, false);
    }

    public synchronized void allowPost(String postId) {
        preferences.edit().remove("deleted:" + account(context) + ":" + postId).apply();
    }

    private String scrubDeleted(String source) {
        try {
            JsonElement root = JsonParser.parseString(source);
            return clean(root).toString();
        } catch (Exception error) {
            return source;
        }
    }

    private JsonElement clean(JsonElement item) {
        if (item.isJsonArray()) {
            JsonArray next = new JsonArray();
            for (JsonElement child : item.getAsJsonArray()) {
                if (isRemoved(child)) continue;
                next.add(clean(child));
            }
            return next;
        }
        if (item.isJsonObject()) {
            JsonObject object = item.getAsJsonObject();
            for (Map.Entry<String, JsonElement> field : new ArrayList<>(object.entrySet())) {
                if (field.getValue().isJsonArray() && (field.getKey().equals("posts")
                        || field.getKey().equals("items") || field.getKey().equals("results"))) {
                    object.add(field.getKey(), clean(field.getValue()));
                }
            }
            return object;
        }
        return item;
    }

    private boolean isRemoved(JsonElement value) {
        if (!value.isJsonObject()) return false;
        JsonObject object = value.getAsJsonObject();
        String status = field(object, "status");
        if ("DELETED".equalsIgnoreCase(status)) return true;
        if (!object.has("title") && !object.has("priceCents") && !object.has("imageUrl")) return false;
        return isDeleted(field(object, "id"));
    }

    private static String field(JsonObject object, String key) {
        try {
            return object.has(key) && !object.get(key).isJsonNull()
                    ? object.get(key).getAsString() : "";
        } catch (Exception ignored) {
            return "";
        }
    }
}
