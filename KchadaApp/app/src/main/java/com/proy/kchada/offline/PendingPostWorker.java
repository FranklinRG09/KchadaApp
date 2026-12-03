package com.proy.kchada.offline;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.gson.JsonObject;
import com.proy.kchada.marketplace.MarketplaceClient;

import java.io.IOException;

import retrofit2.Response;

public final class PendingPostWorker extends Worker {
    public PendingPostWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        PendingPostStore store = new PendingPostStore(getApplicationContext());
        OfflineSnapshotStore snapshots = new OfflineSnapshotStore(getApplicationContext());
        if (OfflineSnapshotStore.account(getApplicationContext()).equals("guest")) return Result.success();
        for (JsonObject record : store.records()) {
            if (isStopped()) return Result.retry();
            if (!record.has("body") || !record.get("body").isJsonObject()) continue;
            if ("FAILED".equals(PendingPostStore.text(record, "state"))) continue;
            JsonObject body = record.getAsJsonObject("body");
            String id = PendingPostStore.text(body, "id");
            if (id.isBlank()) continue;
            try {
                Response<JsonObject> result = MarketplaceClient.api(getApplicationContext())
                        .publishThreePhotos(body).execute();
                if (result.isSuccessful() && result.body() != null) {
                    snapshots.rememberPost(result.body());
                    store.remove(id);
                    OfflineEvents.emit("posts-synced");
                } else if (result.code() == 409) {
                    Response<JsonObject> existing = MarketplaceClient.api(getApplicationContext()).post(id).execute();
                    if (existing.isSuccessful() && existing.body() != null
                            && id.equals(PendingPostStore.text(existing.body(), "id"))
                            && PendingPostStore.text(body, "title")
                                    .equals(PendingPostStore.text(existing.body(), "title"))) {
                        snapshots.rememberPost(existing.body());
                        store.remove(id);
                    OfflineEvents.emit("posts-synced");
                    } else {
                        store.fail(id, "Conflicto de identificador");
                    }
                } else if (result.code() == 400 || result.code() == 422 || result.code() == 403) {
                    store.fail(id, "El servidor rechazó los datos");
                } else {
                    return Result.retry();
                }
            } catch (IOException exception) {
                return Result.retry();
            } catch (RuntimeException exception) {
                return Result.retry();
            }
        }
        return Result.success();
    }
}
