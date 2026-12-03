package com.proy.kchada.offline;

import android.content.Context;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.proy.kchada.network.ApiConfig;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

public final class OfflineChatSupport {
    private OfflineChatSupport() {}

    public static JsonObject createLocalChat(Context context, String postId) {
        String buyerId = OfflineSnapshotStore.currentUserId(context);
        if (buyerId.isBlank() || postId == null || postId.isBlank()
                || postId.contains("/") || postId.contains("?")) return null;
        OfflineSnapshotStore cache = new OfflineSnapshotStore(context);
        String raw = cache.get(ApiConfig.BASE_URL + "api/posts/" + postId);
        if (raw == null) return null;
        try {
            JsonObject post = JsonParser.parseString(raw).getAsJsonObject();
            String sellerId = post.has("ownerId") ? post.get("ownerId").getAsString() : "";
            if (sellerId.isBlank() && post.has("authorId")) sellerId = post.get("authorId").getAsString();
            if (sellerId.isBlank() || buyerId.equals(sellerId)) return null;
            String id = UUID.nameUUIDFromBytes((postId + ":" + buyerId)
                    .getBytes(StandardCharsets.UTF_8)).toString();
            JsonObject chat = new JsonObject();
            chat.addProperty("id", id);
            chat.addProperty("postId", postId);
            chat.addProperty("buyerId", buyerId);
            chat.addProperty("sellerId", sellerId);
            chat.addProperty("partnerId", sellerId);
            chat.addProperty("lastMessage", "Conversación pendiente");
            chat.addProperty("updatedAt", Instant.now().toString());
            chat.addProperty("pending", true);
            cache.put(ApiConfig.BASE_URL + "api/chats/" + id, chat.toString());
            cache.put(ApiConfig.BASE_URL + "api/chats/" + id + "/messages?limit=30", "[]");
            return chat;
        } catch (Exception ignored) {
            return null;
        }
    }
}
