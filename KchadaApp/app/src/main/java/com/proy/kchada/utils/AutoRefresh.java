package com.proy.kchada.utils;

import android.os.Handler;
import android.os.Looper;

public final class AutoRefresh {

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private final Runnable action;
    private final long intervalMs;

    private boolean running = false;

    private final Runnable task = new Runnable() {
        @Override
        public void run() {
            if (!running) {
                return;
            }

            action.run();

            if (running) {
                handler.postDelayed(this, intervalMs);
            }
        }
    };

    public AutoRefresh(Runnable action, long intervalMs) {
        this.action = action;
        this.intervalMs = Math.max(3000, intervalMs);
    }

    public void start() {
        if (running) {
            return;
        }

        running = true;
        handler.post(task);
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(task);
    }
}
