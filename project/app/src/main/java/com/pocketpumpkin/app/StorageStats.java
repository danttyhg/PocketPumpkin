package com.pocketpumpkin.app;

import java.io.File;

/** Computes disk usage breakdown for a server profile and clears old logs safely. */
final class StorageStats {
    private StorageStats() {}

    static final class Breakdown {
        final long worldBytes;
        final long backupBytes;
        final long pluginBytes;
        final long otherBytes;

        Breakdown(long worldBytes, long backupBytes, long pluginBytes, long otherBytes) {
            this.worldBytes = worldBytes;
            this.backupBytes = backupBytes;
            this.pluginBytes = pluginBytes;
            this.otherBytes = otherBytes;
        }

        long totalBytes() {
            return worldBytes + backupBytes + pluginBytes + otherBytes;
        }

        String summary() {
            return "Total: " + Worlds.formatSize(totalBytes())
                + "\nWorlds: " + Worlds.formatSize(worldBytes)
                + "  •  Backups: " + Worlds.formatSize(backupBytes)
                + "\nPlugins: " + Worlds.formatSize(pluginBytes)
                + "  •  Other/Logs: " + Worlds.formatSize(otherBytes);
        }
    }

    static Breakdown measure(File profileDir) {
        long world = 0, backups = 0, plugins = 0, other = 0;
        File[] children = profileDir.listFiles();
        if (children != null) {
            for (File f : children) {
                String name = f.getName();
                if (name.startsWith("pumpkin") && !name.endsWith(".toml")) continue;
                long size = sizeOf(f);
                if (f.isDirectory() && name.startsWith("world")) world += size;
                else if (name.equals("backups")) backups += size;
                else if (name.equals("plugins")) plugins += size;
                else other += size;
            }
        }
        return new Breakdown(world, backups, plugins, other);
    }

    /** Deletes .log and .gz files inside the profile's logs/ folder, returning bytes freed. */
    static long clearOldLogs(File profileDir) {
        long freed = 0;
        File logsDir = new File(profileDir, "logs");
        File[] files = logsDir.listFiles();
        if (files != null) {
            for (File f : files) {
                String n = f.getName();
                if (f.isFile() && (n.endsWith(".log") || n.endsWith(".log.gz") || n.endsWith(".gz"))) {
                    long len = f.length();
                    if (f.delete()) freed += len;
                }
            }
        }
        return freed;
    }

    private static long sizeOf(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long sum = 0;
        File[] children = f.listFiles();
        if (children != null) for (File child : children) sum += sizeOf(child);
        return sum;
    }
}
