package com.example.petportion;

import android.app.Application;
import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

public class PetPortionApplication extends Application {
    @Override public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(nightMode(this));
    }

    static int nightMode(Context context) {
        return context.getSharedPreferences("appearance", MODE_PRIVATE)
                .getInt("night", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    static void setNightMode(Context context, int mode) {
        context.getSharedPreferences("appearance", MODE_PRIVATE).edit().putInt("night", mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }
}
