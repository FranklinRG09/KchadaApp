package com.proy.kchada;

import android.app.Application;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import com.proy.kchada.offline.OfflineMutationStore;
import com.proy.kchada.offline.ConnectivityWatcher;
import com.proy.kchada.offline.PendingMessageWorker;
import com.proy.kchada.offline.PendingPostStore;
import com.proy.kchada.offline.OfflineReactionStore;

public class KchadaApplication extends Application {

    @Override
    public void onCreate() {

        super.onCreate();
        ConnectivityWatcher.start(this);
        if (new com.proy.kchada.security.SessionManager(this).getToken() != null) {
            new OfflineMutationStore(this).schedule();
            new PendingPostStore(this).schedule();
            PendingMessageWorker.schedule(this);
            new OfflineReactionStore(this).schedule();
        }


        SharedPreferences preferences =
                getSharedPreferences(
                        "kchada_settings",
                        MODE_PRIVATE
                );

        if (preferences.contains("dark")) {

            boolean dark =
                    preferences.getBoolean("dark", false);

            AppCompatDelegate.setDefaultNightMode(
                    dark
                            ? AppCompatDelegate.MODE_NIGHT_YES
                            : AppCompatDelegate.MODE_NIGHT_NO
            );

        } else {

            AppCompatDelegate.setDefaultNightMode(
                    AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            );
        }
    }
}