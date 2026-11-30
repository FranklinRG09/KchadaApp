package com.proy.kchada.profile;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.google.gson.JsonObject;
import com.proy.kchada.R;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ProfilePostsAdapter
        extends RecyclerView.Adapter<ProfilePostsAdapter.Holder> {

    public interface Listener {
        void onOpen(String postId);
    }

    private final List<JsonObject> items = new ArrayList<>();
    private final Listener listener;

    public ProfilePostsAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<JsonObject> posts) {
        items.clear();
        if (posts != null) {
            for (JsonObject post : posts) {
                if (post != null && !"DELETED".equalsIgnoreCase(
                        ProfileData.text(post, "status"))) items.add(post);
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_profile_post,
                        parent,
                        false
                );

        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull Holder holder,
            int position
    ) {
        JsonObject post = items.get(position);

        String id = ProfileData.text(post, "id");
        String title = ProfileData.text(post, "title");
        String category = ProfileData.text(post, "category");
        String department = ProfileData.text(post, "department");
        String status = ProfileData.text(post, "status");
        String imageUrl = ProfileData.text(post, "imageUrl");

        holder.title.setText(
                title.isEmpty() ? "Publicación sin título" : title
        );

        String price = formatPrice(post);

        holder.price.setText(price);

        String details = category;

        if (!department.isBlank()) {
            details += category.isBlank()
                    ? department
                    : " · " + department;
        }

        holder.category.setText(details);

        switch (status.toUpperCase(Locale.ROOT)) {
            case "ACTIVE":
                holder.status.setText("Disponible");
                break;
            case "SOLD":
                holder.status.setText("Vendido");
                break;
            case "DELETED":
                holder.status.setText("No disponible");
                break;
            default:
                holder.status.setText(
                        status.isBlank() ? "" : status
                );
        }

        Glide.with(holder.image)
                .load(imageUrl.isBlank() ? null : imageUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .placeholder(android.R.drawable.ic_menu_gallery)
                .error(android.R.drawable.ic_menu_gallery)
                .centerCrop()
                .into(holder.image);

        holder.itemView.setOnClickListener(v -> {
            if (!id.isBlank()) {
                listener.onOpen(id);
            }
        });
    }

    private String formatPrice(JsonObject post) {

        try {
            BigDecimal value;

            if (post.has("price")
                    && !post.get("price").isJsonNull()) {

                value = post.get("price").getAsBigDecimal();

            } else if (post.has("priceCents")
                    && !post.get("priceCents").isJsonNull()) {

                value = post.get("priceCents")
                        .getAsBigDecimal()
                        .movePointLeft(2);

            } else {
                return "Precio no disponible";
            }

            NumberFormat format =
                    NumberFormat.getCurrencyInstance(Locale.US);

            return format.format(value);

        } catch (Exception ignored) {
            return "Precio no disponible";
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {

        final ImageView image;
        final TextView title;
        final TextView price;
        final TextView category;
        final TextView status;

        Holder(@NonNull View itemView) {
            super(itemView);

            image = itemView.findViewById(
                    R.id.profilePostImage
            );

            title = itemView.findViewById(
                    R.id.profilePostTitle
            );

            price = itemView.findViewById(
                    R.id.profilePostPrice
            );

            category = itemView.findViewById(
                    R.id.profilePostCategory
            );

            status = itemView.findViewById(
                    R.id.profilePostStatus
            );
        }
    }
}
