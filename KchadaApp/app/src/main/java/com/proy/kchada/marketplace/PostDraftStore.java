
package com.proy.kchada.marketplace;

import android.content.Context;
import android.content.SharedPreferences;

public final class PostDraftStore {

    private static final String PREFS = "kchada_post_drafts";

    private final SharedPreferences preferences;

    public PostDraftStore(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void save(
            String title,
            String description,
            String price,
            String category,
            String condition,
            String department,
            String imageUrl,
            String latitude,
            String longitude
    ) {
        preferences.edit()
                .putString("title", title)
                .putString("description", description)
                .putString("price", price)
                .putString("category", category)
                .putString("condition", condition)
                .putString("department", department)
                .putString("imageUrl", imageUrl)
                .putString("latitude", latitude)
                .putString("longitude", longitude)
                .apply();
    }

    public String get(String key) {
        return preferences.getString(key, "");
    }

    public boolean hasDraft() {
        return preferences.contains("title");
    }

    public void clear() {
        preferences.edit().clear().apply();
    }
}
