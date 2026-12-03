package com.proy.kchada.chat;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.proy.kchada.network.ApiConfig;
import com.proy.kchada.offline.NetworkState;
import com.proy.kchada.security.SessionManager;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public final class ChatRealtimeClient {
    public interface Listener {
        void onNewMessage(String chatId);
    }

    private final Context context;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build();
    private boolean active;
    private Call current;
    private long retryMs = 3000;
    private final Runnable retryTask = this::connect;

    public ChatRealtimeClient(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    public void start() {
        if (active) return;
        active = true;
        connect();
    }

    public void stop() {
        active = false;
        handler.removeCallbacks(retryTask);
        if (current != null) {
            current.cancel();
            current = null;
        }
    }

    private void connect() {
        if (!active || current != null) return;
        String token = new SessionManager(context).getToken();
        if (token == null || token.isBlank()) return;
        if (!NetworkState.hasNetwork(context)) {
            retry();
            return;
        }
        Request request = new Request.Builder()
                .url(ApiConfig.BASE_URL + "api/chats/stream")
                .header("Authorization", "Bearer " + token)
                .header("Accept", "text/event-stream")
                .header("Cache-Control", "no-cache")
                .build();
        Call call = client.newCall(request);
        current = call;
        call.enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                handler.post(() -> finish(call));
            }

            @Override
            public void onResponse(Call call, Response response) {
                try (Response ignored = response) {
                    if (response.code() == 401 || response.code() == 403) {
                        handler.post(() -> stop());
                        return;
                    }
                    if (!response.isSuccessful() || response.body() == null) return;
                    retryMs = 3000;
                    String event = "";
                    String data = "";
                    String line;
                    while (active && !call.isCanceled()
                            && (line = response.body().source().readUtf8Line()) != null) {
                        if (line.startsWith("event:")) {
                            event = line.substring(6).trim();
                        } else if (line.startsWith("data:")) {
                            data = line.substring(5).trim();
                        } else if (line.isBlank()) {
                            if ("message".equals(event) && !data.isBlank()) {
                                String chatId = data;
                                handler.post(() -> { if (active) listener.onNewMessage(chatId); });
                            }
                            event = "";
                            data = "";
                        }
                    }
                } catch (IOException ignored) {
                } finally {
                    handler.post(() -> finish(call));
                }
            }
        });
    }

    private void finish(Call completed) {
        if (current == completed) current = null;
        if (active && current == null) retry();
    }

    private void retry() {
        handler.removeCallbacks(retryTask);
        if (active) {
            handler.postDelayed(retryTask, retryMs);
            retryMs = Math.min(retryMs * 2, 30000);
        }
    }
}
