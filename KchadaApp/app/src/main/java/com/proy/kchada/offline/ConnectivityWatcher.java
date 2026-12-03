package com.proy.kchada.offline;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;

import androidx.annotation.NonNull;

import com.proy.kchada.security.SessionManager;

public final class ConnectivityWatcher {
    private ConnectivityWatcher() {}

    public static void start(Context context) {
        Context app = context.getApplicationContext();
        ConnectivityManager manager = (ConnectivityManager) app.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) return;
        manager.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(@NonNull Network network) {
                if (new SessionManager(app).getToken() == null) return;
                new OfflineMutationStore(app).schedule();
                new PendingPostStore(app).schedule();
                PendingMessageWorker.schedule(app);
                new OfflineReactionStore(app).schedule();
                OfflineEvents.emit("network-connected");
            }
        });
    }
}
