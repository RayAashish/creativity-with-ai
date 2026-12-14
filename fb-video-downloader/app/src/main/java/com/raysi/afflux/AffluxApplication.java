package com.raysi.afflux;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import com.raysi.afflux.downloader.DownloadEngine;
import com.raysi.afflux.downloader.DownloadForegroundService;

public final class AffluxApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        DownloadForegroundService.ensureChannel(this);
        DownloadEngine.getInstance(this).reconcileInterruptedOnStartup();
    }
}
