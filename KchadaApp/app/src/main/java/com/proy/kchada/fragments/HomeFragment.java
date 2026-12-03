package com.proy.kchada.fragments;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.proy.kchada.R;
import com.proy.kchada.marketplace.FriendlyError;
import com.proy.kchada.marketplace.MarketplaceClient;
import com.proy.kchada.marketplace.PostAdapter;
import com.proy.kchada.marketplace.PostItem;
import com.proy.kchada.offline.OfflineSnapshotStore;
import com.proy.kchada.offline.PendingPostStore;
import com.proy.kchada.offline.OfflineReactionStore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HomeFragment extends Fragment {


    private boolean visible = false;
    private boolean loading;
    private final com.proy.kchada.offline.OfflineEvents.Listener offlineListener = path -> {
        if (visible && ready() && (path.equals("network-connected")
                || path.equals("posts-synced") || path.startsWith("/api/posts/"))) {
            restoreHome();
            if (!loading) refresh();
        }
    };
    private static final int PAGE_SIZE = 50;
    private static final long REFRESH_MS = 15000L;

    private PostAdapter adapter;
    private TextView status;
    private Button loadMore;
    private Button allButton;
    private Button savedButton;
    private boolean savedMode;
    private int requestVersion;
    private String nextCursor;
    private Call<JsonArray> currentCall;
    private JsonArray published = new JsonArray();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refreshTask = new Runnable() {
        @Override public void run() {
            if (!visible || !ready()) return;
            PendingPostStore pending = new PendingPostStore(requireContext());
            if (!pending.records().isEmpty()) pending.schedule();
            if (!loading) refresh();
            handler.postDelayed(this, REFRESH_MS);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup parent, @Nullable Bundle state) {
        View root = inflater.inflate(R.layout.fragment_kchada_home, parent, false);
        RecyclerView list = root.findViewById(R.id.homePosts);
        status = root.findViewById(R.id.homeStatus);
        loadMore = root.findViewById(R.id.homeLoadMore);
        allButton = root.findViewById(R.id.homeAll);
        savedButton = root.findViewById(R.id.homeSaved);
        adapter = new PostAdapter(requireContext());
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        loadMore.setVisibility(View.GONE);
        loadMore.setOnClickListener(v -> refresh());
        allButton.setOnClickListener(v -> switchTab(false));
        savedButton.setOnClickListener(v -> switchTab(true));
        updateTabs();
        restoreHome();
        return root;
    }

    private boolean ready() {
        return isAdded() && getView() != null && adapter != null;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!ready()) return;
        visible = true;
        com.proy.kchada.offline.OfflineEvents.register(offlineListener);
        restoreHome();
        refresh();
        handler.removeCallbacks(refreshTask);
        handler.postDelayed(refreshTask, REFRESH_MS);
        PendingPostStore pending = new PendingPostStore(requireContext());
        if (!pending.records().isEmpty()) pending.schedule();
    }

    @Override
    public void onPause() {
        visible = false;
        com.proy.kchada.offline.OfflineEvents.unregister(offlineListener);
        handler.removeCallbacks(refreshTask);
        super.onPause();
    }

    private void switchTab(boolean saved) {
        if (savedMode == saved) return;
        savedMode = saved;
        updateTabs();
        if (!savedMode) restoreHome();
        refresh();
    }

    private void updateTabs() {
        if (allButton == null) return;
        allButton.setAlpha(savedMode ? .55f : 1f);
        savedButton.setAlpha(savedMode ? 1f : .55f);
    }

    private void restoreHome() {
        if (!ready() || savedMode) return;
        OfflineSnapshotStore store = new OfflineSnapshotStore(requireContext());
        JsonArray saved = store.home();
        published = new JsonArray();
        for (JsonElement element : saved) {
            if (element.isJsonObject()) published.add(element.deepCopy());
        }
        render();
    }

    private void render() {
        if (!ready()) return;
        OfflineSnapshotStore cache = new OfflineSnapshotStore(requireContext());
        Map<String, PostItem> combined = new LinkedHashMap<>();
        if (!savedMode) {
            for (JsonObject item : new PendingPostStore(requireContext()).pendingPosts()) {
                PostItem post = new PostItem(item);
                if (!post.id.isBlank()) combined.put(post.id, post);
            }
        }
        OfflineReactionStore reactions = new OfflineReactionStore(requireContext());
        for (JsonElement element : published) {
            if (!element.isJsonObject()) continue;
            PostItem post = new PostItem(element.getAsJsonObject());
            if (post.id.isBlank() || cache.isDeleted(post.id)
                    || "DELETED".equalsIgnoreCase(post.status)) continue;
            if (savedMode && reactions.hasPending(post.id, false)
                    && !reactions.get(post.id, false, false)) continue;
            combined.putIfAbsent(post.id, post);
        }
        if (savedMode) {
            for (JsonElement element : cache.home()) {
                if (!element.isJsonObject()) continue;
                PostItem post = new PostItem(element.getAsJsonObject());
                if (post.id.isBlank() || cache.isDeleted(post.id)) continue;
                if (reactions.hasPending(post.id, false) && reactions.get(post.id, false, false)) {
                    combined.putIfAbsent(post.id, post);
                }
            }
        }
        adapter.replace(new ArrayList<>(combined.values()));
        if (!loading) {
            status.setText(combined.isEmpty()
                    ? (savedMode ? "Todavía no tienes publicaciones guardadas."
                    : "Aún no hay publicaciones disponibles.") : "");
        }
    }

    private void refresh() {
        if (!ready()) return;
        requestVersion++;
        if (currentCall != null) currentCall.cancel();
        currentCall = null;
        loading = true;
        nextCursor = null;
        loadMore.setVisibility(View.GONE);
        if (adapter.getItemCount() == 0) status.setText("Cargando publicaciones...");
        int version = requestVersion;
        if (savedMode) loadSaved(version);
        else loadPage(version, true, 0);
    }

    private void loadSaved(int version) {
        currentCall = MarketplaceClient.api(requireContext()).saved();
        currentCall.enqueue(new Callback<JsonArray>() {
            @Override public void onResponse(@NonNull Call<JsonArray> call,
                                             @NonNull Response<JsonArray> response) {
                if (!ready() || call.isCanceled() || version != requestVersion) return;
                loading = false;
                if (response.isSuccessful() && response.body() != null) {
                    published = new JsonArray();
                    for (JsonElement element : response.body()) published.add(element.deepCopy());
                    render();
                } else status.setText(FriendlyError.fromResponse(response));
            }
            @Override public void onFailure(@NonNull Call<JsonArray> call,
                                            @NonNull Throwable error) {
                if (!ready() || call.isCanceled() || version != requestVersion) return;
                loading = false;
                status.setText(FriendlyError.fromThrowable(error));
            }
        });
    }

    private void loadPage(int version, boolean first, int pages) {
        if (!ready() || version != requestVersion) return;
        currentCall = MarketplaceClient.api(requireContext()).posts(PAGE_SIZE, nextCursor);
        currentCall.enqueue(new Callback<JsonArray>() {
            @Override public void onResponse(@NonNull Call<JsonArray> call,
                                             @NonNull Response<JsonArray> response) {
                if (!ready() || call.isCanceled() || version != requestVersion) return;
                if (!response.isSuccessful() || response.body() == null) {
                    loadFailed(FriendlyError.fromResponse(response));
                    return;
                }
                if ("true".equalsIgnoreCase(response.headers().get("X-Kchada-Offline"))) {
                    loading = false;
                    restoreHome();
                    status.setText("Sin conexión: mostrando las últimas publicaciones guardadas.");
                    return;
                }
                JsonArray page = response.body();
                if (first) published = new JsonArray();
                String last = null;
                for (JsonElement element : page) {
                    if (!element.isJsonObject()) continue;
                    JsonObject post = element.getAsJsonObject();
                    String id = PostItem.text(post, "id");
                    if (id.isBlank()) continue;
                    boolean seen = false;
                    for (JsonElement existing : published) {
                        if (existing.isJsonObject() && id.equals(
                                PostItem.text(existing.getAsJsonObject(), "id"))) {
                            seen = true;
                            break;
                        }
                    }
                    if (!seen) published.add(post.deepCopy());
                    last = id;
                }
                render();
                if (page.size() == PAGE_SIZE && last != null
                        && !last.equals(nextCursor) && pages < 100) {
                    nextCursor = last;
                    loadPage(version, false, pages + 1);
                } else {
                    loading = false;
                    new OfflineSnapshotStore(requireContext()).rememberHome(published);
                    render();
                    loadMore.setVisibility(View.GONE);
                }
            }
            @Override public void onFailure(@NonNull Call<JsonArray> call,
                                            @NonNull Throwable error) {
                if (!ready() || call.isCanceled() || version != requestVersion) return;
                loadFailed(FriendlyError.fromThrowable(error));
            }
        });
    }

    private void loadFailed(String message) {
        loading = false;
        if (published.size() == 0 && !savedMode) restoreHome();
        status.setText(adapter.getItemCount() > 0
                ? "Sin conexión o sin servicio: se muestran los datos guardados."
                : message);
        loadMore.setVisibility(View.GONE);
    }

    @Override public void onDestroyView() {
        visible = false;
        handler.removeCallbacks(refreshTask);
        requestVersion++;
        if (currentCall != null) currentCall.cancel();
        currentCall = null;
        adapter = null;
        status = null;
        loadMore = null;
        allButton = null;
        savedButton = null;
        super.onDestroyView();
    }
}
