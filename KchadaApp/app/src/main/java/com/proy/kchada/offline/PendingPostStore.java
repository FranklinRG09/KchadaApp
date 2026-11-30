package com.proy.kchada.offline;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.work.Constraints;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class PendingPostStore {
    private final Context context;
    private final SharedPreferences preferences;
    private final String account;

    public PendingPostStore(Context context) {
        this.context = context.getApplicationContext();
        this.account = OfflineSnapshotStore.account(this.context);
        preferences = this.context.getSharedPreferences(
                "kchada_pending_posts_v1", Context.MODE_PRIVATE);
    }

    private String key(String id) {
        return "queue:" + account + ":" + id;
    }

    public synchronized boolean enqueue(JsonObject content) {
        if ("guest".equals(account)) return false;
        String id = text(content, "id");
        if (id.isBlank()) {
            id = UUID.randomUUID().toString();
            content.addProperty("id", id);
        }
        JsonObject record = new JsonObject();
        record.add("body", content.deepCopy());
        record.addProperty("queuedAt", System.currentTimeMillis());
        record.addProperty("state", "PENDING");
        if (!preferences.edit().putString(key(id), record.toString()).commit()) return false;
        schedule();
        return true;
    }

    public synchronized List<JsonObject> records() {
        List<JsonObject> records = new ArrayList<>();
        String prefix = "queue:" + account + ":";
        for (Map.Entry<String, ?> item : preferences.getAll().entrySet()) {
            if (!item.getKey().startsWith(prefix) || !(item.getValue() instanceof String)) continue;
            try {
                JsonObject record = JsonParser.parseString((String) item.getValue()).getAsJsonObject();
                records.add(record);
            } catch (Exception ignored) {
            }
        }
        records.sort(Comparator.comparingLong(PendingPostStore::time).reversed());
        return records;
    }

    private static long time(JsonObject record) {
        try { return record.get("queuedAt").getAsLong(); }
        catch (Exception ignored) { return 0L; }
    }

    public synchronized List<JsonObject> pendingPosts() {
        List<JsonObject> posts = new ArrayList<>();
        for (JsonObject record : records()) {
            if (!record.has("body") || !record.get("body").isJsonObject()) continue;
            JsonObject item = record.getAsJsonObject("body").deepCopy();
            item.addProperty("status", text(record, "state").equals("FAILED") ? "FAILED" : "PENDING");
            item.addProperty("createdAt", new java.util.Date(time(record)).toInstant().toString());
            item.addProperty("likeCount", 0);
            item.addProperty("commentCount", 0);
            item.addProperty("saveCount", 0);
            posts.add(item);
        }
        return posts;
    }

    public synchronized void remove(String id) {
        preferences.edit().remove(key(id)).commit();
    }

    public synchronized void fail(String id, String detail) {
        String raw = preferences.getString(key(id), null);
        if (raw == null) return;
        try {
            JsonObject record = JsonParser.parseString(raw).getAsJsonObject();
            record.addProperty("state", "FAILED");
            record.addProperty("error", detail);
            preferences.edit().putString(key(id), record.toString()).commit();
        } catch (Exception ignored) {
        }
    }

    public void schedule() {
        if ("guest".equals(account)) return;
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(PendingPostWorker.class)
                .setConstraints(constraints)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(
                "kchada-publish-" + account, ExistingWorkPolicy.KEEP, request);
    }

    public static String text(JsonObject json, String name) {
        try {
            JsonElement v = json.get(name);
            return v != null && !v.isJsonNull() ? v.getAsString() : "";
        } catch (Exception ignored) { return ""; }
    }
}
