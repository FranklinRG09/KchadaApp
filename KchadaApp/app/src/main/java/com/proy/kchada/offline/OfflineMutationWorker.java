package com.proy.kchada.offline;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.gson.JsonObject;
import com.proy.kchada.network.ApiConfig;
import com.proy.kchada.security.SessionManager;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public final class OfflineMutationWorker extends Worker {
    public OfflineMutationWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        OfflineMutationStore store = new OfflineMutationStore(context);
        String token = new SessionManager(context).getToken();
        if (token == null || token.isBlank()) return Result.success();
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS).build();
        List<JsonObject> actions = store.records(false);
        for (JsonObject item : actions) {
            if (isStopped()) return Result.retry();
            String method = OfflineMutationStore.text(item, "method");
            String path = OfflineMutationStore.text(item, "path");
            String id = OfflineMutationStore.text(item, "id");
            if (!OfflineMutationStore.supported(method, path)) {
                store.fail(id, "Acción no permitida");
                continue;
            }
            String body = OfflineMutationStore.text(item, "body");
            RequestBody payload = ("POST".equals(method) || "PUT".equals(method)
                    || "PATCH".equals(method))
                    ? RequestBody.create(MediaType.parse("application/json; charset=utf-8"),
                    body.isBlank() ? "{}" : body) : null;
            Request request = new Request.Builder()
                    .url(ApiConfig.BASE_URL + path.substring(1))
                    .header("Authorization", "Bearer " + token)
                    .method(method, payload).build();
            try (Response response = client.newCall(request).execute()) {
                if (response.isSuccessful()) {
                    OfflineSnapshotStore snapshots = new OfflineSnapshotStore(context);
                    String responseText = response.body() == null ? "" : response.body().string();
                    if (path.equals("/api/chats") && !responseText.isBlank()) {
                        try {
                            String chatId = com.google.gson.JsonParser.parseString(responseText)
                                    .getAsJsonObject().get("id").getAsString();
                            snapshots.put(ApiConfig.BASE_URL + "api/chats/" + chatId, responseText);
                        } catch (Exception ignored) {}
                    } else if (path.equals("/api/profile/me") && !responseText.isBlank()) {
                        snapshots.put(ApiConfig.BASE_URL + "api/profile/me", responseText);
                    } else if (path.matches("/api/posts/[^/]+/comments") && !responseText.isBlank()) {
                        snapshots.rememberComment(path, responseText);
                    } else {
                        snapshots.invalidateAfterMutation(path);
                    }
                    store.complete(id);
                    OfflineEvents.emit(path);
                    if (path.equals("/api/chats")) PendingMessageWorker.schedule(context);
                } else if (response.code() == 404 && method.equals("DELETE")) {
                    store.complete(id);
                } else if (response.code() == 400 || response.code() == 401
                        || response.code() == 403 || response.code() == 404
                        || response.code() == 409 || response.code() == 422) {
                    store.fail(id, "HTTP " + response.code());
                } else {
                    return Result.retry();
                }
            } catch (IOException exception) {
                return Result.retry();
            }
        }
        return Result.success();
    }
}
