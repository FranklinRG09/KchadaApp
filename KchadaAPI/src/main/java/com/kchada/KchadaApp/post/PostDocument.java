package com.kchada.KchadaApp.post;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentSnapshot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record PostDocument(
        String id,
        String ownerId,
        String title,
        String description,
        long priceCents,
        String category,
        ItemCondition condition,
        String department,
        String imageUrl,
        Double latitude,
        Double longitude,
        PostStatus status,
        long version,
        long likeCount,
        long commentCount,
        long saveCount,
        Date createdAt,
        Date updatedAt,
        List<String> imageUrls
) {
    public PostDocument {
        imageUrls = imageUrls == null ? List.of() : List.copyOf(imageUrls);
    }

    public PostDocument(
            String id, String ownerId, String title, String description,
            long priceCents, String category, ItemCondition condition,
            String department, String imageUrl, Double latitude,
            Double longitude, PostStatus status, long version,
            long likeCount, long commentCount, long saveCount,
            Date createdAt, Date updatedAt
    ) {
        this(id, ownerId, title, description, priceCents, category,
                condition, department, imageUrl, latitude, longitude,
                status, version, likeCount, commentCount, saveCount,
                createdAt, updatedAt,
                imageUrl == null || imageUrl.isBlank() ? List.of() : List.of(imageUrl));
    }

    public Map<String, Object> toMap() {
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("ownerId", ownerId);
        data.put("title", title);
        data.put("description", description);
        data.put("priceCents", priceCents);
        data.put("category", category);
        data.put("condition", condition.name());
        data.put("department", department);
        data.put("imageUrl", imageUrl);
        data.put("imageUrls", imageUrls);
        data.put("latitude", latitude);
        data.put("longitude", longitude);
        data.put("status", status.name());
        data.put("sold", status == PostStatus.SOLD);
        data.put("version", version);
        data.put("likeCount", likeCount);
        data.put("commentCount", commentCount);
        data.put("saveCount", saveCount);
        data.put("createdAt", createdAt);
        data.put("updatedAt", updatedAt);
        return data;
    }

    public static PostDocument fromSnapshot(DocumentSnapshot snapshot) {
        if (snapshot == null || !snapshot.exists()) return null;
        Map<String, Object> data = snapshot.getData();
        if (data == null) return null;

        String owner = string(data.get("ownerId"));
        if (owner.isBlank()) owner = string(data.get("authorId"));

        String statusValue = string(data.get("status"));
        if (statusValue.isBlank()) statusValue = Boolean.TRUE.equals(data.get("sold")) ? "SOLD" : "ACTIVE";
        PostStatus status;
        try {
            status = PostStatus.valueOf(statusValue.toUpperCase());
        } catch (IllegalArgumentException exception) {
            status = PostStatus.ACTIVE;
        }

        String conditionValue = string(data.get("condition"));
        ItemCondition condition;
        try {
            condition = ItemCondition.valueOf(conditionValue.toUpperCase());
        } catch (IllegalArgumentException exception) {
            condition = ItemCondition.USED;
        }

        Object rawCents = data.get("priceCents");
        long cents;
        if (rawCents instanceof Number number) {
            cents = number.longValue();
        } else {
            try {
                cents = new BigDecimal(String.valueOf(data.getOrDefault("price", "0")))
                        .multiply(BigDecimal.valueOf(100))
                        .setScale(0, RoundingMode.HALF_UP).longValueExact();
            } catch (Exception exception) {
                cents = 0;
            }
        }

        List<String> images = new ArrayList<>();
        Object rawImages = data.get("imageUrls");
        if (rawImages instanceof List<?> list) {
            for (Object image : list) {
                if (image instanceof String value && value.startsWith("https://")
                        && !images.contains(value) && images.size() < 3) {
                    images.add(value);
                }
            }
        }
        String cover = string(data.get("imageUrl"));
        if (cover.isBlank() && !images.isEmpty()) cover = images.get(0);
        if (images.isEmpty() && !cover.isBlank()) images.add(cover);

        Date created = date(data.get("createdAt"));
        Date updated = date(data.get("updatedAt"));
        if (created == null) created = updated == null ? new Date(0) : updated;
        if (updated == null) updated = created;

        return new PostDocument(
                snapshot.getId(), owner, string(data.get("title")),
                string(data.get("description")), cents,
                string(data.get("category")), condition,
                string(data.get("department")), cover,
                number(data.get("latitude")), number(data.get("longitude")),
                status, count(data.get("version"), 1),
                count(data.getOrDefault("likeCount", data.get("likesCount")), 0),
                count(data.getOrDefault("commentCount", data.get("commentsCount")), 0),
                count(data.getOrDefault("saveCount", data.get("savesCount")), 0),
                created, updated, images
        );
    }

    private static String string(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static long count(Object value, long fallback) {
        return value instanceof Number number ? number.longValue() : fallback;
    }

    private static Double number(Object value) {
        return value instanceof Number number ? number.doubleValue() : null;
    }

    private static Date date(Object value) {
        if (value instanceof Date date) return date;
        if (value instanceof Timestamp timestamp) return timestamp.toDate();
        if (value instanceof Number number) return new Date(number.longValue());
        if (value instanceof String string) {
            try { return Date.from(Instant.parse(string)); }
            catch (Exception ignored) { return null; }
        }
        return null;
    }

    public PostDocument withDetails(PostRequest request, long newPriceCents) {
        String cover = request.imageUrl() == null || request.imageUrl().isBlank()
                ? null : request.imageUrl().trim();
        List<String> images = cover == null ? List.of()
                : cover.equals(imageUrl) && !imageUrls.isEmpty() ? imageUrls : List.of(cover);
        return new PostDocument(id, ownerId, request.title().trim(),
                request.description().trim(), newPriceCents,
                request.category().trim(), request.condition(),
                request.department().trim(), cover,
                request.latitude(), request.longitude(), status,
                version + 1, likeCount, commentCount, saveCount,
                createdAt, new Date(), images);
    }

    public PostDocument withStatus(PostStatus newStatus) {
        return new PostDocument(id, ownerId, title, description, priceCents,
                category, condition, department, imageUrl, latitude,
                longitude, newStatus, version + 1, likeCount,
                commentCount, saveCount, createdAt, new Date(), imageUrls);
    }
}