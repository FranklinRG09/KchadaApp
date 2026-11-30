package com.proy.kchada.notifications;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.proy.kchada.R;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class NotificationAdapter
        extends RecyclerView.Adapter<
        NotificationAdapter.NotificationHolder> {

    // Eventos que maneja NotificationsFragment
    public interface Listener {

        void onOpen(NotificationItem item);

        void onRead(NotificationItem item);

        void onDelete(NotificationItem item);
    }

    private final Listener listener;

    private final List<NotificationItem> allItems =
            new ArrayList<>();

    private final List<NotificationItem> visibleItems =
            new ArrayList<>();

    // Cambios confirmados por el servidor
    private final Set<String> locallyRead =
            new HashSet<>();

    private boolean unreadOnly = false;

    private final Gson gson = new Gson();

    public NotificationAdapter(Listener listener) {
        this.listener = listener;
    }

    // =====================================================
    // ACTUALIZAR LISTADO
    // =====================================================

    public void setItems(List<NotificationItem> notifications) {

        allItems.clear();

        if (notifications != null) {
            allItems.addAll(notifications);
        }

        // El estado local confirmado se reinicia
        // al obtener datos actualizados de la API.
        locallyRead.clear();

        refreshVisibleItems();
    }

    public void setUnreadOnly(boolean unreadOnly) {

        this.unreadOnly = unreadOnly;

        refreshVisibleItems();
    }

    public boolean isUnreadOnly() {
        return unreadOnly;
    }

    public int getVisibleCount() {
        return visibleItems.size();
    }

    public int getUnreadCount() {

        int count = 0;

        for (NotificationItem item : allItems) {

            if (!isRead(item)) {
                count++;
            }
        }

        return count;
    }

    private boolean isRead(NotificationItem item) {

        return item.read
                || locallyRead.contains(item.id);
    }

    private void refreshVisibleItems() {

        visibleItems.clear();

        for (NotificationItem item : allItems) {

            if (!unreadOnly || !isRead(item)) {
                visibleItems.add(item);
            }
        }

        notifyDataSetChanged();
    }

    // =====================================================
    // MARCAR COMO LEÍDA
    // =====================================================

    public void markRead(String notificationId) {

        if (notificationId == null
                || notificationId.isEmpty()) {
            return;
        }

        locallyRead.add(notificationId);

        refreshVisibleItems();
    }

    public void markAllRead() {

        for (NotificationItem item : allItems) {
            locallyRead.add(item.id);
        }

        refreshVisibleItems();
    }

    // =====================================================
    // ELIMINAR
    // =====================================================

    public void remove(String notificationId) {

        if (notificationId == null) {
            return;
        }

        for (int i = allItems.size() - 1; i >= 0; i--) {

            if (notificationId.equals(allItems.get(i).id)) {
                allItems.remove(i);
            }
        }

        locallyRead.remove(notificationId);

        refreshVisibleItems();
    }

    // =====================================================
    // CREAR ITEM
    // =====================================================

    @NonNull
    @Override
    public NotificationHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {

        View view = LayoutInflater
                .from(parent.getContext())
                .inflate(
                        R.layout.item_notification,
                        parent,
                        false
                );

        return new NotificationHolder(view);
    }

    // =====================================================
    // MOSTRAR ITEM
    // =====================================================

    @Override
    public void onBindViewHolder(
            @NonNull NotificationHolder holder,
            int position
    ) {

        NotificationItem item = visibleItems.get(position);

        boolean read = isRead(item);

        JsonObject data = gson.toJsonTree(item)
                .getAsJsonObject();

        String title = firstText(
                data,
                "title",
                "notificationTitle"
        );

        String body = firstText(
                data,
                "body",
                "message",
                "description"
        );

        String date = firstText(
                data,
                "createdAt",
                "date",
                "timestamp"
        );

        if (title.isEmpty()) {
            title = "Notificación de Kchada";
        }

        holder.title.setText(title);
        holder.body.setText(body);

        holder.date.setText(formatDate(date));

        // Indicador de no leída
        holder.unreadDot.setVisibility(
                read ? View.GONE : View.VISIBLE
        );

        // Acción de marcar como leída
        holder.readAction.setVisibility(
                read ? View.GONE : View.VISIBLE
        );

        // Icono principal de Iconify
        configureNotificationIcon(
                holder.symbol,
                item.type
        );

        // Estilo de notificaciones leídas
        holder.title.setAlpha(
                read ? 0.82f : 1.0f
        );

        holder.body.setAlpha(
                read ? 0.82f : 1.0f
        );

        holder.date.setAlpha(
                read ? 0.82f : 1.0f
        );

        // Abrir notificación
        holder.itemView.setOnClickListener(v -> {

            if (listener != null) {
                listener.onOpen(item);
            }
        });

        // Marcar como leída
        holder.readAction.setOnClickListener(v -> {

            if (listener != null) {
                listener.onRead(item);
            }
        });

        // Eliminar notificación
        holder.deleteAction.setOnClickListener(v -> {

            if (listener != null) {
                listener.onDelete(item);
            }
        });
    }

    // =====================================================
    // ICONOS DE ICONIFY
    // =====================================================

    private void configureNotificationIcon(
            TextView symbol,
            String type
    ) {

        Context context = symbol.getContext();

        int drawableId = getNotificationIcon(type);

        Drawable icon = ContextCompat.getDrawable(
                context,
                drawableId
        );

        if (icon == null) {
            return;
        }

        // No compartir la instancia de Drawable,
        // para evitar cambios en otros iconos.
        icon = DrawableCompat.wrap(
                icon.mutate()
        );

        // Icono blanco sobre fondo azul
        DrawableCompat.setTint(
                icon,
                ContextCompat.getColor(
                        context,
                        R.color.k_white
                )
        );

        // Eliminar símbolos o emojis anteriores
        symbol.setText("");

        symbol.setCompoundDrawablesRelativeWithIntrinsicBounds(
                0,
                0,
                0,
                0
        );

        symbol.setBackgroundResource(
                R.drawable.bg_blue_pill
        );

        // Centrar el icono dentro del círculo
        symbol.setForeground(icon);
        symbol.setForegroundGravity(Gravity.CENTER);
    }

    private int getNotificationIcon(String type) {

        if (type == null) {
            return R.drawable.ic_feed_comment;
        }

        String normalized = type
                .trim()
                .toUpperCase(Locale.ROOT);

        switch (normalized) {

            // Me gusta
            case "LIKE":
            case "POST_LIKE":
            case "POST_LIKED":
                return R.drawable.ic_feed_like;

            // Comentarios
            case "COMMENT":
            case "POST_COMMENT":
            case "POST_COMMENTED":
                return R.drawable.ic_feed_comment;

            // Mensajes o chat
            case "MESSAGE":
            case "CHAT":
            case "NEW_MESSAGE":
            case "CHAT_MESSAGE":
                return R.drawable.ic_feed_comment;

            // Publicación guardada
            case "SAVE":
            case "SAVED":
            case "POST_SAVE":
                return R.drawable.ic_feed_save;

            // Seguidores
            case "FOLLOW":
            case "NEW_FOLLOWER":
                return R.drawable.ic_notification_check;

            // Publicaciones o compartidos
            case "POST":
            case "SHARE":
                return R.drawable.ic_feed_share;

            default:
                return R.drawable.ic_feed_comment;
        }
    }

    // =====================================================
    // FECHAS
    // =====================================================

    private String formatDate(String value) {

        if (value == null || value.trim().isEmpty()) {
            return "";
        }

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern(
                        "dd MMM · HH:mm",
                        new Locale("es", "SV")
                );

        try {

            Instant instant = Instant.parse(value);

            return formatter.format(
                    instant.atZone(
                            ZoneId.systemDefault()
                    )
            );

        } catch (Exception ignored) {
            // Probar otros formatos
        }

        try {

            OffsetDateTime date =
                    OffsetDateTime.parse(value);

            return formatter.format(
                    date.atZoneSameInstant(
                            ZoneId.systemDefault()
                    )
            );

        } catch (Exception ignored) {
            // Mantener texto original
        }

        return value;
    }

    // =====================================================
    // LECTURA SEGURA DE CAMPOS
    // =====================================================

    private String firstText(
            JsonObject data,
            String... keys
    ) {

        if (data == null) {
            return "";
        }

        for (String key : keys) {

            if (!data.has(key)) {
                continue;
            }

            JsonElement element = data.get(key);

            if (element == null || element.isJsonNull()) {
                continue;
            }

            try {

                String value = element.getAsString();

                if (value != null && !value.trim().isEmpty()) {
                    return value.trim();
                }

            } catch (Exception ignored) {
                // Probar siguiente campo
            }
        }

        return "";
    }

    // =====================================================
    // CANTIDAD DE ELEMENTOS
    // =====================================================

    @Override
    public int getItemCount() {
        return visibleItems.size();
    }

    // =====================================================
    // VIEW HOLDER
    // =====================================================

    static class NotificationHolder
            extends RecyclerView.ViewHolder {

        final TextView symbol;
        final TextView title;
        final TextView body;
        final TextView date;

        final View unreadDot;

        final TextView readAction;
        final TextView deleteAction;

        NotificationHolder(@NonNull View itemView) {

            super(itemView);

            symbol = itemView.findViewById(
                    R.id.notificationSymbol
            );

            title = itemView.findViewById(
                    R.id.notificationTitle
            );

            body = itemView.findViewById(
                    R.id.notificationBody
            );

            date = itemView.findViewById(
                    R.id.notificationDate
            );

            unreadDot = itemView.findViewById(
                    R.id.notificationUnreadDot
            );

            readAction = itemView.findViewById(
                    R.id.notificationReadAction
            );

            deleteAction = itemView.findViewById(
                    R.id.notificationDeleteAction
            );
        }
    }
}