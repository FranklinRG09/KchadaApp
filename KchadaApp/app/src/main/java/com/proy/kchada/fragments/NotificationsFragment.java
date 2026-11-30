package com.proy.kchada.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.proy.kchada.R;
import com.proy.kchada.activities.ChatActivity;
import com.proy.kchada.activities.PostDetailActivity;
import com.proy.kchada.marketplace.FriendlyError;
import com.proy.kchada.marketplace.MarketplaceClient;
import com.proy.kchada.notifications.NotificationAdapter;
import com.proy.kchada.notifications.NotificationItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class NotificationsFragment extends Fragment {

    private static final long REFRESH_INTERVAL = 15000L;

    private RecyclerView notificationsList;
    private ProgressBar notificationsProgress;

    private TextView notificationsState;
    private TextView notificationsSubtitle;

    private Button notificationsAll;
    private Button notificationsUnread;
    private Button notificationsReadAll;

    private NotificationAdapter adapter;

    private Call<JsonArray> listCall;
    private Call<JsonObject> countCall;

    private final List<Call<Void>> mutationCalls =
            new ArrayList<>();

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private boolean screenVisible = false;
    private boolean loading = false;
    private boolean modifying = false;
    private boolean hasLoadedOnce = false;

    private String lastSnapshot = null;

    private final Runnable refreshTask = new Runnable() {
        @Override
        public void run() {

            if (!screenVisible || !viewReady()) {
                return;
            }

            if (!loading && !modifying) {
                loadNotifications(false);
            }

            handler.postDelayed(
                    this,
                    REFRESH_INTERVAL
            );
        }
    };

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {

        View root = inflater.inflate(
                R.layout.fragment_notifications,
                container,
                false
        );

        bindViews(root);
        configureList();
        configureActions();

        return root;
    }

    private void bindViews(View root) {

        notificationsList = root.findViewById(
                R.id.notificationsList
        );

        notificationsProgress = root.findViewById(
                R.id.notificationsProgress
        );

        notificationsState = root.findViewById(
                R.id.notificationsState
        );

        notificationsAll = root.findViewById(
                R.id.notificationsAll
        );

        notificationsUnread = root.findViewById(
                R.id.notificationsUnread
        );

        notificationsReadAll = root.findViewById(
                R.id.notificationsReadAll
        );
    }

    private void configureList() {

        adapter = new NotificationAdapter(
                new NotificationAdapter.Listener() {

                    @Override
                    public void onOpen(NotificationItem item) {
                        openNotification(item);
                    }

                    @Override
                    public void onRead(NotificationItem item) {
                        markRead(item, false);
                    }

                    @Override
                    public void onDelete(NotificationItem item) {
                        confirmDelete(item);
                    }
                }
        );

        notificationsList.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );

        notificationsList.setAdapter(adapter);
    }

    private void configureActions() {

        notificationsAll.setOnClickListener(v -> {

            adapter.setUnreadOnly(false);
            updateFilters();
            updateEmptyState();
        });

        notificationsUnread.setOnClickListener(v -> {

            adapter.setUnreadOnly(true);
            updateFilters();
            updateEmptyState();
        });

        notificationsReadAll.setOnClickListener(
                v -> markAllRead()
        );

        updateFilters();
        updateButtons();
    }

    @Override
    public void onResume() {

        super.onResume();

        screenVisible = true;

        handler.removeCallbacks(refreshTask);

        loadNotifications(!hasLoadedOnce);

        handler.postDelayed(
                refreshTask,
                REFRESH_INTERVAL
        );
    }

    @Override
    public void onPause() {

        screenVisible = false;

        handler.removeCallbacks(refreshTask);

        cancelListRequests();

        loading = false;

        super.onPause();
    }

    private void loadNotifications(boolean showLoading) {

        if (!screenVisible || !viewReady() || modifying) {
            return;
        }

        if (loading) {
            return;
        }

        loading = true;

        updateButtons();

        if (showLoading && !hasLoadedOnce) {

            notificationsProgress.setVisibility(
                    View.VISIBLE
            );

            hideState();
        }

        listCall = MarketplaceClient.api(
                requireContext()
        ).notifications();

        listCall.enqueue(new Callback<JsonArray>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonArray> call,
                    @NonNull Response<JsonArray> response
            ) {

                if (!validListResponse(call)) {
                    return;
                }

                finishLoading();

                if (!response.isSuccessful()
                        || response.body() == null) {

                    if (!hasLoadedOnce) {

                        showState(
                                !response.isSuccessful()
                                        ? FriendlyError.fromResponse(response)
                                        : "No pudimos cargar tus notificaciones."
                        );
                    }

                    return;
                }

                JsonArray data = response.body();

                List<NotificationItem> items =
                        new ArrayList<>();

                for (JsonElement element : data) {

                    if (!element.isJsonObject()) {
                        continue;
                    }

                    NotificationItem item =
                            new NotificationItem(
                                    element.getAsJsonObject()
                            );

                    if (!item.id.isBlank()) {
                        items.add(item);
                    }
                }

                String newSnapshot = data.toString();

                boolean changed =
                        lastSnapshot == null
                                || !lastSnapshot.equals(
                                newSnapshot
                        );

                if (changed) {

                    lastSnapshot = newSnapshot;

                    adapter.setItems(items);
                }

                hasLoadedOnce = true;

                updateSubtitle(
                        adapter.getUnreadCount()
                );

                updateEmptyState();
                updateButtons();

                loadUnreadCount();
            }

            @Override
            public void onFailure(
                    @NonNull Call<JsonArray> call,
                    @NonNull Throwable error
            ) {

                if (!validListResponse(call)) {
                    return;
                }

                finishLoading();

                if (!hasLoadedOnce) {

                    showState(
                            FriendlyError.fromThrowable(error)
                    );
                }
            }
        });
    }

    private boolean validListResponse(
            Call<JsonArray> call
    ) {

        return screenVisible
                && viewReady()
                && !call.isCanceled()
                && call == listCall;
    }

    private void loadUnreadCount() {

        if (!screenVisible || !viewReady()) {
            return;
        }

        if (countCall != null) {
            countCall.cancel();
        }

        countCall = MarketplaceClient.api(
                requireContext()
        ).unreadNotificationCount();

        countCall.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonObject> call,
                    @NonNull Response<JsonObject> response
            ) {

                if (!screenVisible
                        || !viewReady()
                        || call.isCanceled()
                        || call != countCall
                        || !response.isSuccessful()
                        || response.body() == null) {
                    return;
                }

                JsonObject data = response.body();

                Integer count = null;

                try {

                    if (data.has("count")
                            && !data.get("count").isJsonNull()) {

                        count = data.get("count").getAsInt();

                    } else if (data.has("unreadCount")
                            && !data.get("unreadCount").isJsonNull()) {

                        count = data.get("unreadCount").getAsInt();
                    }

                } catch (Exception ignored) {

                    count = null;
                }

                if (count != null) {

                    updateSubtitle(
                            Math.max(0, count)
                    );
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

    private void openNotification(NotificationItem item) {

        if (modifying) {
            return;
        }

        if (item.read) {

            navigateToContent(item);

        } else {

            markRead(item, true);
        }
    }

    private void markRead(
            NotificationItem item,
            boolean openAfter
    ) {

        if (modifying || !viewReady()) {
            return;
        }

        modifying = true;

        cancelListRequests();

        loading = false;

        notificationsProgress.setVisibility(
                View.GONE
        );

        updateButtons();

        Call<Void> call = MarketplaceClient.api(
                requireContext()
        ).markNotificationRead(item.id);

        mutationCalls.add(call);

        call.enqueue(new Callback<Void>() {

            @Override
            public void onResponse(
                    @NonNull Call<Void> request,
                    @NonNull Response<Void> response
            ) {

                mutationCalls.remove(request);

                if (!viewReady() || request.isCanceled()) {
                    return;
                }

                modifying = false;

                if (!response.isSuccessful()) {

                    showState(
                            FriendlyError.fromResponse(response)
                    );

                    updateButtons();
                    return;
                }

                adapter.markRead(item.id);

                lastSnapshot = null;

                updateSubtitle(
                        adapter.getUnreadCount()
                );

                updateEmptyState();
                updateButtons();

                if (openAfter) {

                    navigateToContent(item);

                } else if (screenVisible) {

                    loadNotifications(false);
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<Void> request,
                    @NonNull Throwable error
            ) {

                mutationCalls.remove(request);

                if (!viewReady() || request.isCanceled()) {
                    return;
                }

                modifying = false;

                updateButtons();

                showState(
                        "No pudimos confirmar el cambio. "
                                + "La bandeja se actualizará automáticamente."
                );
            }
        });
    }

    private void markAllRead() {

        if (!viewReady()
                || loading
                || modifying
                || adapter.getUnreadCount() == 0) {
            return;
        }

        modifying = true;

        cancelListRequests();

        updateButtons();

        Call<Void> call = MarketplaceClient.api(
                requireContext()
        ).markAllNotificationsRead();

        mutationCalls.add(call);

        call.enqueue(new Callback<Void>() {

            @Override
            public void onResponse(
                    @NonNull Call<Void> request,
                    @NonNull Response<Void> response
            ) {

                mutationCalls.remove(request);

                if (!viewReady() || request.isCanceled()) {
                    return;
                }

                modifying = false;

                if (!response.isSuccessful()) {

                    updateButtons();

                    showState(
                            FriendlyError.fromResponse(response)
                    );

                    return;
                }

                adapter.markAllRead();

                lastSnapshot = null;

                updateSubtitle(0);
                updateEmptyState();
                updateButtons();

                if (screenVisible) {
                    loadNotifications(false);
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<Void> request,
                    @NonNull Throwable error
            ) {

                mutationCalls.remove(request);

                if (!viewReady() || request.isCanceled()) {
                    return;
                }

                modifying = false;

                updateButtons();

                showState(
                        "No pudimos confirmar los cambios. "
                                + "La lista se actualizará automáticamente."
                );
            }
        });
    }

    private void confirmDelete(NotificationItem item) {

        if (modifying || !viewReady()) {
            return;
        }

        new AlertDialog.Builder(requireContext())
                .setTitle("Eliminar notificación")
                .setMessage(
                        "¿Quieres eliminar esta notificación "
                                + "de tu bandeja?"
                )
                .setNegativeButton("Cancelar", null)
                .setPositiveButton(
                        "Eliminar",
                        (dialog, which) ->
                                deleteNotification(item)
                )
                .show();
    }

    private void deleteNotification(NotificationItem item) {

        if (modifying || !viewReady()) {
            return;
        }

        modifying = true;

        cancelListRequests();

        loading = false;

        notificationsProgress.setVisibility(
                View.GONE
        );

        updateButtons();

        Call<Void> call = MarketplaceClient.api(
                requireContext()
        ).deleteNotification(item.id);

        mutationCalls.add(call);

        call.enqueue(new Callback<Void>() {

            @Override
            public void onResponse(
                    @NonNull Call<Void> request,
                    @NonNull Response<Void> response
            ) {

                mutationCalls.remove(request);

                if (!viewReady() || request.isCanceled()) {
                    return;
                }

                modifying = false;

                if (!response.isSuccessful()) {

                    updateButtons();

                    showState(
                            FriendlyError.fromResponse(response)
                    );

                    return;
                }

                adapter.remove(item.id);

                lastSnapshot = null;

                updateSubtitle(
                        adapter.getUnreadCount()
                );

                updateEmptyState();
                updateButtons();

                if (screenVisible) {
                    loadNotifications(false);
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<Void> request,
                    @NonNull Throwable error
            ) {

                mutationCalls.remove(request);

                if (!viewReady() || request.isCanceled()) {
                    return;
                }

                modifying = false;

                updateButtons();

                showState(
                        "No pudimos confirmar si se eliminó. "
                                + "La bandeja se actualizará automáticamente."
                );
            }
        });
    }

    private void navigateToContent(NotificationItem item) {

        if (!viewReady()) {
            return;
        }

        if (!item.chatId.isBlank()) {

            Intent intent = new Intent(
                    requireContext(),
                    ChatActivity.class
            );

            intent.putExtra(
                    ChatActivity.EXTRA_CHAT_ID,
                    item.chatId
            );

            startActivity(intent);
            return;
        }

        if (!item.postId.isBlank()) {

            Intent intent = new Intent(
                    requireContext(),
                    PostDetailActivity.class
            );

            intent.putExtra(
                    PostDetailActivity.EXTRA_POST_ID,
                    item.postId
            );

            startActivity(intent);
            return;
        }

        if ("FOLLOW".equalsIgnoreCase(item.type)) {

            showState(
                    "Tienes un nuevo seguidor. "
                            + "Puedes consultar tu perfil "
                            + "desde la sección Perfil."
            );

        } else {

            showState(
                    "Esta notificación no tiene "
                            + "contenido adicional para abrir."
            );
        }
    }

    private void updateSubtitle(int unread) {

        if (notificationsSubtitle == null) {
            return;
        }

        notificationsSubtitle.setText(
                unread == 0
                        ? "Estás al día con tus notificaciones"
                        : String.format(
                        Locale.getDefault(),
                        "%d notificación(es) pendientes",
                        unread
                )
        );
    }

    private void updateFilters() {

        if (!viewReady() || adapter == null) {
            return;
        }

        boolean unread = adapter.isUnreadOnly();

        notificationsAll.setBackgroundResource(
                unread
                        ? R.drawable.bg_post_secondary_button
                        : R.drawable.bg_blue_pill
        );

        notificationsUnread.setBackgroundResource(
                unread
                        ? R.drawable.bg_blue_pill
                        : R.drawable.bg_post_secondary_button
        );

        notificationsAll.setTextColor(
                requireContext().getColor(
                        unread
                                ? R.color.k_blue
                                : R.color.k_white
                )
        );

        notificationsUnread.setTextColor(
                requireContext().getColor(
                        unread
                                ? R.color.k_white
                                : R.color.k_blue
                )
        );
    }

    private void updateButtons() {

        if (notificationsReadAll == null) {
            return;
        }

        notificationsReadAll.setEnabled(
                !loading
                        && !modifying
                        && adapter != null
                        && adapter.getUnreadCount() > 0
        );

        notificationsAll.setEnabled(!modifying);
        notificationsUnread.setEnabled(!modifying);
    }

    private void updateEmptyState() {

        if (!viewReady() || adapter == null) {
            return;
        }

        if (adapter.getVisibleCount() > 0) {

            hideState();
            return;
        }

        if (adapter.isUnreadOnly()) {

            showState(
                    "No tienes notificaciones pendientes. "
                            + "¡Todo está al día!"
            );

        } else {

            showState(
                    "Todavía no tienes notificaciones. "
                            + "Aquí aparecerán las novedades "
                            + "de tus publicaciones y conversaciones."
            );
        }
    }

    private void finishLoading() {

        loading = false;

        if (notificationsProgress != null) {
            notificationsProgress.setVisibility(View.GONE);
        }

        updateButtons();
    }

    private void showState(String message) {

        if (notificationsState == null) {
            return;
        }

        notificationsState.setText(message);
        notificationsState.setVisibility(View.VISIBLE);
    }

    private void hideState() {

        if (notificationsState != null) {
            notificationsState.setVisibility(View.GONE);
        }
    }

    private void cancelListRequests() {

        if (listCall != null) {
            listCall.cancel();
            listCall = null;
        }

        if (countCall != null) {
            countCall.cancel();
            countCall = null;
        }
    }

    private boolean viewReady() {

        return isAdded()
                && getView() != null
                && adapter != null;
    }

    @Override
    public void onDestroyView() {

        screenVisible = false;

        handler.removeCallbacks(refreshTask);

        cancelListRequests();

        for (Call<Void> call : mutationCalls) {
            call.cancel();
        }

        mutationCalls.clear();

        loading = false;
        modifying = false;
        hasLoadedOnce = false;
        lastSnapshot = null;

        if (notificationsList != null) {
            notificationsList.setAdapter(null);
        }

        notificationsList = null;
        notificationsProgress = null;
        notificationsState = null;
        notificationsSubtitle = null;
        notificationsAll = null;
        notificationsUnread = null;
        notificationsReadAll = null;
        adapter = null;

        super.onDestroyView();
    }
}
