package com.proy.kchada.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;
import android.os.Handler;
import android.os.Looper;
import com.bumptech.glide.Glide;
import com.proy.kchada.marketplace.PostItem;
import com.proy.kchada.offline.PendingMessageStore;
import com.proy.kchada.offline.PendingMessageWorker;
import com.proy.kchada.offline.OfflineSnapshotStore;
import com.proy.kchada.offline.OfflineEvents;
import java.util.HashSet;
import java.util.Set;
import java.util.Locale;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.proy.kchada.R;
import com.proy.kchada.chat.ChatClient;
import com.proy.kchada.chat.ChatRealtimeClient;
import com.proy.kchada.chat.ChatItem;
import com.proy.kchada.chat.MessageAdapter;
import com.proy.kchada.chat.MessageItem;
import com.proy.kchada.marketplace.FriendlyError;
import com.proy.kchada.marketplace.MarketplaceClient;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatActivity extends AppCompatActivity {

    public static final String EXTRA_CHAT_ID = "chatId";
    public static final String EXTRA_POST_ID = "postId";

    private static final int PAGE_SIZE = 30;

    private RecyclerView recyclerMessages;
    private ProgressBar progressMessages;

    private TextView txtChatTitle;
    private TextView txtChatSubtitle;
    private TextView txtMessagesState;

    private EditText edtChatMessage;

    private Button btnSendMessage;
    private Button btnOlderMessages;

    private MessageAdapter adapter;

    private String chatId = "";
    private String currentUserId = "";
    private String partnerUserId = "";
    private String currentPostId = "";
    private PendingMessageStore pendingStore;
    private ImageView headerPhoto;
    private ImageView productPhoto;
    private TextView headerInitial;
    private TextView productName;
    private TextView productPrice;
    private View productCard;

    private ChatRealtimeClient realtime;

    private boolean sending = false;
    private boolean loadingMessages = false;
    private boolean canLoadOlder = false;

    private final OfflineEvents.Listener offlineListener = path -> {
        if (path.equals("network-connected")
                || path.equals("message-synced:" + chatId)) {

            if (!chatId.isBlank() && !loadingMessages) {
                loadMessages(false);
            }
        }
    };

    private Call<JsonObject> activeSendCall;
    private Call<JsonArray> activeMessagesCall;

    private final List<MessageItem> loadedMessages =
            new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                        | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_chat);
        configureWindowInsets();

        bindViews();
        pendingStore = new PendingMessageStore(this);
        realtime = new ChatRealtimeClient(this, changedChat -> {
            if (changedChat.equals(chatId) && !loadingMessages) loadMessages(false);
        });
        currentUserId = OfflineSnapshotStore.currentUserId(this);
        if (currentUserId.isBlank()) currentUserId = getSharedPreferences("kchada_chat_identity_v1", MODE_PRIVATE)
                .getString(OfflineSnapshotStore.account(this), "");
        configureList();
        configureActions();

        chatId = getIntent().getStringExtra(EXTRA_CHAT_ID);

        if (chatId == null) chatId = "";
        currentPostId = getIntent().getStringExtra(EXTRA_POST_ID);
        if (currentPostId == null) currentPostId = "";
        if (!currentPostId.isBlank()) loadPostTitle(currentPostId);
        if (!currentUserId.isBlank()) adapter.setCurrentUserId(currentUserId);

        loadCurrentUser();

        if (!chatId.isEmpty()) {

            loadConversation();

        } else {

            String postId = getIntent().getStringExtra(
                    EXTRA_POST_ID
            );

            if (postId == null || postId.isBlank()) {

                showState(
                        "No pudimos abrir esta conversación."
                );

                btnSendMessage.setEnabled(false);

            } else {

                openConversation(postId);
            }
        }
    }

    private void configureWindowInsets() {
        View root = findViewById(R.id.chatRoot);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets status = insets.getInsets(WindowInsetsCompat.Type.statusBars());
            Insets navigation = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(0, status.top, 0, Math.max(navigation.bottom, ime.bottom));
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private void bindViews() {

        recyclerMessages =
                findViewById(R.id.recyclerMessages);

        progressMessages =
                findViewById(R.id.progressMessages);

        txtChatTitle =
                findViewById(R.id.txtChatTitle);

        txtChatSubtitle =
                findViewById(R.id.txtChatSubtitle);

        txtMessagesState =
                findViewById(R.id.txtMessagesState);
        headerPhoto = findViewById(R.id.chatHeaderPhoto);
        headerInitial = findViewById(R.id.chatHeaderInitial);
        productPhoto = findViewById(R.id.chatProductPhoto);
        productName = findViewById(R.id.chatProductName);
        productPrice = findViewById(R.id.chatProductPrice);
        productCard = findViewById(R.id.chatProductCard);

        edtChatMessage =
                findViewById(R.id.edtChatMessage);

        btnSendMessage =
                findViewById(R.id.btnSendMessage);

        btnOlderMessages =
                findViewById(R.id.btnOlderMessages);
    }

    private void configureList() {

        adapter = new MessageAdapter();

        LinearLayoutManager manager =
                new LinearLayoutManager(this);

        recyclerMessages.setLayoutManager(manager);
        recyclerMessages.setAdapter(adapter);
        adapter.setRetryListener(item -> {
            pendingStore.setFailed(item.id, false);
            PendingMessageWorker.schedule(this);
            renderMessages();
        });
    }

    private void configureActions() {

        findViewById(R.id.btnChatBack)
                .setOnClickListener(v -> finish());

        findViewById(R.id.btnChatRefresh)
                .setOnClickListener(v -> {

                    if (!chatId.isEmpty()) {
                        loadMessages(false);
                    }
                });

        View.OnClickListener openPartner = v -> {
            if (!partnerUserId.isBlank()) {
                PublicProfileActivity.open(this, partnerUserId);
            }
        };
        txtChatTitle.setOnClickListener(openPartner);
        findViewById(R.id.chatHeader).setOnClickListener(openPartner);
        btnSendMessage.setOnClickListener(v ->
                sendMessage()
        );

        btnOlderMessages.setOnClickListener(v -> loadMessages(true));
        productCard.setOnClickListener(v -> {
            if (currentPostId.isBlank()) return;
            Intent intent = new Intent(this, PostDetailActivity.class);
            intent.putExtra(PostDetailActivity.EXTRA_POST_ID, currentPostId);
            startActivity(intent);
        });
    }

    private void loadCurrentUser() {

        ChatClient.api(this)
                .getCurrentUser()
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

                            if (currentUserId.isBlank()) {
                                showState("Necesitas iniciar sesión con conexión al menos una vez.");
                                btnSendMessage.setEnabled(false);
                            }
                            return;
                        }

                        JsonObject body = response.body();

                        currentUserId = ChatItem.string(
                                body,
                                "id"
                        );

                        if (currentUserId.isEmpty()
                                && body.has("user")
                                && body.get("user").isJsonObject()) {

                            currentUserId = ChatItem.string(
                                    body.getAsJsonObject("user"),
                                    "id"
                            );
                        }

                        if (currentUserId.isEmpty()) {

                            showState(
                                    "No pudimos identificar tu cuenta."
                            );

                            btnSendMessage.setEnabled(false);
                            return;
                        }

                        adapter.setCurrentUserId(currentUserId);
                        getSharedPreferences("kchada_chat_identity_v1", MODE_PRIVATE)
                                .edit().putString(OfflineSnapshotStore.account(ChatActivity.this), currentUserId)
                                .apply();
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable error
                    ) {

                        if (!isFinishing() && !isDestroyed()) {

                            if (currentUserId.isBlank()) {
                                showState("Debes identificarte con conexión antes de enviar mensajes.");
                                btnSendMessage.setEnabled(false);
                            }
                        }
                    }
                });
    }

    private void openConversation(String postId) {

        showLoading(true);

        JsonObject request = new JsonObject();
        request.addProperty("postId", postId);

        ChatClient.api(this)
                .openChat(request)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        showLoading(false);

                        if (!response.isSuccessful()
                                || response.body() == null) {

                            showState(
                                    FriendlyError.fromResponse(response)
                            );

                            btnSendMessage.setEnabled(false);
                            return;
                        }

                        chatId = ChatItem.string(
                                response.body(),
                                "id"
                        );

                        if (chatId.isEmpty()) {

                            showState(
                                    "No pudimos abrir esta conversación."
                            );

                            btnSendMessage.setEnabled(false);
                            return;
                        }

                        loadConversation();
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable error
                    ) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        showLoading(false);

                        showState("No hay información local suficiente para abrir este chat. "
                                + "Abre el producto con conexión al menos una vez.");

                        btnSendMessage.setEnabled(false);
                    }
                });
    }

    private void loadConversation() {

        ChatClient.api(this)
                .getChat(chatId)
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

                            showState(
                                    FriendlyError.fromResponse(response)
                            );

                            btnSendMessage.setEnabled(false);
                            return;
                        }

                        ChatItem conversation =
                                new ChatItem(response.body());

                        partnerUserId = conversation.partnerId == null ? "" : conversation.partnerId;
                        currentPostId = conversation.postId == null ? "" : conversation.postId;
                        loadParticipantName(conversation.partnerId);
                        loadPostTitle(conversation.postId);
                        renderMessages();
                        loadMessages(false);
                        PendingMessageWorker.schedule(ChatActivity.this);
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable error
                    ) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        showState(
                                FriendlyError.fromThrowable(error)
                        );
                    }
                });
    }

    private void loadParticipantName(String partnerId) {

        if (partnerId == null || partnerId.isEmpty()) {
            return;
        }

        partnerUserId = partnerId;
        MarketplaceClient.api(this)
                .profile(partnerId)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {

                        if (!isFinishing()
                                && !isDestroyed()
                                && response.isSuccessful()
                                && response.body() != null) {

                            String name = ChatItem.string(
                                    response.body(),
                                    "fullName"
                            );

                            if (!name.isEmpty()) {
                                txtChatTitle.setText(name);
                                headerInitial.setText(name.substring(0, 1).toUpperCase(Locale.ROOT));
                            }
                            String photoUrl = ChatItem.string(response.body(), "photoUrl");
                            Glide.with(ChatActivity.this).clear(headerPhoto);
                            if (photoUrl.startsWith("https://")) {
                                headerPhoto.setVisibility(View.VISIBLE);
                                headerInitial.setVisibility(View.INVISIBLE);
                                Glide.with(ChatActivity.this).load(photoUrl)
                                        .circleCrop().into(headerPhoto);
                            } else {
                                headerPhoto.setVisibility(View.GONE);
                                headerInitial.setVisibility(View.VISIBLE);
                            }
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

    private void loadPostTitle(String postId) {

        if (postId == null || postId.isEmpty()) {
            return;
        }

        ChatClient.api(this)
                .getPost(postId)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {

                        if (!isFinishing()
                                && !isDestroyed()
                                && response.isSuccessful()
                                && response.body() != null) {

                            PostItem post = new PostItem(response.body());
                            if (!post.title.isBlank()) {
                                txtChatSubtitle.setText("Artículo: " + post.title);
                                productName.setText(post.title);
                            }
                            productPrice.setText(String.format(Locale.US, "$%,.2f%s",
                                    post.price,
                                    "SOLD".equalsIgnoreCase(post.status) ? " · Vendido" : " · Ver publicación"));
                            Glide.with(ChatActivity.this).clear(productPhoto);
                            if (!post.imageUrls.isEmpty()) {
                                Glide.with(ChatActivity.this)
                                        .load(post.imageUrls.get(0)).centerCrop().into(productPhoto);
                            } else {
                                productPhoto.setImageDrawable(null);
                            }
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

    private void renderMessages() {
        if (adapter == null || chatId == null || chatId.isBlank() || pendingStore == null) return;
        List<MessageItem> merged = new ArrayList<>(loadedMessages);
        Set<String> ids = new HashSet<>();
        for (MessageItem item : loadedMessages) ids.add(item.id);
        for (MessageItem pending : pendingStore.forChat(chatId)) {
            if (!ids.contains(pending.id)) merged.add(pending);
        }
        adapter.setMessages(merged);
    }

    private void loadMessages(boolean older) {

        if (loadingMessages || chatId.isEmpty()) {
            return;
        }

        Long before = null;

        if (older) {

            long oldest = adapter.oldestSequence();

            if (oldest <= 0) {
                return;
            }

            before = oldest;
        }

        loadingMessages = true;
        showLoading(true);

        activeMessagesCall = ChatClient.api(this)
                .messages(chatId, PAGE_SIZE, before);

        activeMessagesCall.enqueue(new Callback<JsonArray>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonArray> call,
                    @NonNull Response<JsonArray> response
            ) {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                loadingMessages = false;
                showLoading(false);

                if (!response.isSuccessful()
                        || response.body() == null) {

                    showState(
                            FriendlyError.fromResponse(response)
                    );

                    return;
                }

                List<MessageItem> page = new ArrayList<>();

                for (JsonElement element : response.body()) {

                    if (element.isJsonObject()) {

                        page.add(
                                new MessageItem(
                                        element.getAsJsonObject()
                                )
                        );
                    }
                }

                canLoadOlder = page.size() == PAGE_SIZE;

                btnOlderMessages.setVisibility(
                        canLoadOlder ? View.VISIBLE : View.GONE
                );

                if (older) {

                    adapter.prependMessages(page);

                    recyclerMessages.scrollToPosition(
                            Math.max(0, page.size() - 1)
                    );

                } else {

                    loadedMessages.clear();
                    loadedMessages.addAll(page);

                    renderMessages();

                    if (adapter.getItemCount() > 0) {
                        txtMessagesState.setVisibility(View.GONE);
                        recyclerMessages.scrollToPosition(
                                adapter.getItemCount() - 1
                        );

                    } else {

                        if (adapter.getItemCount() == 0) showState(
                                "Todavía no hay mensajes. Escribe para comenzar la conversación."
                        );
                    }
                }

                if (!older && !page.isEmpty()) {
                    markRead();
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<JsonArray> call,
                    @NonNull Throwable error
            ) {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                loadingMessages = false;
                showLoading(false);

                renderMessages();
                if (adapter.getItemCount() == 0) {
                    showState("Sin conexión. Tus mensajes se mostrarán al reconectarte.");
                } else {
                    txtMessagesState.setVisibility(View.GONE);
                }
            }
        });
    }

    private void sendMessage() {
        if (chatId.isEmpty() || currentUserId.isEmpty()) {
            showState("Abre la conversación y confirma tu sesión antes de enviar.");
            return;
        }
        String text = edtChatMessage.getText().toString().trim();
        if (text.isEmpty()) {
            edtChatMessage.setError("Escribe un mensaje");
            return;
        }
        if (text.length() > 2000) {
            edtChatMessage.setError("Máximo 2000 caracteres");
            return;
        }
        try {
            pendingStore.add(chatId, currentUserId, text);
        } catch (Exception exception) {
            showState("No se pudo guardar el mensaje localmente. Inténtalo de nuevo.");
            return;
        }
        edtChatMessage.setText("");
        txtMessagesState.setVisibility(View.GONE);
        renderMessages();
        if (adapter.getItemCount() > 0) {
            recyclerMessages.scrollToPosition(adapter.getItemCount() - 1);
        }
        PendingMessageWorker.schedule(this);
    }

    private void markRead() {

        ChatClient.api(this)
                .markRead(chatId)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable error
                    ) {
                    }
                });
    }

    private void finishSending() {

        sending = false;

        btnSendMessage.setEnabled(true);
        btnSendMessage.setText("Enviar");
    }

    private void showLoading(boolean loading) {

        progressMessages.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        if (loading) {
            txtMessagesState.setVisibility(View.GONE);
        }
    }

    private void showState(String message) {

        txtMessagesState.setText(message);
        txtMessagesState.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderMessages();
        PendingMessageWorker.schedule(this);
        if (realtime != null) realtime.start();
        OfflineEvents.register(offlineListener);
        if (!chatId.isBlank() && !loadingMessages) loadMessages(false);
    }

    @Override
    protected void onPause() {
        if (realtime != null) realtime.stop();
        OfflineEvents.unregister(offlineListener);
        super.onPause();
    }

    @Override
    protected void onDestroy() {

        if (activeSendCall != null) {
            activeSendCall.cancel();
        }

        if (activeMessagesCall != null) {
            activeMessagesCall.cancel();
        }

        super.onDestroy();
    }
}
