package com.proy.kchada.offline;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.proy.kchada.chat.MessageItem;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PendingMessageStore {
    private final Context context;
    private final SharedPreferences prefs;

    public PendingMessageStore(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences("kchada_pending_messages_v1", Context.MODE_PRIVATE);
    }

    private String prefix() {
        return "msg:" + OfflineSnapshotStore.account(context) + ":";
    }

    public synchronized MessageItem add(String chatId, String senderId, String text) {
        JsonObject data = new JsonObject();
        String id = UUID.randomUUID().toString();
        data.addProperty("id", id);
        data.addProperty("chatId", chatId);
        data.addProperty("senderId", senderId);
        data.addProperty("text", text);
        data.addProperty("createdAt", Instant.now().toString());
        data.addProperty("sequence", System.currentTimeMillis() + 1000000000000L);
        data.addProperty("pending", true);
        data.addProperty("failed", false);
        if (!prefs.edit().putString(prefix() + id, data.toString()).commit()) {
            throw new IllegalStateException("No se pudo guardar el mensaje pendiente");
        }
        return new MessageItem(data);
    }

    public synchronized List<MessageItem> all() {
        List<MessageItem> result = new ArrayList<>();
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            if (!entry.getKey().startsWith(prefix()) || !(entry.getValue() instanceof String)) continue;
            try {
                JsonElement value = JsonParser.parseString((String) entry.getValue());
                if (value.isJsonObject()) result.add(new MessageItem(value.getAsJsonObject()));
            } catch (Exception ignored) {}
        }
        result.sort(Comparator.comparingLong(item -> item.sequence));
        return result;
    }

    public synchronized List<MessageItem> forChat(String chatId) {
        List<MessageItem> result = new ArrayList<>();
        for (MessageItem item : all()) {
            if (chatId.equals(item.chatId)) result.add(item);
        }
        return result;
    }

    public synchronized void remove(String id) {
        prefs.edit().remove(prefix() + id).commit();
    }

    public synchronized void setFailed(String id, boolean failed) {
        String key = prefix() + id;
        String raw = prefs.getString(key, null);
        if (raw == null) return;
        try {
            JsonObject value = JsonParser.parseString(raw).getAsJsonObject();
            value.addProperty("failed", failed);
            prefs.edit().putString(key, value.toString()).commit();
        } catch (Exception ignored) {}
    }
}
