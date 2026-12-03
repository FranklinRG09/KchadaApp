package com.proy.kchada.offline;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.CopyOnWriteArrayList;

public final class OfflineEvents {
    public interface Listener {
        void changed(String path);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private OfflineEvents() {}

    public static void register(Listener listener) {
        if (!LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static void unregister(Listener listener) {
        LISTENERS.remove(listener);
    }

    public static void emit(String path) {
        MAIN.post(() -> {
            for (Listener listener : LISTENERS) listener.changed(path);
        });
    }
}
