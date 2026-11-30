package com.proy.kchada.chat;

import com.google.gson.JsonObject;

public class MessageItem {

    public final String id;
    public final String senderId;
    public final String text;
    public final String createdAt;
    public final long sequence;
    public final boolean read;
    public final boolean pending;
    public final boolean failed;
    public final String chatId;

    public MessageItem(JsonObject data) {

        id = ChatItem.string(data, "id");
        chatId = ChatItem.string(data, "chatId");
        pending = booleanValue(data, "pending");
        failed = booleanValue(data, "failed");
        senderId = ChatItem.string(data, "senderId");
        text = ChatItem.string(data, "text");
        createdAt = ChatItem.string(data, "createdAt");
        sequence = ChatItem.longNumber(data, "sequence");

        boolean value = false;

        try {
            if (data.has("read")
                    && !data.get("read").isJsonNull()) {

                value = data.get("read").getAsBoolean();
            }
        } catch (Exception ignored) {
            value = false;
        }

        read = value;
    }

    private static boolean booleanValue(JsonObject data, String key) {
        try {
            return data.has(key) && !data.get(key).isJsonNull()
                    && data.get(key).getAsBoolean();
        } catch (Exception ignored) { return false; }
    }
}
