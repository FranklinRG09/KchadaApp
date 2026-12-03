package com.proy.kchada.offline;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.gson.JsonObject;
import com.proy.kchada.chat.ChatClient;
import com.proy.kchada.chat.MessageItem;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import retrofit2.Response;

public final class PendingMessageWorker extends Worker {
    public PendingMessageWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    public static void schedule(Context context) {
        Context app = context.getApplicationContext();
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED).build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(PendingMessageWorker.class)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(app).enqueueUniqueWork(
                "kchada_messages_" + OfflineSnapshotStore.account(app),
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
        );
    }

    @NonNull
    @Override
    public Result doWork() {
        if ("guest".equals(OfflineSnapshotStore.account(getApplicationContext()))) {
            return Result.success();
        }
        PendingMessageStore store = new PendingMessageStore(getApplicationContext());
        boolean retryNeeded = false;
        for (MessageItem item : store.all()) {
            if (isStopped()) return Result.retry();
            if (item.failed) continue;
            JsonObject body = new JsonObject();
            body.addProperty("text", item.text);
            body.addProperty("clientMessageId", item.id);
            try {
                Response<JsonObject> response = ChatClient.api(getApplicationContext())
                        .sendMessage(item.chatId, body).execute();
                if (response.isSuccessful()) {
                    store.remove(item.id);
                    OfflineEvents.emit("message-synced:" + item.chatId);
                } else if (response.code() == 404
                        && new OfflineMutationStore(getApplicationContext()).hasPendingChat(item.chatId)) {
                    return Result.retry();
                } else if (response.code() >= 400 && response.code() < 500
                        && response.code() != 408 && response.code() != 429) {
                    store.setFailed(item.id, true);
                } else {
                    retryNeeded = true;
                }
            } catch (IOException error) {
                return Result.retry();
            }
        }
        return retryNeeded ? Result.retry() : Result.success();
    }
}
