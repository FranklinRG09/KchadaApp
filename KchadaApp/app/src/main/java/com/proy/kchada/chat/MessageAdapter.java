
package com.proy.kchada.chat;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.proy.kchada.R;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MessageAdapter
        extends RecyclerView.Adapter<MessageAdapter.MessageHolder> {

    private final List<MessageItem> items = new ArrayList<>();

    private String currentUserId = "";
    public interface RetryListener { void onRetry(MessageItem item); }
    private RetryListener retryListener;
    public void setRetryListener(RetryListener listener) { this.retryListener = listener; }

    public void setCurrentUserId(String userId) {

        currentUserId = userId == null ? "" : userId;
        notifyDataSetChanged();
    }

    public void setMessages(List<MessageItem> messages) {

        items.clear();
        items.addAll(messages);

        items.sort(Comparator.comparingLong(item -> item.sequence));

        notifyDataSetChanged();
    }

    public void prependMessages(List<MessageItem> older) {

        for (MessageItem message : older) {

            boolean exists = false;

            for (MessageItem existing : items) {

                if (existing.id.equals(message.id)) {
                    exists = true;
                    break;
                }
            }

            if (!exists) {
                items.add(message);
            }
        }

        items.sort(Comparator.comparingLong(item -> item.sequence));

        notifyDataSetChanged();
    }

    public long oldestSequence() {

        if (items.isEmpty()) {
            return 0;
        }

        return items.get(0).sequence;
    }

    private String formatTime(String value) {

        if (value == null || value.isEmpty()) {
            return "";
        }

        try {

            Instant instant = Instant.parse(value);

            LocalDateTime dateTime = LocalDateTime.ofInstant(
                    instant,
                    ZoneId.systemDefault()
            );

            return dateTime.format(
                    DateTimeFormatter.ofPattern(
                            "HH:mm",
                            Locale.getDefault()
                    )
            );

        } catch (Exception ignored) {
            return "";
        }
    }

    @NonNull
    @Override
    public MessageHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_chat_message,
                        parent,
                        false
                );

        return new MessageHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull MessageHolder holder,
            int position
    ) {

        MessageItem message = items.get(position);

        boolean mine = !currentUserId.isEmpty()
                && currentUserId.equals(message.senderId);

        holder.received.setVisibility(
                mine ? View.GONE : View.VISIBLE
        );

        holder.sent.setVisibility(
                mine ? View.VISIBLE : View.GONE
        );

        if (mine) {

            holder.sentMessage.setText(message.text);

            String status = message.failed ? " · No enviado · Toca para reintentar"
                    : message.pending ? " · Pendiente"
                    : message.read ? " · Leído" : " · Enviado";
            holder.sentTime.setText(formatTime(message.createdAt) + status);
            holder.sent.setOnClickListener(message.failed && retryListener != null
                    ? view -> retryListener.onRetry(message) : null);

        } else {
            holder.sent.setOnClickListener(null);
            holder.receivedMessage.setText(message.text);

            holder.receivedTime.setText(
                    formatTime(message.createdAt)
            );
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class MessageHolder extends RecyclerView.ViewHolder {

        final LinearLayout received;
        final LinearLayout sent;

        final TextView receivedMessage;
        final TextView receivedTime;
        final TextView sentMessage;
        final TextView sentTime;

        MessageHolder(@NonNull View itemView) {

            super(itemView);

            received = itemView.findViewById(R.id.bubbleReceived);
            sent = itemView.findViewById(R.id.bubbleSent);

            receivedMessage =
                    itemView.findViewById(R.id.txtReceivedMessage);

            receivedTime =
                    itemView.findViewById(R.id.txtReceivedTime);

            sentMessage =
                    itemView.findViewById(R.id.txtSentMessage);

            sentTime =
                    itemView.findViewById(R.id.txtSentTime);
        }
    }
}
