package com.proy.kchada.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ProgressBar;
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
import com.proy.kchada.activities.ChatActivity;
import com.proy.kchada.chat.ChatAdapter;
import com.proy.kchada.chat.ChatClient;
import com.proy.kchada.chat.ChatRealtimeClient;
import com.proy.kchada.offline.NetworkState;
import com.proy.kchada.offline.OfflineEvents;
import com.proy.kchada.chat.ChatItem;
import com.proy.kchada.marketplace.FriendlyError;
import com.proy.kchada.offline.PendingMessageStore;
import com.proy.kchada.chat.MessageItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MessagesFragment extends Fragment {

    private RecyclerView recyclerChats;
    private ProgressBar progressChats;
    private TextView txtChatsState;
    private EditText edtSearchChats;

    private ChatAdapter adapter;

    private Call<JsonArray> chatsCall;

    private final List<Call<JsonObject>> detailCalls =
            new ArrayList<>();

    private final Set<String> requestedProfiles =
            new HashSet<>();

    private final Set<String> requestedPosts =
            new HashSet<>();

    private final Map<String, String> partnerNames =
            new HashMap<>();

    private final Map<String, String> postTitles =
            new HashMap<>();

    private final Map<String, String> partnerPhotos =
            new HashMap<>();

    private boolean screenVisible = false;
    private boolean loading = false;
    private boolean firstLoad = true;
    private int requestVersion = 0;
    private String lastChatsSnapshot = null;
    private ChatRealtimeClient realtime;
    private final OfflineEvents.Listener offlineListener = path -> {
        if (screenVisible && (path.equals("network-connected")
                || path.startsWith("message-synced:") || path.equals("/api/chats"))) loadChats(false);
    };

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {

        View root = inflater.inflate(
                R.layout.fragment_messages,
                container,
                false
        );

        recyclerChats =
                root.findViewById(R.id.recyclerChats);

        progressChats =
                root.findViewById(R.id.progressChats);

        txtChatsState =
                root.findViewById(R.id.txtChatsState);

        edtSearchChats =
                root.findViewById(R.id.edtSearchChats);

        realtime = new ChatRealtimeClient(requireContext(), chatId -> {
            if (screenVisible) loadChats(false);
        });
        adapter = new ChatAdapter(chat -> {

            Intent intent = new Intent(
                    requireContext(),
                    ChatActivity.class
            );

            intent.putExtra("chatId", chat.id);

            startActivity(intent);
        });

        recyclerChats.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );

        recyclerChats.setAdapter(adapter);

        edtSearchChats.addTextChangedListener(
                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(
                            CharSequence s,
                            int start,
                            int count,
                            int after
                    ) {
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence s,
                            int start,
                            int before,
                            int count
                    ) {

                        if (adapter != null) {
                            adapter.applyFilter(s.toString());
                        }
                    }

                    @Override
                    public void afterTextChanged(
                            Editable editable
                    ) {
                    }
                }
        );

        progressChats.setVisibility(View.GONE);
        txtChatsState.setVisibility(View.GONE);

        return root;
    }

    @Override
    public void onResume() {
        super.onResume();

        screenVisible = true;

        loadChats(firstLoad);
        if (realtime != null) realtime.start();
        OfflineEvents.register(offlineListener);
    }

    @Override
    public void onPause() {

        screenVisible = false;

        if (realtime != null) realtime.stop();
        OfflineEvents.unregister(offlineListener);

        requestVersion++;

        if (chatsCall != null) {
            chatsCall.cancel();
            chatsCall = null;
        }

        loading = false;

        super.onPause();
    }

    private void loadChats(boolean showLoading) {

        if (!screenVisible || !viewReady()) {
            return;
        }

        if (loading) {
            return;
        }

        loading = true;
        updatePendingPreviews();

        if (showLoading) {
            progressChats.setVisibility(View.VISIBLE);
            txtChatsState.setVisibility(View.GONE);
        }

        final int version = ++requestVersion;

        chatsCall = ChatClient.api(
                requireContext()
        ).myChats(50);

        chatsCall.enqueue(new Callback<JsonArray>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonArray> call,
                    @NonNull Response<JsonArray> response
            ) {

                if (!validResponse(call, version)) {
                    return;
                }

                finishLoading();

                if (!response.isSuccessful()
                        || response.body() == null) {

                    if (firstLoad) {
                        showState(
                                FriendlyError.fromResponse(response)
                        );
                    }

                    return;
                }

                List<ChatItem> chats =
                        new ArrayList<>();

                for (JsonElement element : response.body()) {

                    if (!element.isJsonObject()) {
                        continue;
                    }

                    ChatItem chat = new ChatItem(
                            element.getAsJsonObject()
                    );

                    if (!chat.id.isEmpty()) {
                        chats.add(chat);
                    }
                }

                String newSnapshot =
                        response.body().toString();

                boolean changed =
                        lastChatsSnapshot == null
                                || !lastChatsSnapshot.equals(
                                newSnapshot
                        );

                if (changed) {

                    lastChatsSnapshot = newSnapshot;

                    adapter.setChats(chats);

                    restoreDetails();

                    adapter.applyFilter(
                            edtSearchChats.getText().toString()
                    );

                }

                loadDetails(chats);
                prefetchMessages(chats);
                firstLoad = false;

                if (chats.isEmpty()) {

                    showState(
                            "Todavía no tienes conversaciones. "
                                    + "Abre una publicación y contacta al vendedor."
                    );

                } else {

                    txtChatsState.setVisibility(View.GONE);
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<JsonArray> call,
                    @NonNull Throwable error
            ) {

                if (!validResponse(call, version)) {
                    return;
                }

                finishLoading();

                if (firstLoad) {
                    showState(
                            FriendlyError.fromThrowable(error)
                    );
                }
            }
        });
    }

    private void prefetchMessages(List<ChatItem> chats) {
        if (!NetworkState.hasNetwork(requireContext())) return;
        com.proy.kchada.offline.OfflineSnapshotStore snapshots =
                new com.proy.kchada.offline.OfflineSnapshotStore(requireContext());
        int checked = 0;
        for (ChatItem chat : chats) {
            if (checked++ >= 20) break;
            String base = com.proy.kchada.network.ApiConfig.BASE_URL + "api/chats/" + chat.id;
            if (snapshots.get(base) == null) {
                ChatClient.api(requireContext()).getChat(chat.id).enqueue(new Callback<JsonObject>() {
                    @Override public void onResponse(@NonNull Call<JsonObject> call, @NonNull Response<JsonObject> response) {}
                    @Override public void onFailure(@NonNull Call<JsonObject> call, @NonNull Throwable error) {}
                });
            }
            if (snapshots.get(base + "/messages?limit=30") == null) {
                ChatClient.api(requireContext()).messages(chat.id, 30, null).enqueue(new Callback<JsonArray>() {
                    @Override public void onResponse(@NonNull Call<JsonArray> call, @NonNull Response<JsonArray> response) {}
                    @Override public void onFailure(@NonNull Call<JsonArray> call, @NonNull Throwable error) {}
                });
            }
        }
    }

    private void updatePendingPreviews() {
        if (!viewReady()) return;
        Map<String, String> previews = new HashMap<>();
        for (MessageItem message : new PendingMessageStore(requireContext()).all()) {
            previews.put(message.chatId,
                    (message.failed ? "No enviado: " : "Pendiente: ") + message.text);
        }
        adapter.setPendingPreviews(previews);
    }

    private boolean validResponse(
            Call<JsonArray> call,
            int version
    ) {

        return screenVisible
                && viewReady()
                && !call.isCanceled()
                && version == requestVersion;
    }

    private void loadDetails(List<ChatItem> chats) {

        for (ChatItem chat : chats) {

            if (!chat.partnerId.isEmpty()
                    && requestedProfiles.add(chat.partnerId)) {

                loadProfile(chat.partnerId);
            }

            if (!chat.postId.isEmpty()
                    && requestedPosts.add(chat.postId)) {

                loadPost(chat.postId);
            }
        }
    }

    private void loadProfile(String userId) {

        Call<JsonObject> call = ChatClient.api(
                requireContext()
        ).getProfile(userId);

        detailCalls.add(call);

        call.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonObject> request,
                    @NonNull Response<JsonObject> response
            ) {

                detailCalls.remove(request);

                if (!viewReady()
                        || request.isCanceled()) {
                    return;
                }

                if (response.isSuccessful()
                        && response.body() != null) {

                    String name = ChatItem.string(
                            response.body(),
                            "fullName"
                    );

                    if (!name.isEmpty()) {

                        partnerNames.put(userId, name);

                        adapter.setPartnerName(
                                userId,
                                name
                        );
                    }
                    String photoUrl = ChatItem.string(response.body(), "photoUrl");
                    partnerPhotos.put(userId, photoUrl);
                    adapter.setPartnerPhoto(userId, photoUrl);
                } else {
                    requestedProfiles.remove(userId);
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<JsonObject> request,
                    @NonNull Throwable error
            ) {

                detailCalls.remove(request);
                requestedProfiles.remove(userId);
            }
        });
    }

    private void loadPost(String postId) {

        Call<JsonObject> call = ChatClient.api(
                requireContext()
        ).getPost(postId);

        detailCalls.add(call);

        call.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonObject> request,
                    @NonNull Response<JsonObject> response
            ) {

                detailCalls.remove(request);

                if (!viewReady()
                        || request.isCanceled()) {
                    return;
                }

                if (response.isSuccessful()
                        && response.body() != null) {

                    String title = ChatItem.string(
                            response.body(),
                            "title"
                    );

                    if (!title.isEmpty()) {

                        postTitles.put(postId, title);

                        adapter.setPostTitle(
                                postId,
                                title
                        );
                    }
                } else {
                    requestedPosts.remove(postId);
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<JsonObject> request,
                    @NonNull Throwable error
            ) {

                detailCalls.remove(request);
                requestedPosts.remove(postId);
            }
        });
    }

    private void restoreDetails() {

        for (Map.Entry<String, String> entry
                : partnerNames.entrySet()) {

            adapter.setPartnerName(
                    entry.getKey(),
                    entry.getValue()
            );
        }

        for (Map.Entry<String, String> entry
                : partnerPhotos.entrySet()) {
            adapter.setPartnerPhoto(entry.getKey(), entry.getValue());
        }

        for (Map.Entry<String, String> entry
                : postTitles.entrySet()) {

            adapter.setPostTitle(
                    entry.getKey(),
                    entry.getValue()
            );
        }
    }

    private void finishLoading() {

        loading = false;

        if (progressChats != null) {
            progressChats.setVisibility(View.GONE);
        }
    }

    private void showState(String message) {

        if (txtChatsState == null) {
            return;
        }

        txtChatsState.setText(message);

        txtChatsState.setVisibility(View.VISIBLE);
    }

    private boolean viewReady() {

        return isAdded()
                && getView() != null
                && adapter != null;
    }

    @Override
    public void onDestroyView() {

        screenVisible = false;

        if (realtime != null) realtime.stop();

        requestVersion++;

        if (chatsCall != null) {
            chatsCall.cancel();
            chatsCall = null;
        }

        for (Call<JsonObject> call : detailCalls) {
            call.cancel();
        }

        detailCalls.clear();

        requestedProfiles.clear();
        requestedPosts.clear();

        partnerNames.clear();
        partnerPhotos.clear();
        postTitles.clear();

        lastChatsSnapshot = null;
        realtime = null;

        firstLoad = true;
        loading = false;

        if (recyclerChats != null) {
            recyclerChats.setAdapter(null);
        }

        recyclerChats = null;
        progressChats = null;
        txtChatsState = null;
        edtSearchChats = null;
        adapter = null;

        super.onDestroyView();
    }
}

