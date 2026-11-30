
package com.proy.kchada.chat;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.ImageView;
import com.bumptech.glide.Glide;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.proy.kchada.R;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ChatAdapter
        extends RecyclerView.Adapter<ChatAdapter.ChatHolder> {

    public interface OnChatClickListener {
        void onChatClick(ChatItem chat);
    }

    private final List<ChatItem> allChats = new ArrayList<>();
    private final List<ChatItem> visibleChats = new ArrayList<>();
    private final Map<String, String> partnerNames = new HashMap<>();
    private final Map<String, String> postTitles = new HashMap<>();
    private final Map<String, String> partnerPhotos = new HashMap<>();
    private final Map<String, String> pendingPreviews = new HashMap<>();

    public void setPendingPreviews(Map<String, String> values) {
        pendingPreviews.clear();
        pendingPreviews.putAll(values);
        notifyDataSetChanged();
    }

    private final OnChatClickListener listener;

    private String currentQuery = "";

    public ChatAdapter(OnChatClickListener listener) {
        this.listener = listener;
    }

    public void setChats(List<ChatItem> chats) {

        allChats.clear();
        allChats.addAll(chats);

        applyFilter(currentQuery);
    }

    public void setPartnerName(String userId, String name) {
        partnerNames.put(userId, name);
        applyFilter(currentQuery);
    }

    public void setPartnerPhoto(String userId, String photoUrl) {
        partnerPhotos.put(userId, photoUrl == null ? "" : photoUrl);
        notifyDataSetChanged();
    }

    public void setPostTitle(String postId, String title) {
        postTitles.put(postId, title);
        applyFilter(currentQuery);
    }

    public void applyFilter(String query) {

        currentQuery = query == null
                ? ""
                : query.trim().toLowerCase(Locale.ROOT);

        visibleChats.clear();

        for (ChatItem item : allChats) {

            String name = getPartnerName(item);
            String product = getPostTitle(item);

            String searchText = (
                    name + " " + product + " " + item.lastMessage
                            + " " + pendingPreviews.getOrDefault(item.id, "")
            ).toLowerCase(Locale.ROOT);

            if (currentQuery.isEmpty()
                    || searchText.contains(currentQuery)) {

                visibleChats.add(item);
            }
        }

        notifyDataSetChanged();
    }

    private String getPartnerName(ChatItem item) {

        String name = partnerNames.get(item.partnerId);

        return name != null && !name.isBlank()
                ? name
                : "Conversación";
    }

    private String getPostTitle(ChatItem item) {

        String title = postTitles.get(item.postId);

        return title != null && !title.isBlank()
                ? title
                : "Consulta sobre una publicación";
    }

    @NonNull
    @Override
    public ChatHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_chat, parent, false);

        return new ChatHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ChatHolder holder,
            int position
    ) {

        ChatItem item = visibleChats.get(position);

        String name = getPartnerName(item);

        holder.name.setText(name);
        holder.product.setText(getPostTitle(item));

        String pending = pendingPreviews.get(item.id);
        holder.lastMessage.setText(
                pending != null ? pending
                        : item.lastMessage.isEmpty() ? "Inicia la conversación" : item.lastMessage
        );

        holder.avatar.setText(
                name.equals("Conversación")
                        ? "K"
                        : name.substring(0, 1)
                        .toUpperCase(Locale.ROOT)
        );

        String photo = partnerPhotos.get(item.partnerId);
        Glide.with(holder.avatarPhoto).clear(holder.avatarPhoto);
        if (photo != null && photo.startsWith("https://")) {
            holder.avatarPhoto.setVisibility(View.VISIBLE);
            holder.avatar.setVisibility(View.INVISIBLE);
            Glide.with(holder.avatarPhoto).load(photo).circleCrop()
                    .into(holder.avatarPhoto);
        } else {
            holder.avatarPhoto.setVisibility(View.GONE);
            holder.avatar.setVisibility(View.VISIBLE);
        }

        if (item.unreadCount > 0) {

            holder.unread.setVisibility(View.VISIBLE);

            holder.unread.setText(
                    item.unreadCount > 99
                            ? "99+"
                            : String.valueOf(item.unreadCount)
            );

        } else {

            holder.unread.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v ->
                listener.onChatClick(item)
        );
    }

    @Override
    public int getItemCount() {
        return visibleChats.size();
    }

    static class ChatHolder extends RecyclerView.ViewHolder {

        final TextView avatar;
        final ImageView avatarPhoto;
        final TextView name;
        final TextView product;
        final TextView lastMessage;
        final TextView unread;

        ChatHolder(@NonNull View itemView) {

            super(itemView);

            avatar = itemView.findViewById(R.id.chatAvatar);
            avatarPhoto = itemView.findViewById(R.id.chatAvatarPhoto);
            name = itemView.findViewById(R.id.chatName);
            product = itemView.findViewById(R.id.chatProduct);
            lastMessage = itemView.findViewById(R.id.chatLastMessage);
            unread = itemView.findViewById(R.id.chatUnread);
        }
    }
}
