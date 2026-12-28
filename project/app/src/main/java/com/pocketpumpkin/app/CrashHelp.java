package com.pocketpumpkin.app;

import java.util.Locale;

/** Turns the last lines of a failed run into advice a person can act on. */
final class CrashHelp {
    private CrashHelp() {}

    static String explain(String recentLog, int code) {
        String s = recentLog.toLowerCase(Locale.ROOT);
        if (has(s, "address already in use", "addrinuse", "address in use"))
            return "Another server is already using the port. Close other server apps, or restart your phone, then press Start.";
        if (has(s, "no space left", "enospc", "disk full"))
            return "Your phone is out of storage. Free some space (old backups take room), then press Start.";
        if (has(s, "unknownhost", "download failed", "download was cut off", "unable to resolve host"))
            return "The download did not finish. Check your internet, then press Start again.";
        if (has(s, "toml parse error", "failed to parse", "failed to deserialize", "invalid type:"))
            return "A settings file could not be read. If you edited pumpkin.toml, open Edit pumpkin.toml and tap Restore .bak.";
        if (has(s, "permission denied"))
            return "Android blocked a file. Restart your phone. If it happens again, use Update Pumpkin in World & backups.";
        if (has(s, "out of memory", "memory allocation") || code == 137)
            return "The server was shut down, most likely because memory ran low. Close other apps and lower View distance in Settings.";
        if (has(s, "corrupt"))
            return "Part of the world may be damaged. Restore your newest backup in World & backups.";
        if (has(s, "panicked", "segmentation fault") || code == 134 || code == 139)
            return "Pumpkin itself crashed. Try Update Pumpkin in World & backups. If it keeps happening, copy the console log and report it.";
        return "The server stopped unexpectedly (code " + code + "). Open the console and copy the log so it can be checked.";
    }

    private static boolean has(String text, String... needles) {
        for (String n : needles) if (text.contains(n)) return true;
        return false;
    }
}
