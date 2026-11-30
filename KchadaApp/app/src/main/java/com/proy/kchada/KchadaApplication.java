package com.proy.kchada;

import android.app.Application;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

public class KchadaApplication extends Application {

    @Override
    public void onCreate() {

        super.onCreate();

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