package com.proy.kchada.notifications;

import com.google.gson.JsonObject;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class NotificationItem {

    public final String id;
    public final String type;
    public final String title;
    public final String body;
    public final String postId;
    public final String chatId;
    public final String createdAt;
    public final boolean read;

    public NotificationItem(JsonObject data) {
        id = getString(data, "id");
        type = getString(data, "type");
        title = getString(data, "title");
        body = getString(data, "body");
        postId = getString(data, "postId");
        chatId = getString(data, "chatId");
        createdAt = getString(data, "createdAt");
        read = getBoolean(data, "read");
    }

    private NotificationItem(NotificationItem original, boolean read) {
        this.id = original.id;
        this.type = original.type;
        this.title = original.title;
        this.body = original.body;
        this.postId = original.postId;
        this.chatId = original.chatId;
        this.createdAt = original.createdAt;
        this.read = read;
    }

    public NotificationItem withRead(boolean value) {
        return new NotificationItem(this, value);
    }

    private static String getString(JsonObject data, String key) {
        try {
            if (data == null
                    || !data.has(key)
                    || data.get(key).isJsonNull()) {
                return "";
            }

            return data.get(key).getAsString();

        } catch (Exception ignored) {
            return "";
        }
    }

    private static boolean getBoolean(JsonObject data, String key) {
        try {
            return data != null
                    && data.has(key)
                    && !data.get(key).isJsonNull()
                    && data.get(key).getAsBoolean();

        } catch (Exception ignored) {
            return false;
        }
    }

    public String displayTitle() {
        if (!title.isBlank()) {
            return title;
        }

        switch (type.toUpperCase(Locale.ROOT)) {
            case "LIKE":
                return "Nuevo me gusta";
            case "COMMENT":
                return "Nuevo comentario";
            case "FOLLOW":
                return "Nuevo seguidor";
            case "MESSAGE":
                return "Nuevo mensaje";
            case "POST_SOLD":
                return "Producto vendido";
            default:
                return "Notificación de Kchada";
        }
    }

    public String displayDate() {
        if (createdAt.isBlank()) {
            return "";
        }

        try {
            Instant instant = Instant.parse(createdAt);

            LocalDateTime localDate = LocalDateTime.ofInstant(
                    instant,
                    ZoneId.systemDefault()
            );

            return localDate.format(
                    DateTimeFormatter.ofPattern(
                            "dd MMM · HH:mm",
                            new Locale("es", "SV")
                    )
            );

        } catch (Exception ignored) {
            return "";
        }
    }

    public String symbol() {
        switch (type.toUpperCase(Locale.ROOT)) {
            case "LIKE":
                return "♥";
            case "COMMENT":
                return "▤";
            case "FOLLOW":
                return "＋";
            case "MESSAGE":
                return "✉";
            case "POST_SOLD":
                return "✓";
            default:
                return "●";
        }
    }
}
