package com.proy.kchada.chat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public class ChatItem {

    public final String id;
    public final String postId;
    public final String partnerId;
    public final String lastMessage;
    public final int unreadCount;
    public final String updatedAt;

    public ChatItem(JsonObject data) {

        id = string(data, "id");
        postId = string(data, "postId");
        partnerId = string(data, "partnerId");
        lastMessage = string(data, "lastMessage");
        unreadCount = number(data, "unreadCount");
        updatedAt = string(data, "updatedAt");
    }

    public static String string(JsonObject data, String key) {

        if (data == null
                || !data.has(key)
                || data.get(key).isJsonNull()) {

            return "";
        }

        try {
            return data.get(key).getAsString();
        } catch (Exception ignored) {
            return "";
        }
    }

    public static int number(JsonObject data, String key) {

        if (data == null
                || !data.has(key)
                || data.get(key).isJsonNull()) {

            return 0;
        }

        try {
            return data.get(key).getAsInt();
        } catch (Exception ignored) {
            return 0;
        }
    }

    public static long longNumber(JsonObject data, String key) {

        if (data == null
                || !data.has(key)
                || data.get(key).isJsonNull()) {

            return 0;
        }

        try {
            return data.get(key).getAsLong();
        } catch (Exception ignored) {
            return 0;
        }
    }
}
