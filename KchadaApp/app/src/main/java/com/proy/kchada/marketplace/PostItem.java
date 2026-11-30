package com.proy.kchada.marketplace;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;

import java.util.ArrayList;
import java.util.List;

public final class PostItem {

    public final String id;
    public final String ownerId;
    public final String title;
    public final String description;
    public final String category;
    public final String department;
    public final String imageUrl;
    public final List<String> imageUrls;
    public final String condition;
    public final String status;
    public final String createdAt;
    public final String authorName;
    public final String authorPhotoUrl;
    public final double price;
    public final Double latitude;
    public final Double longitude;
    public final long likes;
    public final long comments;
    public final long saves;

    public PostItem(JsonObject json) {

        id = text(json, "id");

        ownerId = first(
                text(json, "ownerId"),
                text(json, "authorId")
        );

        title = text(json, "title");
        description = text(json, "description");
        category = text(json, "category");
        department = text(json, "department");
        imageUrl = text(json, "imageUrl");

        List<String> images = new ArrayList<>();

        if (json != null
                && json.has("imageUrls")
                && json.get("imageUrls").isJsonArray()) {

            JsonArray array = json.getAsJsonArray("imageUrls");

            for (JsonElement element : array) {
                if (element.isJsonPrimitive()) {

                    String url = element.getAsString();

                    if (url.startsWith("https://")
                            && !images.contains(url)) {
                        images.add(url);
                    }
                }
            }
        }

        imageUrls = PostPhotoCarousel.urls(images, imageUrl);

        condition = text(json, "condition");

        status = "true".equalsIgnoreCase(
                text(json, "sold")
        )
                ? "SOLD"
                : first(text(json, "status"), "ACTIVE");

        createdAt = text(json, "createdAt");

        authorName = first(
                text(json, "authorName"),
                text(json, "ownerName"),
                text(json, "fullName")
        );

        authorPhotoUrl = first(
                text(json, "authorPhotoUrl"),
                text(json, "ownerPhotoUrl"),
                text(json, "photoUrl")
        );

        price = number(json, "price");
        latitude = optionalNumber(json, "latitude");
        longitude = optionalNumber(json, "longitude");

        likes = (long) (
                number(json, "likesCount") != 0
                        ? number(json, "likesCount")
                        : number(json, "likeCount")
        );

        comments = (long) (
                number(json, "commentsCount") != 0
                        ? number(json, "commentsCount")
                        : number(json, "commentCount")
        );

        saves = (long) (
                number(json, "savesCount") != 0
                        ? number(json, "savesCount")
                        : number(json, "saveCount")
        );
    }

    public static String text(JsonObject json, String key) {

        JsonElement value = json == null ? null : json.get(key);

        try {
            return value == null
                    || value.isJsonNull()
                    || !value.isJsonPrimitive()
                    ? ""
                    : value.getAsString();

        } catch (Exception ignored) {
            return "";
        }
    }

    public static String first(String... values) {

        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }

        return "";
    }

    private static Double optionalNumber(JsonObject json, String key) {
        try {
            JsonElement value = json == null ? null : json.get(key);
            if (value == null || value.isJsonNull()) return null;
            double n = value.getAsDouble();
            return Double.isFinite(n) ? n : null;
        } catch (Exception ignored) { return null; }
    }

    private static double number(JsonObject json, String key) {

        try {
            JsonElement value = json == null ? null : json.get(key);

            return value == null || value.isJsonNull()
                    ? 0
                    : value.getAsDouble();

        } catch (Exception ignored) {
            return 0;
        }
    }
}
