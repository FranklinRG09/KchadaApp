package com.proy.kchada.activities;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.proy.kchada.R;
import com.proy.kchada.marketplace.FriendlyError;
import com.proy.kchada.marketplace.MarketplaceClient;
import com.proy.kchada.profile.ProfilePostsAdapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PublicProfileActivity extends AppCompatActivity {

    public static final String EXTRA_USER_ID = "profile_user_id";

    public static void open(Context context, String userId) {
        if (userId == null || userId.isBlank()) return;
        Intent intent = new Intent(context, PublicProfileActivity.class);
        intent.putExtra(EXTRA_USER_ID, userId);
        context.startActivity(intent);
    }

    private String userId;
    private boolean following;
    private boolean requestPending;
    private JsonObject profile;
    private TextView state, countFollowers;
    private ProgressBar progress;
    private Button follow;
    private ProfilePostsAdapter postsAdapter;

    @Override
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_public_profile);
        View root = findViewById(R.id.profileRoot);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets status = insets.getInsets(WindowInsetsCompat.Type.statusBars());
            Insets nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
            v.setPadding(0, status.top, 0, nav.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
        View back = findViewById(R.id.profileBack);
        back.setVisibility(View.VISIBLE);
        back.setOnClickListener(v -> finish());
        userId = getIntent().getStringExtra(EXTRA_USER_ID);
        if (userId == null || userId.isBlank()) {
            finish();
            return;
        }
        ((TextView) findViewById(R.id.profileHeading)).setText("Perfil público");
        findViewById(R.id.profileEdit).setVisibility(View.GONE);
        findViewById(R.id.profileEmail).setVisibility(View.GONE);
        follow = findViewById(R.id.profileFollow);
        follow.setVisibility(View.VISIBLE);
        follow.setEnabled(false);
        follow.setOnClickListener(v -> updateFollow());
        state = findViewById(R.id.profileState);
        progress = findViewById(R.id.profileProgress);
        countFollowers = findViewById(R.id.profileFollowers);
        RecyclerView list = findViewById(R.id.profilePostsList);
        postsAdapter = new ProfilePostsAdapter(id -> {
            Intent intent = new Intent(this, PostDetailActivity.class);
            intent.putExtra(PostDetailActivity.EXTRA_POST_ID, id);
            startActivity(intent);
        });
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setNestedScrollingEnabled(false);
        list.setAdapter(postsAdapter);
        loadProfile();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (profile != null && !requestPending) loadProfile();
        autoHandler.removeCallbacks(autoRefresh);
        autoHandler.postDelayed(autoRefresh, 20000L);
    }

    private String get(JsonObject json, String key) {
        try {
            return json != null && json.has(key) && !json.get(key).isJsonNull()
                    ? json.get(key).getAsString() : "";
        } catch (Exception ex) {
            return "";
        }
    }

    private final Handler autoHandler = new Handler(Looper.getMainLooper());
    private final Runnable autoRefresh = new Runnable() {
        @Override public void run() {
            if (!isFinishing() && !isDestroyed() && !requestPending) loadProfile();
            autoHandler.postDelayed(this, 20000L);
        }
    };

    @Override
    protected void onPause() {
        autoHandler.removeCallbacks(autoRefresh);
        super.onPause();
    }

    private void loadProfile() {
        progress.setVisibility(View.VISIBLE);
        state.setVisibility(View.GONE);
        MarketplaceClient.api(this).profile(userId).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(@NonNull Call<JsonObject> call, @NonNull Response<JsonObject> response) {
                if (isFinishing() || isDestroyed()) return;
                progress.setVisibility(View.GONE);
                if (!response.isSuccessful() || response.body() == null) {
                    showState(FriendlyError.fromResponse(response));
                    return;
                }
                profile = response.body();
                renderProfile();
                loadPosts();
            }

            @Override
            public void onFailure(@NonNull Call<JsonObject> call, @NonNull Throwable t) {
                if (isFinishing() || isDestroyed()) return;
                progress.setVisibility(View.GONE);
                showState(FriendlyError.fromThrowable(t));
            }
        });
    }

    private void renderProfile() {
        String name = get(profile, "fullName");
        if (name.isBlank()) name = "Usuario Kchada";
        ((TextView) findViewById(R.id.profileName)).setText(name);
        ((TextView) findViewById(R.id.profileInitial)).setText(
                name.substring(0, 1).toUpperCase(Locale.ROOT));
        String department = get(profile, "department");
        ((TextView) findViewById(R.id.profileDepartment)).setText(
                department.isBlank() ? "Sin departamento" : department);
        String bio = get(profile, "bio");
        ((TextView) findViewById(R.id.profileBio)).setText(
                bio.isBlank() ? "Sin biografía" : bio);
        ((TextView) findViewById(R.id.profilePostsCount)).setText(get(profile, "postsCount"));
        countFollowers.setText(get(profile, "followersCount"));
        ((TextView) findViewById(R.id.profileFollowing)).setText(get(profile, "followingCount"));
        ImageView image = findViewById(R.id.profilePhoto);
        String photoUrl = get(profile, "photoUrl");
        if (photoUrl.isBlank()) {
            Glide.with(this).clear(image);
            image.setVisibility(View.GONE);
        } else {
            image.setVisibility(View.VISIBLE);
            Glide.with(this).load(photoUrl).circleCrop().into(image);
        }
        boolean me = "true".equalsIgnoreCase(get(profile, "me"));
        follow.setVisibility(me ? View.GONE : View.VISIBLE);
        following = "true".equalsIgnoreCase(get(profile, "following"));
        follow.setText(following ? "Siguiendo" : "Seguir");
        follow.setEnabled(!me && !requestPending);
    }

    private void loadPosts() {
        MarketplaceClient.api(this).profilePosts(userId).enqueue(new Callback<JsonArray>() {
            @Override
            public void onResponse(@NonNull Call<JsonArray> call, @NonNull Response<JsonArray> response) {
                if (isFinishing() || isDestroyed()) return;
                if (!response.isSuccessful() || response.body() == null) {
                    showState(FriendlyError.fromResponse(response));
                    return;
                }
                List<JsonObject> posts = new ArrayList<>();
                for (JsonElement item : response.body()) {
                    if (item.isJsonObject()) posts.add(item.getAsJsonObject());
                }
                postsAdapter.setItems(posts);
                ((TextView) findViewById(R.id.profilePostsCount)).setText(
                        String.valueOf(postsAdapter.getItemCount()));
                state.setVisibility(posts.isEmpty() ? View.VISIBLE : View.GONE);
                if (posts.isEmpty()) state.setText("Este usuario todavía no tiene publicaciones.");
            }

            @Override
            public void onFailure(@NonNull Call<JsonArray> call, @NonNull Throwable t) {
                if (!isFinishing() && !isDestroyed()) showState(FriendlyError.fromThrowable(t));
            }
        });
    }

    private void updateFollow() {
        if (requestPending || profile == null) return;
        requestPending = true;
        follow.setEnabled(false);
        JsonObject request = new JsonObject();
        request.addProperty("follow", !following);
        MarketplaceClient.api(this).follow(userId, request).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(@NonNull Call<JsonObject> call, @NonNull Response<JsonObject> response) {
                if (isFinishing() || isDestroyed()) return;
                requestPending = false;
                if (response.isSuccessful() && response.body() != null) {
                    if ("true".equalsIgnoreCase(response.headers().get("X-Kchada-Queued"))) {
                        profile.addProperty("following", !following);
                        renderProfile();
                        showState("Cambio guardado localmente · pendiente de sincronización");
                    } else {
                        profile = response.body();
                        renderProfile();
                        state.setVisibility(View.GONE);
                    }
                } else {
                    follow.setEnabled(true);
                    showState(FriendlyError.fromResponse(response));
                }
            }

            @Override
            public void onFailure(@NonNull Call<JsonObject> call, @NonNull Throwable t) {
                if (isFinishing() || isDestroyed()) return;
                requestPending = false;
                follow.setEnabled(true);
                showState(FriendlyError.fromThrowable(t));
            }
        });
    }

    private void showState(String error) {
        state.setText(error);
        state.setVisibility(View.VISIBLE);
    }
}