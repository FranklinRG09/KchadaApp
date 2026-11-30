package com.proy.kchada.profile;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public final class ProfileData {

    public final String userId;
    public final String name;
    public final String lastName;
    public final String email;
    public final String bio;
    public final String photoUrl;
    public final String department;

    public final int followers;
    public final int following;
    public final int posts;

    public ProfileData(JsonObject json) {

        JsonObject user = object(json, "user");

        userId = first(
                text(json, "userId"),
                text(user, "id"),
                text(json, "id")
        );

        name = first(
                text(json, "name"),
                text(user, "name")
        );

        lastName = first(
                text(json, "lastName"),
                text(user, "lastName")
        );

        email = first(
                text(json, "email"),
                text(user, "email")
        );

        bio = text(json, "bio");
        photoUrl = text(json, "photoUrl");
        department = text(json, "department");

        followers = number(
                json,
                "followersCount",
                "followers"
        );

        following = number(
                json,
                "followingCount",
                "following"
        );

        posts = number(
                json,
                "postsCount",
                "posts"
        );
    }

    public String fullName() {

        String result = (
                name + " " + lastName
        ).trim();

        return result.isEmpty()
                ? "Usuario de Kchada"
                : result;
    }

    public static String text(JsonObject json, String key) {

        try {

            if (json == null
                    || !json.has(key)
                    || json.get(key).isJsonNull()) {
                return "";
            }

            JsonElement element = json.get(key);

            return element.isJsonPrimitive()
                    ? element.getAsString()
                    : "";

        } catch (Exception ignored) {
            return "";
        }
    }

    public static JsonObject object(
            JsonObject json,
            String key
    ) {

        if (json == null
                || !json.has(key)
                || !json.get(key).isJsonObject()) {
            return null;
        }

        return json.getAsJsonObject(key);
    }

    public static String first(String... values) {

        for (String value : values) {

            if (value != null && !value.isBlank()) {
                return value;
            }
        }

        return "";
    }

    public static int number(
            JsonObject json,
            String... keys
    ) {

        if (json == null) {
            return 0;
        }

        for (String key : keys) {

            try {

                if (json.has(key)
                        && json.get(key).isJsonPrimitive()) {

                    return Math.max(
                            0,
                            json.get(key).getAsInt()
                    );
                }

            } catch (Exception ignored) {
                // Intentar con el siguiente campo.
            }
        }

        return 0;
    }
}
