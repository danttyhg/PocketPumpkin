package com.pocketpumpkin.app;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;

/** Reads the battery and decides when the phone needs a break. */
final class Guard {
    private Guard() {}

    static final class Reading {
        final float tempC;      // -1 if unknown
        final int percent;      // -1 if unknown
        final boolean charging;
        Reading(float tempC, int percent, boolean charging) {
            this.tempC = tempC;
            this.percent = percent;
            this.charging = charging;
        }
    }

    static Reading read(Context c) {
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return new Reading(-1, -1, false);
        int temp = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
        int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        return new Reading(temp > 0 ? temp / 10f : -1,
            level >= 0 && scale > 0 ? level * 100 / scale : -1, plugged != 0);
    }

    /** Why the server should not be running, or null. A limit of 0 means off. */
    static String problem(Reading r, int heatLimit, int batteryLimit) {
        if (heatLimit > 0 && r.tempC >= heatLimit)
            return "the phone is too hot (" + Math.round(r.tempC) + "°C)";
        if (batteryLimit > 0 && !r.charging && r.percent >= 0 && r.percent <= batteryLimit)
            return "the battery is low (" + r.percent + "%)";
        return null;
    }
}
