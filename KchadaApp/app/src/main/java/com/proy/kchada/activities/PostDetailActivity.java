package com.proy.kchada.activities;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.FrameLayout;
import com.bumptech.glide.Glide;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.proy.kchada.R;
import com.proy.kchada.marketplace.FriendlyError;
import com.proy.kchada.marketplace.MarketplaceClient;
import com.proy.kchada.marketplace.PostItem;
import com.proy.kchada.marketplace.PostPhotoCarousel;
import com.proy.kchada.offline.OfflineEvents;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PostDetailActivity extends AppCompatActivity {


    private String postId = "";

    private final OfflineEvents.Listener offlineListener = path -> {
        if (postId != null
                && !postId.isBlank()
                && path.equals("network-connected")) {
            loadPost();
        }
    };

    public static final String EXTRA_POST_ID = "post_id";
    private PostItem currentPost;
    private EditText commentInput;
    private LinearLayout commentList;
    private Button contact;
    private Button availabilityButton;
    private TextView status;
    private String currentUserId = "";
    private boolean changingAvailability = false;

    private final Map<String, JsonObject> authors = new HashMap<>();
    private final Set<String> authorPending = new HashSet<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        );

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_post_detail);

        View root = findViewById(R.id.detailRoot);

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets top = insets.getInsets(
                    WindowInsetsCompat.Type.statusBars()
            );
            Insets bottom = insets.getInsets(
                    WindowInsetsCompat.Type.navigationBars()
            );
            Insets keyboard = insets.getInsets(
                    WindowInsetsCompat.Type.ime()
            );

            view.setPadding(
                    0,
                    top.top,
                    0,
                    Math.max(bottom.bottom, keyboard.bottom)
            );

            return insets;
        });

        ViewCompat.requestApplyInsets(root);

        postId = getIntent().getStringExtra(EXTRA_POST_ID);

        if (postId == null || postId.isBlank()) {
            finish();
            return;
        }

        findViewById(R.id.detailBack)
                .setOnClickListener(v -> finish());

        commentInput = findViewById(R.id.detailCommentInput);
        commentList = findViewById(R.id.detailCommentList);
        contact = findViewById(R.id.detailContact);
        availabilityButton = findViewById(R.id.detailAvailability);
        status = findViewById(R.id.detailStatus);

        availabilityButton.setVisibility(View.GONE);
        availabilityButton.setOnClickListener(
                v -> changeAvailability()
        );

        contact.setEnabled(false);
        contact.setOnClickListener(v -> {
            if (currentPost == null) {
                return;
            }

            if (isOwner()) {
                PostEditorActivity.open(this, postId);
            } else if ("ACTIVE".equalsIgnoreCase(currentPost.status)) {
                Intent intent = new Intent(this, ChatActivity.class);
                intent.putExtra(ChatActivity.EXTRA_POST_ID, postId);
                startActivity(intent);
            }
        });

        findViewById(R.id.detailSendComment)
                .setOnClickListener(v -> sendComment());

        loadPost();
        loadCurrentUser();
        loadComments();
    }

    private boolean validLocation(PostItem post) {
        return post != null
                && post.latitude != null
                && post.longitude != null
                && Double.isFinite(post.latitude)
                && Double.isFinite(post.longitude)
                && post.latitude >= -90
                && post.latitude <= 90
                && post.longitude >= -180
                && post.longitude <= 180;
    }

    private void displayLocation() {
        TextView locationView = findViewById(R.id.detailMeta);

        if (currentPost == null) {
            locationView.setText("");
            locationView.setOnClickListener(null);
            return;
        }

        String base = currentPost.department
                + " · " + currentPost.category;

        if (!validLocation(currentPost)) {
            locationView.setText(base);
            locationView.setOnClickListener(null);
            locationView.setClickable(false);
            return;
        }

        String action = "Ver ubicación exacta";
        String fullText = base + " · " + action;

        SpannableString styled = new SpannableString(fullText);
        int start = fullText.indexOf(action);

        styled.setSpan(
                new ForegroundColorSpan(
                        ContextCompat.getColor(
                                PostDetailActivity.this,
                                R.color.k_blue
                        )
                ),
                start,
                start + action.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        );

        styled.setSpan(
                new StyleSpan(Typeface.BOLD),
                start,
                start + action.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        );

        locationView.setText(styled);
        locationView.setClickable(true);
        locationView.setOnClickListener(v -> openLocation());
    }

    private void openLocation() {
        if (!validLocation(currentPost)) {
            return;
        }

        String coordinates = String.format(
                Locale.US,
                "%.7f,%.7f",
                currentPost.latitude,
                currentPost.longitude
        );

        Uri geo = Uri.parse(
                "geo:0,0?q=" + Uri.encode(coordinates)
        );

        Intent mapIntent = new Intent(Intent.ACTION_VIEW, geo);

        try {
            startActivity(mapIntent);
        } catch (ActivityNotFoundException exception) {
            Uri web = Uri.parse(
                    "https://www.google.com/maps/search/?api=1&query="
                            + Uri.encode(coordinates)
            );

            try {
                startActivity(new Intent(Intent.ACTION_VIEW, web));
            } catch (ActivityNotFoundException ignored) {
                showStatus("No se encontró una aplicación de mapas");
            }
        }
    }

    private void loadPost() {
        MarketplaceClient.api(this)
                .post(postId)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (!response.isSuccessful()
                                || response.body() == null) {
                            showStatus(
                                    FriendlyError.fromResponse(response)
                            );
                            return;
                        }

                        currentPost = new PostItem(response.body());

                        ((TextView) findViewById(R.id.detailTitle))
                                .setText(currentPost.title);

                        ((TextView) findViewById(R.id.detailPrice))
                                .setText(
                                        String.format(
                                                Locale.US,
                                                "$%,.2f",
                                                currentPost.price
                                        )
                                );

                        ((TextView) findViewById(R.id.detailDescription))
                                .setText(currentPost.description);

                        displayLocation();

                        ((TextView) findViewById(R.id.detailCounts))
                                .setText(
                                        currentPost.likes
                                                + " Me gusta · "
                                                + currentPost.comments
                                                + " comentarios"
                                );

                        boolean sold = "SOLD".equalsIgnoreCase(
                                currentPost.status
                        );

                        showStatus(
                                sold ? "Producto vendido" : ""
                        );

                        updateOwnerActions();

                        TextView seller = findViewById(R.id.detailSeller);

                        seller.setText(
                                currentPost.authorName.isBlank()
                                        ? "Usuario Kchada"
                                        : currentPost.authorName
                        );

                        seller.setOnClickListener(v -> {
                            if (!currentPost.ownerId.isBlank()) {
                                PublicProfileActivity.open(
                                        PostDetailActivity.this,
                                        currentPost.ownerId
                                );
                            }
                        });

                        fetchAuthor(
                                currentPost.ownerId,
                                seller,
                                null
                        );

                        ImageView image = findViewById(R.id.detailImage);

                        PostPhotoCarousel.bind(
                                image,
                                findViewById(R.id.detailImageCounter),
                                findViewById(R.id.detailImageDots),
                                currentPost.imageUrls,
                                null
                        );
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable error
                    ) {
                        if (!isFinishing() && !isDestroyed()) {
                            showStatus(
                                    FriendlyError.fromThrowable(error)
                            );
                        }
                    }
                });
    }

    @Override
    protected void onResume() {
        super.onResume();
        com.proy.kchada.offline.OfflineEvents.register(offlineListener);

        if (postId != null
                && !postId.isBlank()
                && currentPost != null) {
            loadPost();
        }
    }

    @Override
    protected void onPause() {
        com.proy.kchada.offline.OfflineEvents.unregister(offlineListener);
        super.onPause();
    }

    private void loadCurrentUser() {
        MarketplaceClient.api(this)
                .myProfile()
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (response.isSuccessful()
                                && response.body() != null) {

                            currentUserId = PostItem.first(
                                    PostItem.text(
                                            response.body(),
                                            "userId"
                                    ),
                                    PostItem.text(
                                            response.body(),
                                            "id"
                                    )
                            );

                            updateOwnerActions();
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable error
                    ) {
                    }
                });
    }

    private boolean isOwner() {
        return currentPost != null
                && !currentUserId.isBlank()
                && currentUserId.equals(currentPost.ownerId);
    }

    private void updateOwnerActions() {
        if (currentPost == null) {
            return;
        }

        boolean sold = "SOLD".equalsIgnoreCase(
                currentPost.status
        );

        if (isOwner()) {
            contact.setText("Editar publicación");
            contact.setEnabled(true);

            availabilityButton.setVisibility(View.VISIBLE);
            availabilityButton.setText(
                    sold
                            ? "Volver a marcar disponible"
                            : "Marcar como vendido"
            );

            availabilityButton.setEnabled(!changingAvailability);
        } else {
            contact.setText(
                    sold
                            ? "Producto vendido"
                            : "Contactar al vendedor"
            );

            contact.setEnabled(!sold);
            availabilityButton.setVisibility(View.GONE);
        }
    }

    private void changeAvailability() {
        if (!isOwner() || changingAvailability) {
            return;
        }

        boolean available = "SOLD".equalsIgnoreCase(
                currentPost.status
        );

        JsonObject request = new JsonObject();
        request.addProperty("available", available);

        changingAvailability = true;
        availabilityButton.setEnabled(false);

        MarketplaceClient.api(this)
                .setPublicationAvailability(postId, request)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        changingAvailability = false;

                        if (response.isSuccessful()) {
                            loadPost();
                        } else {
                            showStatus(
                                    FriendlyError.fromResponse(response)
                            );
                            updateOwnerActions();
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable error
                    ) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        changingAvailability = false;

                        showStatus(
                                FriendlyError.fromThrowable(error)
                        );

                        updateOwnerActions();
                    }
                });
    }

    private void showStatus(String value) {
        status.setText(value);
        status.setVisibility(
                value.isEmpty()
                        ? View.GONE
                        : View.VISIBLE
        );
    }

    private void loadComments() {
        MarketplaceClient.api(this)
                .comments(postId)
                .enqueue(new Callback<JsonArray>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonArray> call,
                            @NonNull Response<JsonArray> response
                    ) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        commentList.removeAllViews();

                        if (!response.isSuccessful()
                                || response.body() == null) {
                            emptyComments(
                                    "No se pudieron cargar los comentarios"
                            );
                            return;
                        }

                        for (JsonElement entry : response.body()) {
                            if (!entry.isJsonObject()) {
                                continue;
                            }

                            JsonObject comment = entry.getAsJsonObject();

                            String body = PostItem.text(
                                    comment,
                                    "text"
                            );

                            if (body.isBlank()) {
                                continue;
                            }

                            String authorId = PostItem.first(
                                    PostItem.text(
                                            comment,
                                            "authorId"
                                    ),
                                    PostItem.text(
                                            comment,
                                            "userId"
                                    )
                            );

                            String author = PostItem.text(
                                    comment,
                                    "authorName"
                            );

                            if (author.isBlank()) {
                                author = "Usuario de Kchada";
                            }

                            View row = LayoutInflater
                                    .from(PostDetailActivity.this)
                                    .inflate(
                                            R.layout.item_kchada_comment,
                                            commentList,
                                            false
                                    );

                            TextView avatar = row.findViewById(
                                    R.id.commentAvatarInitial
                            );

                            TextView title = row.findViewById(
                                    R.id.commentAuthorName
                            );

                            TextView text = row.findViewById(
                                    R.id.commentText
                            );

                            TextView date = row.findViewById(
                                    R.id.commentDate
                            );

                            title.setText(author);

                            avatar.setText(
                                    author.substring(0, 1)
                                            .toUpperCase(Locale.ROOT)
                            );

                            fetchAuthor(
                                    authorId,
                                    title,
                                    avatar
                            );

                            text.setText(body);

                            date.setText(
                                    formatDate(
                                            PostItem.text(
                                                    comment,
                                                    "createdAt"
                                            )
                                    )
                            );

                            View.OnClickListener openAuthor = v -> {
                                if (!authorId.isBlank()) {
                                    PublicProfileActivity.open(
                                            PostDetailActivity.this,
                                            authorId
                                    );
                                }
                            };

                            title.setOnClickListener(openAuthor);
                            avatar.setOnClickListener(openAuthor);
                            ImageView avatarPhoto = row.findViewById(R.id.commentAvatarPhoto);
                            avatarPhoto.setOnClickListener(openAuthor);

                            row.setTag(authorId);
                            commentList.addView(row);
                        }

                        if (commentList.getChildCount() == 0) {
                            emptyComments(
                                    "Todavía no hay comentarios"
                            );
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonArray> call,
                            @NonNull Throwable error
                    ) {
                        if (!isFinishing() && !isDestroyed()) {
                            emptyComments(
                                    "No se pudieron cargar los comentarios"
                            );
                        }
                    }
                });
    }

    private void fetchAuthor(
            String id,
            TextView label,
            TextView avatar
    ) {
        if (id == null || id.isBlank()) {
            return;
        }

        JsonObject cached = authors.get(id);

        if (cached != null) {
            displayAuthor(cached, label, avatar);
            return;
        }

        if (authorPending.contains(id)) {
            return;
        }

        authorPending.add(id);

        MarketplaceClient.api(this)
                .profile(id)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {
                        authorPending.remove(id);

                        if (isFinishing()
                                || isDestroyed()
                                || !response.isSuccessful()
                                || response.body() == null) {
                            return;
                        }

                        JsonObject data = response.body();
                        authors.put(id, data);

                        displayAuthor(data, label, avatar);

                        for (int i = 0; i < commentList.getChildCount(); i++) {
                            View child = commentList.getChildAt(i);
                            Object tag = child.getTag();

                            if (id.equals(tag)) {
                                displayAuthor(
                                        data,
                                        child.findViewById(
                                                R.id.commentAuthorName
                                        ),
                                        child.findViewById(
                                                R.id.commentAvatarInitial
                                        )
                                );
                            }
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable error
                    ) {
                        authorPending.remove(id);
                    }
                });
    }

    private void displayAuthor(
            JsonObject data,
            TextView label,
            TextView avatar
    ) {
        if (label == null) {
            return;
        }

        String fullName = PostItem.first(
                PostItem.text(data, "fullName"),
                PostItem.text(data, "displayName")
        );

        if (fullName.isBlank()) {
            return;
        }

        label.setText(fullName);

        if (avatar != null) {
            avatar.setText(fullName.substring(0, 1).toUpperCase(Locale.ROOT));
            if (avatar.getParent() instanceof FrameLayout) {
                FrameLayout frame = (FrameLayout) avatar.getParent();
                ImageView photo = frame.findViewById(R.id.commentAvatarPhoto);
                if (photo != null) {
                    String photoUrl = PostItem.text(data, "photoUrl");
                    Glide.with(photo).clear(photo);
                    if (photoUrl.startsWith("https://")) {
                        photo.setVisibility(View.VISIBLE);
                        avatar.setVisibility(View.INVISIBLE);
                        Glide.with(photo).load(photoUrl).circleCrop().into(photo);
                    } else {
                        photo.setVisibility(View.GONE);
                        avatar.setVisibility(View.VISIBLE);
                    }
                }
            }
        }
    }

    private String formatDate(String raw) {
        if (raw.isBlank()) {
            return "";
        }

        try {
            return DateTimeFormatter
                    .ofPattern("dd/MM/yyyy HH:mm")
                    .withZone(ZoneId.systemDefault())
                    .format(Instant.parse(raw));
        } catch (Exception ignored) {
            return raw;
        }
    }

    private void emptyComments(String message) {
        commentList.removeAllViews();

        TextView text = new TextView(this);
        text.setText(message);
        text.setTextColor(getColor(R.color.k_secondary));
        text.setPadding(12, 16, 12, 16);

        commentList.addView(text);
    }

    private void sendComment() {
        String text = commentInput
                .getText()
                .toString()
                .trim();

        if (text.isEmpty() || text.length() > 500) {
            commentInput.setError(
                    "Escribe un comentario de hasta 500 caracteres"
            );
            return;
        }

        JsonObject request = new JsonObject();
        request.addProperty("text", text);
        request.addProperty("clientCommentId", java.util.UUID.randomUUID().toString());

        View send = findViewById(R.id.detailSendComment);
        send.setEnabled(false);

        MarketplaceClient.api(this)
                .comment(postId, request)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        send.setEnabled(true);

                        if (response.isSuccessful()) {
                            commentInput.setText("");
                            loadComments();
                            if ("true".equalsIgnoreCase(response.headers().get("X-Kchada-Queued"))) {
                                showStatus("Comentario guardado en el teléfono · pendiente de sincronización");
                            } else {
                                loadPost();
                            }
                        } else {
                            commentInput.setError(
                                    FriendlyError.fromResponse(response)
                            );
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable error
                    ) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        send.setEnabled(true);
                        commentInput.setError(
                                FriendlyError.fromThrowable(error)
                        );
                    }
                });
    }
}