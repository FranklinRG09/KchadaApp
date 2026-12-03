package com.proy.kchada.offline;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.proy.kchada.security.SessionManager;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class OfflineMutationStore {
    private static final String PREFS = "kchada_pending_actions_v1";
    private final Context context;
    private final SharedPreferences prefs;
    private final String account;

    public OfflineMutationStore(Context context) {
        this.context = context.getApplicationContext();
        prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        account = OfflineSnapshotStore.account(this.context);
    }

    public static boolean supported(String method, String path) {
        if (path == null || method == null) return false;
        if ("PUT".equals(method)) {
            if (path.equals("/api/profile/me") || path.matches("/api/profile/[^/]+/follow")) return true;
            if (path.matches("/api/posts/[^/]+/(editor|availability)")) return true;
            if (path.matches("/api/notifications/[^/]+/read")
                    || path.equals("/api/notifications/read-all")) return true;
        }
        if ("POST".equals(method) && (path.matches("/api/posts/[^/]+/comments")
                || path.equals("/api/chats"))) return true;
        if ("DELETE".equals(method) && (path.matches("/api/posts/[^/]+/management")
                || path.matches("/api/notifications/[^/]+"))) return true;
        if ("PATCH".equals(method) && path.matches("/api/posts/[^/]+/management/sold")) return true;
        return false;
    }

    public synchronized JsonObject add(String method, String path, String body) {
        if ("guest".equals(account) || new SessionManager(context).getToken() == null) return null;
        if (!supported(method, path) || path.length() > 500 || body.length() > 50000) return null;
        String id = UUID.randomUUID().toString();
        JsonObject record = new JsonObject();
        record.addProperty("id", id);
        record.addProperty("method", method);
        record.addProperty("path", path);
        record.addProperty("body", body);
        record.addProperty("createdAt", System.currentTimeMillis());
        record.addProperty("state", "PENDING");
        if (path.equals("/api/chats")) {
            try {
                JsonObject chat = OfflineChatSupport.createLocalChat(context,
                        text(JsonParser.parseString(body).getAsJsonObject(), "postId"));
                if (chat == null) return null;
                record.add("localChat", chat);
            } catch (Exception ignored) { return null; }
        }
        if (!prefs.edit().putString(prefix() + id, record.toString()).commit()) return null;
        schedule();
        return record;
    }

    private String prefix() {
        return "action:" + account + ":";
    }

    public synchronized List<JsonObject> records(boolean includeFailed) {
        List<JsonObject> records = new ArrayList<>();
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            if (!entry.getKey().startsWith(prefix()) || !(entry.getValue() instanceof String)) continue;
            try {
                JsonObject record = JsonParser.parseString((String) entry.getValue()).getAsJsonObject();
                if (includeFailed || !"FAILED".equals(text(record, "state"))) records.add(record);
            } catch (Exception ignored) {}
        }
        records.sort(Comparator.comparingLong(item -> number(item, "createdAt")));
        return records;
    }

    public synchronized void complete(String id) {
        prefs.edit().remove(prefix() + id).commit();
    }

    public synchronized void fail(String id, String reason) {
        String key = prefix() + id;
        String raw = prefs.getString(key, null);
        if (raw == null) return;
        try {
            JsonObject data = JsonParser.parseString(raw).getAsJsonObject();
            data.addProperty("state", "FAILED");
            data.addProperty("error", reason);
            prefs.edit().putString(key, data.toString()).commit();
        } catch (Exception ignored) {}
    }

    public synchronized boolean hasPendingChat(String chatId) {
        for (JsonObject record : records(false)) {
            if ("/api/chats".equals(text(record, "path")) && record.has("localChat")
                    && record.get("localChat").isJsonObject()
                    && chatId.equals(text(record.getAsJsonObject("localChat"), "id"))) return true;
        }
        return false;
    }

    public synchronized String apply(String url, String source) {
        List<JsonObject> pending = records(false);
        if (pending.isEmpty()) return source;
        try {
            JsonElement element = JsonParser.parseString(source);
            if (url.matches(".*/api/chats(\\?.*)?") && element.isJsonArray()) {
                JsonArray next = new JsonArray();
                for (JsonObject item : pending) {
                    if (!"/api/chats".equals(text(item, "path"))
                            || !item.has("localChat") || !item.get("localChat").isJsonObject()) continue;
                    JsonObject local = item.getAsJsonObject("localChat");
                    String chatId = text(local, "id");
                    boolean exists = false;
                    for (JsonElement previous : element.getAsJsonArray()) {
                        if (previous.isJsonObject() && chatId.equals(text(previous.getAsJsonObject(), "id"))) {
                            exists = true;
                            break;
                        }
                    }
                    if (!exists) next.add(local.deepCopy());
                }
                for (JsonElement existing : element.getAsJsonArray()) next.add(existing);
                element = next;
            }
            if (url.matches(".*/api/profile/[^/?]+(\\?.*)?") && element.isJsonObject()) {
                String userId = url.replaceFirst("^.*/api/profile/", "").replaceFirst("\\?.*$", "");
                for (JsonObject item : pending) {
                    if (!text(item, "path").equals("/api/profile/" + userId + "/follow")) continue;
                    try {
                        JsonObject patch = JsonParser.parseString(text(item, "body")).getAsJsonObject();
                        element.getAsJsonObject().addProperty("following", patch.get("follow").getAsBoolean());
                    } catch (Exception ignored) {}
                }
            }
            if (url.contains("/api/profile/me") && element.isJsonObject()) {
                for (JsonObject item : pending) {
                    if (!"PUT".equals(text(item, "method"))
                            || !"/api/profile/me".equals(text(item, "path"))) continue;
                    JsonObject patch = JsonParser.parseString(text(item, "body")).getAsJsonObject();
                    for (Map.Entry<String, JsonElement> entry : patch.entrySet()) {
                        element.getAsJsonObject().add(entry.getKey(), entry.getValue());
                    }
                }
            }
            if (url.matches(".*/api/posts/[^/?]+/comments(\\?.*)?") && element.isJsonArray()) {
                String postId = url.replaceFirst("^.*/api/posts/", "").replaceFirst("/comments.*$", "");
                JsonArray next = new JsonArray();
                for (JsonObject item : pending) {
                    if (!"POST".equals(text(item, "method"))
                            || !text(item, "path").equals("/api/posts/" + postId + "/comments")) continue;
                    try {
                        JsonObject body = JsonParser.parseString(text(item, "body")).getAsJsonObject();
                        JsonObject comment = new JsonObject();
                        comment.addProperty("id", text(body, "clientCommentId"));
                        comment.addProperty("postId", postId);
                        comment.addProperty("authorName", "Tú · pendiente");
                        comment.addProperty("text", text(body, "text"));
                        comment.addProperty("createdAt", Instant.ofEpochMilli(number(item, "createdAt")).toString());
                        comment.addProperty("pending", true);
                        next.add(comment);
                    } catch (Exception ignored) {}
                }
                for (JsonElement comment : element.getAsJsonArray()) next.add(comment);
                element = next;
            }
            if (url.contains("/api/posts") || url.matches(".*/api/profile/[^/]+/posts(\\?.*)?")) {
                element = applyPendingPosts(element, pending);
            }
            return element.toString();
        } catch (Exception ignored) {
            return source;
        }
    }

    private JsonElement applyPendingPosts(JsonElement root, List<JsonObject> pending) {
        if (root.isJsonArray()) {
            JsonArray array = new JsonArray();
            for (JsonElement entry : root.getAsJsonArray()) {
                JsonElement item = applyPendingPosts(entry, pending);
                if (item.isJsonObject() && "DELETED".equalsIgnoreCase(text(item.getAsJsonObject(), "status"))) continue;
                array.add(item);
            }
            return array;
        }
        if (!root.isJsonObject()) return root;
        JsonObject object = root.getAsJsonObject();
        String currentId = text(object, "id");
        if (!currentId.isBlank()) {
            for (JsonObject action : pending) {
                String path = text(action, "path");
                if (!path.startsWith("/api/posts/" + currentId + "/")) continue;
                if (path.endsWith("/editor")) {
                    try {
                        JsonObject patch = JsonParser.parseString(text(action, "body")).getAsJsonObject();
                        for (Map.Entry<String, JsonElement> field : patch.entrySet()) {
                            object.add(field.getKey(), field.getValue());
                        }
                    } catch (Exception ignored) {}
                } else if (path.endsWith("/availability")) {
                    try {
                        JsonObject body = JsonParser.parseString(text(action, "body")).getAsJsonObject();
                        boolean available = body.has("available") && body.get("available").getAsBoolean();
                        object.addProperty("status", available ? "ACTIVE" : "SOLD");
                        object.addProperty("sold", !available);
                    } catch (Exception ignored) {}
                } else if (path.endsWith("/management/sold")) {
                    object.addProperty("status", "SOLD");
                    object.addProperty("sold", true);
                } else if (path.endsWith("/management")) {
                    object.addProperty("status", "DELETED");
                }
            }
        }
        for (String field : new String[]{"posts", "items", "results"}) {
            if (object.has(field) && object.get(field).isJsonArray()) {
                object.add(field, applyPendingPosts(object.get(field), pending));
            }
        }
        return object;
    }

    public static String text(JsonObject json, String field) {
        try {
            return json.has(field) && !json.get(field).isJsonNull()
                    ? json.get(field).getAsString() : "";
        } catch (Exception ignored) {
            return "";
        }
    }

    private static long number(JsonObject json, String field) {
        try { return json.get(field).getAsLong(); }
        catch (Exception ignored) { return 0; }
    }

    public void schedule() {
        if ("guest".equals(account)) return;
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED).build();
        OneTimeWorkRequest work = new OneTimeWorkRequest.Builder(OfflineMutationWorker.class)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(
                "kchada-actions-" + account, ExistingWorkPolicy.APPEND_OR_REPLACE, work);
    }
}
