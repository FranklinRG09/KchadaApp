package com.proy.kchada.offline;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.proy.kchada.security.SessionManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class OfflineSnapshotStore {
    private static final String PREFS = "kchada_offline_snapshots_v2";
    private static final int MAX_BYTES = 350000;
    private final SharedPreferences preferences;
    private final Context context;

    public OfflineSnapshotStore(Context context) {
        this.context = context.getApplicationContext();
        preferences = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String account(Context context) {
        String token = new SessionManager(context.getApplicationContext()).getToken();
        if (token == null || token.isBlank()) return "guest";
        return hash(token).substring(0, 24);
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
            preferences.edit().putString(key(url), json).apply();
        } catch (Exception ignored) {
        }
    }

    public synchronized String get(String url) {
        String value = preferences.getString(key(url), null);
        if (value == null) return null;
        try {
            JsonElement parsed = JsonParser.parseString(value);
            if (parsed.isJsonObject() && isRemoved(parsed)) return null;
        } catch (Exception ignored) {
        }
        return scrubDeleted(value);
    }

    public synchronized void rememberHome(JsonArray posts) {
        if (posts == null) return;
        String key = "feed:" + account(context);
        if (posts.toString().length() <= 1500000) {
            preferences.edit().putString(key, posts.toString()).commit();
        }
    }

    public synchronized JsonArray home() {
        String raw = preferences.getString("feed:" + account(context), "[]");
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
