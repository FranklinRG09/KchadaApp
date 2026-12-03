package com.proy.kchada.offline;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.gson.JsonObject;
import com.proy.kchada.marketplace.MarketplaceClient;

import java.io.IOException;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Response;

public final class OfflineReactionWorker extends Worker {
    public OfflineReactionWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        OfflineReactionStore store = new OfflineReactionStore(getApplicationContext());
        if ("guest".equals(OfflineSnapshotStore.account(getApplicationContext()))) {
            return Result.success();
        }
        for (Map.Entry<String, ?> entry : store.all().entrySet()) {
            if (isStopped()) return Result.retry();
            if (!entry.getKey().startsWith(store.prefix()) || !(entry.getValue() instanceof Boolean)) continue;
            String suffix = entry.getKey().substring(store.prefix().length());
            boolean like = suffix.startsWith("like:");
            if (!like && !suffix.startsWith("save:")) continue;
            String id = suffix.substring(like ? 5 : 5);
            if (id.isBlank()) continue;
            boolean target = (Boolean) entry.getValue();
            Call<JsonObject> call = like
                    ? (target ? MarketplaceClient.api(getApplicationContext()).like(id)
                    : MarketplaceClient.api(getApplicationContext()).unlike(id))
                    : (target ? MarketplaceClient.api(getApplicationContext()).save(id)
                    : MarketplaceClient.api(getApplicationContext()).unsave(id));
            try {
                Response<JsonObject> response = call.execute();
                if (response.isSuccessful()) {
                    store.complete(id, like, target);
                    OfflineEvents.emit("reaction-synced");
                } else if (response.code() == 404 || response.code() == 403 || response.code() == 409) {
                    store.forget(id);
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
