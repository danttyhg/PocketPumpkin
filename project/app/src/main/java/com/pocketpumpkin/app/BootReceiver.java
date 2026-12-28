package com.pocketpumpkin.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.io.File;

/** Optional boot receiver (OFF by default) that starts the active server after device reboot. */
public class BootReceiver extends BroadcastReceiver {
    static final String PREF_KEY = "autoStartBoot";
    static final String PREF_CRASH_FLAG = "lastStoppedBadly";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        SharedPreferences global = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
        if (!global.getBoolean(PREF_KEY, false)) return;
        if (global.getBoolean(PREF_CRASH_FLAG, false)) return;
        File binary = Profiles.binaryFile(context);
        if (!binary.exists()) return;
        final PendingResult pending = goAsync();
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                if (!ServerService.busy) {
                    context.startForegroundService(new Intent(context, ServerService.class));
                }
            } catch (Throwable ignored) {
            } finally {
                pending.finish();
            }
        }, 4000L);
    }
}
