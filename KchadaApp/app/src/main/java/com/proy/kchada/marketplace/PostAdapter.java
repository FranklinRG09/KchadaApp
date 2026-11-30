package com.proy.kchada.marketplace;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.gson.JsonObject;
import com.proy.kchada.R;
import com.proy.kchada.activities.PostDetailActivity;
import com.proy.kchada.activities.PostEditorActivity;
import com.proy.kchada.activities.PublicProfileActivity;
import com.proy.kchada.offline.OfflineReactionStore;
import com.proy.kchada.offline.OfflineSnapshotStore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PostAdapter
        extends RecyclerView.Adapter<PostAdapter.Holder> {

    private final Context context;
    private final List<PostItem> items = new ArrayList<>();

    private final Map<String, Boolean> liked = new HashMap<>();
    private final Map<String, Boolean> saved = new HashMap<>();

    private final Map<String, Long> likeCounts = new HashMap<>();
    private final Map<String, Long> saveCounts = new HashMap<>();

    private final Map<String, JsonObject> sellers = new HashMap<>();

    private final Set<String> sellerPending = new HashSet<>();
    private final Set<String> interactionLoaded = new HashSet<>();
    private final Set<String> interactionPending = new HashSet<>();
    private final Set<String> busy = new HashSet<>();
    private final Set<String> sold = new HashSet<>();
    private final Set<String> available = new HashSet<>();
    private final Set<String> deleted = new HashSet<>();

    private String currentUserId = "";

    public PostAdapter(Context context) {

        this.context = context;

        MarketplaceClient.api(context)
                .myProfile()
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {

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

                            notifyDataSetChanged();
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable t
                    ) {
                    }
                });
    }

    public void replace(List<PostItem> posts) {

        items.clear();

        if (posts != null) {
            for (PostItem p : posts) {
                if (!deleted.contains(p.id)
                        && !new OfflineSnapshotStore(context).isDeleted(p.id)
                        && !"DELETED".equalsIgnoreCase(p.status)) {
                    items.add(p);
                }
            }
        }

        OfflineReactionStore store = new OfflineReactionStore(context);
        likeCounts.keySet().removeIf(id -> !store.hasPending(id, true));
        saveCounts.keySet().removeIf(id -> !store.hasPending(id, false));
        interactionLoaded.clear();
        notifyDataSetChanged();
    }

    public void append(List<PostItem> posts) {

        if (posts == null) {
            return;
        }

        for (PostItem p : posts) {

            if (deleted.contains(p.id)
                    || new OfflineSnapshotStore(context).isDeleted(p.id)
                    || "DELETED".equalsIgnoreCase(p.status)
                    || find(p.id) != null) {
                continue;
            }

            int index = items.size();

            items.add(p);
            notifyItemInserted(index);
        }
    }

    public PostItem lastItem() {

        return items.isEmpty()
                ? null
                : items.get(items.size() - 1);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int type
    ) {

        View root = LayoutInflater
                .from(parent.getContext())
                .inflate(
                        R.layout.item_kchada_post,
                        parent,
                        false
                );

        return new Holder(root);
    }

    @Override
    public void onBindViewHolder(
            @NonNull Holder h,
            int position
    ) {

        PostItem p = items.get(position);

        h.title.setText(p.title);
        h.description.setText(p.description);

        h.price.setText(
                String.format(
                        Locale.US,
                        "$%,.2f",
                        p.price
                )
        );

        h.meta.setText(
                p.department + " · "
                        + ("NEW".equalsIgnoreCase(p.condition)
                        ? "Nuevo"
                        : "Usado")
        );

        boolean isSold = (
                "SOLD".equalsIgnoreCase(p.status)
                        || sold.contains(p.id)
        ) && !available.contains(p.id);

        boolean pending = "PENDING".equalsIgnoreCase(p.status)
                || "FAILED".equalsIgnoreCase(p.status);
        h.sold.setVisibility(
                isSold || pending ? View.VISIBLE : View.GONE
        );
        h.sold.setText(
                "FAILED".equalsIgnoreCase(p.status) ? "Error al publicar"
                        : pending ? "PENDIENTE" : "VENDIDO"
        );

        h.sold.setTextSize(
                "FAILED".equalsIgnoreCase(p.status) ? 20f : 27f
        );
        PostPhotoCarousel.bind(
                h.image,
                h.imageCounter,
                h.imageDots,
                p.imageUrls,
                () -> {
                    if (pending) Toast.makeText(context,
                            "La publicación todavía está pendiente", Toast.LENGTH_SHORT).show();
                    else openPost(p.id);
                }
        );

        JsonObject seller = sellers.get(p.ownerId);

        String author = PostItem.first(
                seller != null
                        ? PostItem.text(seller, "fullName")
                        : "",
                seller != null
                        ? PostItem.text(seller, "displayName")
                        : "",
                p.authorName
        );

        if (author.isBlank()) {
            author = "Usuario Kchada";
        }

        String photoUrl = PostItem.first(
                seller != null
                        ? PostItem.text(seller, "photoUrl")
                        : "",
                p.authorPhotoUrl
        );

        h.author.setText(author);

        h.initial.setText(
                author.substring(0, 1)
                        .toUpperCase(Locale.ROOT)
        );

        if (!photoUrl.isBlank()) {

            h.avatar.setVisibility(View.VISIBLE);

            Glide.with(h.avatar)
                    .load(photoUrl)
                    .circleCrop()
                    .into(h.avatar);

        } else {

            Glide.with(h.avatar).clear(h.avatar);
            h.avatar.setVisibility(View.GONE);
        }

        if (!p.ownerId.isBlank()
                && seller == null
                && !sellerPending.contains(p.ownerId)) {

            loadSeller(p.ownerId);
        }

        View.OnClickListener openSeller = v -> {

            if (!p.ownerId.isBlank()) {

                PublicProfileActivity.open(
                        context,
                        p.ownerId
                );

            } else {

                Toast.makeText(
                        context,
                        "Esta publicación no tiene un propietario identificable",
                        Toast.LENGTH_SHORT
                ).show();
            }
        };

        h.author.setOnClickListener(openSeller);
        h.author.setClickable(true);

        h.avatarContainer.setOnClickListener(openSeller);
        h.avatarContainer.setClickable(true);

        h.itemView.setOnClickListener(v -> {
            if (pending) Toast.makeText(context,
                    "La publicación todavía está pendiente", Toast.LENGTH_SHORT).show();
            else openPost(p.id);
        });
        h.comments.setOnClickListener(v -> {
            if (!pending) openPost(p.id);
        });

        bindReactions(h, p);

        h.like.setEnabled(!busy.contains(p.id) && !pending);
        h.save.setEnabled(!busy.contains(p.id) && !pending);

        h.like.setOnClickListener(
                v -> toggle(p.id, true)
        );

        h.save.setOnClickListener(
                v -> toggle(p.id, false)
        );

        h.share.setOnClickListener(v -> {

            Intent intent = new Intent(
                    Intent.ACTION_SEND
            );

            intent.setType("text/plain");

            intent.putExtra(
                    Intent.EXTRA_TEXT,
                    p.title + "\n"
                            + String.format(
                            Locale.US,
                            "$%,.2f",
                            p.price
                    )
                            + "\nKchada · " + p.id
            );

            context.startActivity(
                    Intent.createChooser(
                            intent,
                            "Compartir publicación"
                    )
            );
        });

        h.menu.setVisibility(pending ? View.GONE : View.VISIBLE);
        h.menu.setOnClickListener(v -> {
            if (!pending) showMenu(v, p);
        });
    }

    private void loadSeller(String id) {

        sellerPending.add(id);

        MarketplaceClient.api(context)
                .profile(id)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {

                        sellerPending.remove(id);

                        if (response.isSuccessful()
                                && response.body() != null) {

                            sellers.put(id, response.body());

                            for (int i = 0; i < items.size(); i++) {

                                if (id.equals(items.get(i).ownerId)) {
                                    notifyItemChanged(i);
                                }
                            }
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable t
                    ) {
                        sellerPending.remove(id);
                    }
                });
    }

    private void bindReactions(
            Holder h,
            PostItem p
    ) {

        OfflineReactionStore reactionStore = new OfflineReactionStore(context);
        boolean isLiked = reactionStore.get(p.id, true,
                Boolean.TRUE.equals(liked.get(p.id)));
        boolean isSaved = reactionStore.get(p.id, false,
                Boolean.TRUE.equals(saved.get(p.id)));

        h.like.setText(
                String.valueOf(
                        likeCounts.getOrDefault(p.id, p.likes)
                )
        );

        h.comments.setText(
                String.valueOf(p.comments)
        );

        h.save.setText(
                String.valueOf(
                        saveCounts.getOrDefault(p.id, p.saves)
                )
        );

        tintCompound(h.like,
                isLiked ? R.drawable.ic_feed_like_filled : R.drawable.ic_feed_like,
                isLiked ? R.color.k_reaction_active : R.color.k_icon_stroke);
        tintCompound(h.save, R.drawable.ic_feed_save,
                isSaved ? R.color.k_reaction_active : R.color.k_icon_stroke);
        tintCompound(h.comments, R.drawable.ic_feed_comment, R.color.k_icon_stroke);
        tintCompound(h.share, R.drawable.ic_feed_share, R.color.k_icon_stroke);
        h.like.setTextColor(ContextCompat.getColor(context,
                isLiked ? R.color.k_reaction_active : R.color.k_secondary));
        h.save.setTextColor(ContextCompat.getColor(context,
                isSaved ? R.color.k_reaction_active : R.color.k_secondary));

        if (!interactionLoaded.contains(p.id)
                && !interactionPending.contains(p.id)
                && !busy.contains(p.id)) {

            loadInteraction(p.id);
        }
    }

    private void tintCompound(TextView view, int iconRes, int colorRes) {
        Drawable drawable = ContextCompat.getDrawable(context, iconRes);
        if (drawable == null) return;
        drawable = DrawableCompat.wrap(drawable.mutate());
        DrawableCompat.setTint(drawable, ContextCompat.getColor(context, colorRes));
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(drawable, null, null, null);
    }

    private void loadInteraction(String id) {

        interactionPending.add(id);

        MarketplaceClient.api(context)
                .myInteraction(id)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {

                        interactionPending.remove(id);

                        if (response.isSuccessful()
                                && response.body() != null) {

                            JsonObject value = response.body();

                            OfflineReactionStore store = new OfflineReactionStore(context);
                            store.fromServer(id, true, bool(value, "liked"));
                            store.fromServer(id, false, bool(value, "saved"));
                            liked.put(id, store.get(id, true, bool(value, "liked")));
                            saved.put(id, store.get(id, false, bool(value, "saved")));

                            interactionLoaded.add(id);

                            changed(id);
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable t
                    ) {
                        interactionPending.remove(id);
                    }
                });
    }

    private boolean bool(
            JsonObject value,
            String field
    ) {

        try {
            return value.has(field)
                    && !value.get(field).isJsonNull()
                    && value.get(field).getAsBoolean();

        } catch (Exception ex) {
            return false;
        }
    }

    private void toggle(String id, boolean like) {
        PostItem post = find(id);
        if (post == null || busy.contains(id) || "PENDING".equalsIgnoreCase(post.status)
                || "FAILED".equalsIgnoreCase(post.status)) return;
        OfflineReactionStore store = new OfflineReactionStore(context);
        boolean previous = store.get(id, like,
                Boolean.TRUE.equals((like ? liked : saved).get(id)));
        boolean next = store.toggle(id, like, previous);
        (like ? liked : saved).put(id, next);
        Map<String, Long> counts = like ? likeCounts : saveCounts;
        long oldCount = counts.getOrDefault(id, like ? post.likes : post.saves);
        counts.put(id, Math.max(0L, oldCount + (next ? 1L : -1L)));
        interactionLoaded.add(id);
        changed(id);
    }

    private void openPost(String id) {

        Intent intent = new Intent(
                context,
                PostDetailActivity.class
        );

        intent.putExtra(
                PostDetailActivity.EXTRA_POST_ID,
                id
        );

        context.startActivity(intent);
    }

    private void showMenu(
            View anchor,
            PostItem p
    ) {

        PopupMenu menu = new PopupMenu(
                context,
                anchor
        );

        boolean owner =
                !currentUserId.isBlank()
                        && currentUserId.equals(p.ownerId);

        if (owner) {

            menu.getMenu().add(
                    0,
                    4,
                    0,
                    "Editar publicación"
            );

            boolean isSold = (
                    "SOLD".equalsIgnoreCase(p.status)
                            || sold.contains(p.id)
            ) && !available.contains(p.id);

            menu.getMenu().add(
                    0,
                    1,
                    1,
                    isSold
                            ? "Volver a marcar disponible"
                            : "Marcar como vendido"
            );

            menu.getMenu().add(
                    0,
                    2,
                    2,
                    "Eliminar publicación"
            );

        } else {

            menu.getMenu().add(
                    0,
                    3,
                    0,
                    "Copiar información"
            );
        }

        menu.setOnMenuItemClickListener(item -> {

            if (item.getItemId() == 4) {

                PostEditorActivity.open(
                        context,
                        p.id
                );

                return true;
            }

            if (item.getItemId() == 1) {

                boolean isSold = (
                        "SOLD".equalsIgnoreCase(p.status)
                                || sold.contains(p.id)
                ) && !available.contains(p.id);

                new AlertDialog.Builder(context)
                        .setTitle(
                                isSold
                                        ? "Volver a disponible"
                                        : "Marcar como vendido"
                        )
                        .setMessage(
                                isSold
                                        ? "¿Volver a poner el producto a la venta?"
                                        : "¿Confirmas que vendiste este producto?"
                        )
                        .setNegativeButton(
                                "Cancelar",
                                null
                        )
                        .setPositiveButton(
                                "Confirmar",
                                (d, w) -> updateAvailability(
                                        p.id,
                                        isSold
                                )
                        )
                        .show();

                return true;
            }

            if (item.getItemId() == 2) {

                new AlertDialog.Builder(context)
                        .setTitle("Eliminar publicación")
                        .setMessage(
                                "¿Eliminar esta publicación?"
                        )
                        .setNegativeButton(
                                "Cancelar",
                                null
                        )
                        .setPositiveButton(
                                "Eliminar",
                                (d, w) -> deletePost(p.id)
                        )
                        .show();

                return true;
            }

            if (item.getItemId() == 3) {

                ClipboardManager clipboard =
                        (ClipboardManager) context.getSystemService(
                                Context.CLIPBOARD_SERVICE
                        );

                if (clipboard != null) {

                    clipboard.setPrimaryClip(
                            ClipData.newPlainText(
                                    "Publicación Kchada",
                                    p.title + "\n"
                                            + p.description + "\n"
                                            + p.price
                            )
                    );
                }

                return true;
            }

            return false;
        });

        menu.show();
    }

    private void updateAvailability(
            String id,
            boolean availableNow
    ) {

        JsonObject body = new JsonObject();

        body.addProperty(
                "available",
                availableNow
        );

        MarketplaceClient.api(context)
                .setPublicationAvailability(id, body)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {

                        if (response.isSuccessful()) {

                            if (availableNow) {

                                available.add(id);
                                sold.remove(id);

                            } else {

                                sold.add(id);
                                available.remove(id);
                            }

                            refreshPost(id);

                        } else {

                            Toast.makeText(
                                    context,
                                    FriendlyError.fromResponse(response),
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable t
                    ) {

                        Toast.makeText(
                                context,
                                FriendlyError.fromThrowable(t),
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }

    private void deletePost(String id) {

        MarketplaceClient.api(context)
                .deleteMyPost(id)
                .enqueue(new Callback<Void>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<Void> call,
                            @NonNull Response<Void> response
                    ) {

                        if (response.isSuccessful()) {

                            deleted.add(id);
                            new OfflineSnapshotStore(context).markDeleted(id);
                            new OfflineReactionStore(context).forget(id);

                            for (int i = 0; i < items.size(); i++) {

                                if (id.equals(items.get(i).id)) {

                                    items.remove(i);
                                    notifyItemRemoved(i);

                                    break;
                                }
                            }

                        } else {

                            Toast.makeText(
                                    context,
                                    FriendlyError.fromResponse(response),
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<Void> call,
                            @NonNull Throwable t
                    ) {

                        Toast.makeText(
                                context,
                                FriendlyError.fromThrowable(t),
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }

    private void refreshPost(String id) {

        MarketplaceClient.api(context)
                .post(id)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {

                        if (!response.isSuccessful()
                                || response.body() == null) {
                            return;
                        }

                        PostItem fresh = new PostItem(
                                response.body()
                        );

                        for (int i = 0; i < items.size(); i++) {

                            if (id.equals(items.get(i).id)) {

                                items.set(i, fresh);

                                likeCounts.remove(id);
                                saveCounts.remove(id);

                                notifyItemChanged(i);
                                break;
                            }
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable t
                    ) {
                    }
                });
    }

    private PostItem find(String id) {

        for (PostItem p : items) {
            if (id.equals(p.id)) {
                return p;
            }
        }

        return null;
    }

    private void changed(String id) {

        for (int i = 0; i < items.size(); i++) {

            if (id.equals(items.get(i).id)) {

                notifyItemChanged(i);
                return;
            }
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder
            extends RecyclerView.ViewHolder {

        final TextView title;
        final TextView description;
        final TextView price;
        final TextView meta;
        final TextView sold;
        final TextView like;
        final TextView comments;
        final TextView save;
        final TextView share;
        final TextView author;
        final TextView initial;
        final TextView menu;

        final ImageView image;
        final ImageView avatar;

        final TextView imageCounter;
        final TextView imageDots;

        final View avatarContainer;

        Holder(View root) {

            super(root);

            title = root.findViewById(R.id.postTitle);
            description = root.findViewById(R.id.postDescription);
            price = root.findViewById(R.id.postPrice);
            meta = root.findViewById(R.id.postMeta);
            sold = root.findViewById(R.id.postSold);
            like = root.findViewById(R.id.actionLike);
            comments = root.findViewById(R.id.actionComments);
            save = root.findViewById(R.id.actionSave);
            share = root.findViewById(R.id.actionShare);
            author = root.findViewById(R.id.postAuthorName);
            initial = root.findViewById(R.id.postAvatarInitial);
            menu = root.findViewById(R.id.postMenu);
            image = root.findViewById(R.id.postImage);
            imageCounter = root.findViewById(R.id.postImageCounter);
            imageDots = root.findViewById(R.id.postImageDots);
            avatar = root.findViewById(R.id.postAvatarImage);

            avatarContainer = root.findViewById(
                    R.id.postAvatarContainer
            );
        }
    }
}