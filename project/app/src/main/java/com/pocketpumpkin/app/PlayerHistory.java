package com.pocketpumpkin.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Tracks per-profile player join counts and last-seen timestamps in player_history.json. */
final class PlayerHistory {
    private static final String FILE_NAME = "player_history.json";
    private static final int MAX_ENTRIES = 200;

    static final class Entry {
        final String name;
        int joins;
        long firstSeenMs;
        long lastSeenMs;

        Entry(String name, int joins, long firstSeenMs, long lastSeenMs) {
            this.name = name;
            this.joins = joins;
            this.firstSeenMs = firstSeenMs;
            this.lastSeenMs = lastSeenMs;
        }
    }

    private PlayerHistory() {}

    static File historyFile(File profileDir) {
        return new File(profileDir, FILE_NAME);
    }

    static synchronized void recordJoin(File profileDir, String playerName) {
        if (profileDir == null || playerName == null) return;
        String clean = playerName.trim();
        if (clean.isEmpty()) return;
        long now = System.currentTimeMillis();
        List<Entry> list = load(profileDir);
        Entry found = null;
        for (Entry e : list) {
            if (e.name.equalsIgnoreCase(clean)) {
                found = e;
                break;
            }
        }
        if (found != null) {
            found.joins++;
            found.lastSeenMs = now;
        } else {
            list.add(new Entry(clean, 1, now, now));
        }
        sortAndTrim(list);
        save(profileDir, list);
    }

    static synchronized List<Entry> load(File profileDir) {
        List<Entry> out = new ArrayList<>();
        if (profileDir == null) return out;
        File f = historyFile(profileDir);
        if (!f.exists()) return out;
        try {
            String raw = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("name", "").trim();
                if (name.isEmpty()) continue;
                int joins = Math.max(1, o.optInt("joins", 1));
                long first = o.optLong("firstSeenMs", 0L);
                long last = o.optLong("lastSeenMs", first);
                out.add(new Entry(name, joins, first, last));
            }
        } catch (Throwable ignored) {}
        sortAndTrim(out);
        return out;
    }

    static synchronized List<Entry> offlineOnly(File profileDir, List<String> onlinePlayers) {
        List<Entry> all = load(profileDir);
        List<Entry> out = new ArrayList<>();
        for (Entry e : all) {
            boolean online = false;
            for (String p : onlinePlayers) {
                if (p.equalsIgnoreCase(e.name)) { online = true; break; }
            }
            if (!online) out.add(e);
        }
        return out;
    }

    static synchronized void clear(File profileDir) {
        if (profileDir == null) return;
        File f = historyFile(profileDir);
        if (f.exists()) f.delete();
    }

    static String formatRelative(long timestampMs) {
        if (timestampMs <= 0L) return "unknown";
        long diffSec = Math.max(0L, (System.currentTimeMillis() - timestampMs) / 1000L);
        if (diffSec < 60L) return "just now";
        long min = diffSec / 60L;
        if (min < 60L) return min + "m ago";
        long hr = min / 60L;
        if (hr < 24L) return hr + "h ago";
        long days = hr / 24L;
        if (days < 30L) return days + "d ago";
        return (days / 30L) + "mo ago";
    }

    private static void sortAndTrim(List<Entry> list) {
        Collections.sort(list, (a, b) -> Long.compare(b.lastSeenMs, a.lastSeenMs));
        while (list.size() > MAX_ENTRIES) {
            list.remove(list.size() - 1);
        }
    }

    private static void save(File profileDir, List<Entry> list) {
        try {
            profileDir.mkdirs();
            JSONArray arr = new JSONArray();
            for (Entry e : list) {
                JSONObject o = new JSONObject();
                o.put("name", e.name);
                o.put("joins", e.joins);
                o.put("firstSeenMs", e.firstSeenMs);
                o.put("lastSeenMs", e.lastSeenMs);
                arr.put(o);
            }
            File f = historyFile(profileDir);
            Files.write(f.toPath(), arr.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {}
    }
}
