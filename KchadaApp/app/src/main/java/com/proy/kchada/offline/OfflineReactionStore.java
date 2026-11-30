package com.proy.kchada.offline;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import java.util.Map;
import java.util.concurrent.TimeUnit;

public final class OfflineReactionStore {
    private final Context context;
    private final SharedPreferences preferences;
    private final String account;

    public OfflineReactionStore(Context context) {
        this.context = context.getApplicationContext();
        this.account = OfflineSnapshotStore.account(this.context);
        preferences = this.context.getSharedPreferences("kchada_reactions_v1", Context.MODE_PRIVATE);
    }

    private String key(String id, boolean like) {
        return "reaction:" + account + ":" + (like ? "like:" : "save:") + id;
    }

    public synchronized boolean hasState(String id, boolean like) {
        return preferences.contains(key(id, like));
    }

    public synchronized boolean get(String id, boolean like, boolean fallback) {
        return preferences.getBoolean(key(id, like), fallback);
    }

    public synchronized boolean hasPending(String id, boolean like) {
        return preferences.contains("pending:" + key(id, like));
    }

    public synchronized boolean toggle(String id, boolean like, boolean fallback) {
        boolean next = !get(id, like, fallback);
        preferences.edit().putBoolean(key(id, like), next)
                .putBoolean("pending:" + key(id, like), next).commit();
        schedule();
        return next;
    }

    public synchronized void fromServer(String id, boolean like, boolean value) {
        if (hasPending(id, like)) return;
        preferences.edit().putBoolean(key(id, like), value).apply();
    }

    public synchronized void complete(String id, boolean like, boolean sentValue) {
        if (hasPending(id, like)
                && preferences.getBoolean("pending:" + key(id, like), !sentValue) == sentValue) {
            preferences.edit().remove("pending:" + key(id, like)).commit();
        }
    }

    public synchronized void forget(String id) {
        preferences.edit()
                .remove(key(id, true)).remove(key(id, false))
                .remove("pending:" + key(id, true))
                .remove("pending:" + key(id, false)).apply();
    }

    public synchronized Map<String, ?> all() {
        return preferences.getAll();
    }

    public String prefix() {
        return "pending:reaction:" + account + ":";
    }

    public void schedule() {
        if ("guest".equals(account)) return;
        Constraints network = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED).build();
        OneTimeWorkRequest work = new OneTimeWorkRequest.Builder(OfflineReactionWorker.class)
                .setConstraints(network)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build();
        WorkManager.getInstance(context).enqueueUniqueWork(
                "kchada-reactions-" + account, ExistingWorkPolicy.APPEND_OR_REPLACE, work);
    }
}
