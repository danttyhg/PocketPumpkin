package com.pocketpumpkin.app;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Locale;

/** Lightweight RAM, CPU, internet latency, battery temp/level and uptime sampler. */
final class Stats {
    private static long lastCpuTicks = -1;
    private static long lastWallMs = -1;
    private static long lastPid = -1;

    private Stats() {}

    static final class Snapshot {
        final String ramMain, ramSub;
        final String cpuMain, cpuSub;
        final String pingMain, pingSub;
        final long pingMs;
        final String tempMain, tempSub;
        final float tempC;
        final String batMain, batSub;
        final String uptimeMain;

        Snapshot(String ramMain, String ramSub, String cpuMain, String cpuSub,
                 String pingMain, String pingSub, long pingMs,
                 String tempMain, String tempSub, float tempC,
                 String batMain, String batSub, String uptimeMain) {
            this.ramMain = ramMain;
            this.ramSub = ramSub;
            this.cpuMain = cpuMain;
            this.cpuSub = cpuSub;
            this.pingMain = pingMain;
            this.pingSub = pingSub;
            this.pingMs = pingMs;
            this.tempMain = tempMain;
            this.tempSub = tempSub;
            this.tempC = tempC;
            this.batMain = batMain;
            this.batSub = batSub;
            this.uptimeMain = uptimeMain;
        }
    }

    static Snapshot sample(Context context, long serverPid, long startedAtMs, boolean pingNow) {
        // RAM
        String ramMain = "--", ramSub = "Phone";
        try {
            ActivityManager am = context.getSystemService(ActivityManager.class);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                double usedGb = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0);
                double totalGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
                ramMain = String.format(Locale.US, "%.1f GB", usedGb);
                ramSub = String.format(Locale.US, "of %.0f GB", totalGb);
            }
        } catch (Throwable ignored) {}

        long serverRssMb = readVmRssMb(serverPid);
        if (serverRssMb >= 0) {
            ramSub = "Server " + serverRssMb + " MB";
        }

        // CPU
        String cpuMain, cpuSub;
        if (serverPid <= 0) {
            lastPid = -1;
            lastCpuTicks = -1;
            lastWallMs = -1;
            cpuMain = "Idle";
            cpuSub = "Stopped";
        } else {
            double pct = readProcessCpuPercent(serverPid);
            if (pct < 0) {
                cpuMain = "--";
                cpuSub = "Server";
            } else {
                cpuMain = String.format(Locale.US, "%.0f%%", Math.min(100.0, pct));
                cpuSub = "Server";
            }
        }

        // Ping
        long pingMs = pingNow ? measurePingMs() : Long.MIN_VALUE;
        String pingMain, pingSub;
        if (pingMs == Long.MIN_VALUE) {
            pingMain = null;
            pingSub = null;
        } else if (pingMs < 0) {
            pingMain = "Offline";
            pingSub = "No reply";
        } else {
            pingMain = pingMs + " ms";
            pingSub = pingMs < 80 ? "Good" : pingMs < 150 ? "Fair" : "Slow";
        }

        // Battery temperature & level
        float tempC = -1f;
        String tempMain = "--", tempSub = "Battery";
        String batMain = "--", batSub = "Power";
        try {
            Intent bat = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bat != null) {
                int rawTemp = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
                if (rawTemp > 0) {
                    tempC = rawTemp / 10f;
                    tempMain = String.format(Locale.US, "%.1f°C", tempC);
                    tempSub = tempC < 38f ? "Cool" : tempC < 43f ? "Warm" : "Hot";
                }
                int level = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                int status = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
                if (level >= 0 && scale > 0) {
                    int pct = Math.round(level * 100f / scale);
                    batMain = pct + "%" + (charging ? " ⚡" : "");
                    batSub = charging ? "Charging" : "Battery";
                }
            }
        } catch (Throwable ignored) {}

        // Uptime
        String uptimeMain;
        if (startedAtMs <= 0) {
            uptimeMain = "00:00";
        } else {
            long sec = Math.max(0, (SystemClock.elapsedRealtime() - startedAtMs) / 1000L);
            long h = sec / 3600L;
            long m = (sec % 3600L) / 60L;
            long s = sec % 60L;
            uptimeMain = h > 0
                ? String.format(Locale.US, "%d:%02d:%02d", h, m, s)
                : String.format(Locale.US, "%02d:%02d", m, s);
        }

        return new Snapshot(ramMain, ramSub, cpuMain, cpuSub, pingMain, pingSub, pingMs,
            tempMain, tempSub, tempC, batMain, batSub, uptimeMain);
    }

    private static long readVmRssMb(long pid) {
        if (pid <= 0) return -1;
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/" + pid + "/status"))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.startsWith("VmRSS:")) {
                    String[] parts = line.trim().split("\\s+");
                    if (parts.length >= 2) return Long.parseLong(parts[1]) / 1024L;
                }
            }
        } catch (IOException | NumberFormatException ignored) {}
        return -1;
    }

    private static double readProcessCpuPercent(long pid) {
        long nowMs = SystemClock.elapsedRealtime();
        long ticks = readProcTicks(pid);
        if (ticks < 0) return -1;
        if (pid != lastPid || lastCpuTicks < 0 || lastWallMs < 0) {
            lastPid = pid;
            lastCpuTicks = ticks;
            lastWallMs = nowMs;
            return 0.0;
        }
        long dTicks = ticks - lastCpuTicks;
        long dMs = nowMs - lastWallMs;
        lastCpuTicks = ticks;
        lastWallMs = nowMs;
        if (dMs <= 0 || dTicks < 0) return 0.0;
        double cpuSec = dTicks / 100.0;
        double wallSec = dMs / 1000.0;
        int cores = Math.max(1, Runtime.getRuntime().availableProcessors());
        return (cpuSec / wallSec) * 100.0 / cores;
    }

    private static long readProcTicks(long pid) {
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/" + pid + "/stat"))) {
            String line = r.readLine();
            if (line == null) return -1;
            int close = line.lastIndexOf(')');
            if (close < 0 || close + 2 >= line.length()) return -1;
            String[] fields = line.substring(close + 2).trim().split("\\s+");
            if (fields.length <= 12) return -1;
            return Long.parseLong(fields[11]) + Long.parseLong(fields[12]);
        } catch (IOException | NumberFormatException ignored) {
            return -1;
        }
    }

    private static long measurePingMs() {
        long r = tcpPing("1.1.1.1", 443, 2500);
        if (r >= 0) return r;
        return tcpPing("8.8.8.8", 53, 2500);
    }

    private static long tcpPing(String host, int port, int timeoutMs) {
        long start = SystemClock.elapsedRealtime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            return Math.max(1, SystemClock.elapsedRealtime() - start);
        } catch (IOException e) {
            return -1;
        }
    }
}
