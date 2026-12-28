package com.pocketpumpkin.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PowerManager;

import java.io.File;

/** Builds a plain-text, secret-redacted diagnostic report for troubleshooting or bug reports. */
final class SupportReport {
    private SupportReport() {}

    static String build(Context c, String appVersion) {
        SharedPreferences g = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
        SharedPreferences p = Profiles.activePrefs(c);
        Profiles.Profile active = Profiles.active(c);
        File bin = Profiles.binaryFile(c);
        File prev = new File(bin.getParentFile(), "pumpkin.prev");
        Guard.Reading bat = Guard.read(c);

        boolean ignoringBattery = false;
        try {
            PowerManager pm = c.getSystemService(PowerManager.class);
            if (pm != null) ignoringBattery = pm.isIgnoringBatteryOptimizations(c.getPackageName());
        } catch (Throwable ignored) {}

        StringBuilder sb = new StringBuilder();
        sb.append("=== Pocket Pumpkin Support Report ===\n");
        sb.append("App version: ").append(appVersion).append('\n');
        sb.append("Device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        sb.append("Android: ").append(Build.VERSION.RELEASE)
            .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Battery optimization ignored: ").append(ignoringBattery).append('\n');
        sb.append("Battery: ").append(bat.percent).append("%")
            .append(bat.charging ? " (charging)" : "")
            .append(", temp ").append(bat.tempC > 0 ? String.format("%.1fC", bat.tempC) : "unknown")
            .append('\n');
        sb.append("Active profile: ").append(active.name)
            .append(" (id=").append(active.id).append(", total=").append(Profiles.list(c).size()).append(")\n");
        sb.append("Pumpkin binary: ").append(bin.exists() ? Worlds.formatSize(bin.length()) : "missing")
            .append(" | prev rollback: ").append(prev.exists() ? Worlds.formatSize(prev.length()) : "none")
            .append('\n');
        sb.append("Pinned Pumpkin tag: ").append(g.getString("pumpkinTag", "latest")).append('\n');
        sb.append("Server status: ").append(ServerService.status).append('\n');
        sb.append("Players online: ").append(ServerService.players().size()).append('\n');
        sb.append("View/Sim distance: ").append(p.getInt("viewDistance", 8))
            .append(" / ").append(p.getInt("simDistance", 6))
            .append(" | chunk_caching: ").append(p.getBoolean("chunkCaching", true))
            .append(" | online_mode: ").append(p.getBoolean("onlineMode", true)).append('\n');
        sb.append("Guard: heat=").append(g.getInt("heatLimit", 45)).append("C")
            .append(", battery=").append(g.getInt("batteryLimit", 15)).append("%")
            .append(", idleStop=").append(g.getInt("idleStopMinutes", 0)).append("m")
            .append(", autoBackupHours=").append(g.getInt("backupHours", 0)).append('\n');
        sb.append("playit.gg enabled: ").append(g.getBoolean("tunnel", false))
            .append(" | key configured: ").append(!g.getString("playitKey", "").isEmpty())
            .append(" (redacted)")
            .append(" | bedrockPort: ").append(ServerService.activeBedrockPort(g)).append('\n');
        sb.append("\n--- Last 200 log lines ---\n");

        String raw = ServerService.log();
        String key = g.getString("playitKey", "");
        if (!key.isEmpty()) raw = raw.replace(key, "(redacted)");
        String[] lines = raw.split("\n");
        int start = Math.max(0, lines.length - 200);
        for (int i = start; i < lines.length; i++) {
            sb.append(lines[i]).append('\n');
        }
        return sb.toString();
    }
}
