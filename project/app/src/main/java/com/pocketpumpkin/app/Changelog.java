package com.pocketpumpkin.app;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Automatically lists built-in version history and live GitHub Release changelogs. */
final class Changelog {
    private static final String PREF_LAST_SEEN = "lastSeenVersion";
    private static final long CACHE_TTL_MS = 10L * 60L * 1000L;

    private static volatile List<ReleaseEntry> cachedRemote;
    private static volatile long cachedAtMs = 0L;

    static final class ReleaseEntry {
        final String version;
        final String date;
        final String notes;
        final boolean fromGitHub;

        ReleaseEntry(String version, String date, String notes, boolean fromGitHub) {
            this.version = version;
            this.date = date;
            this.notes = notes;
            this.fromGitHub = fromGitHub;
        }
    }

    private static final ReleaseEntry[] LOCAL_ENTRIES = {
        new ReleaseEntry("v1.1.2", "Latest",
            "• New 5-tab bottom navigation bar (Home, Console, Players, World, Config)\n"
          + "• Reorganized every screen: added App & system, moved backups & gamerules to World, whitelist to Players, icon to Server config, and full profile migration to My servers\n"
          + "• Fixed Edit pumpkin.toml: manual edits now stick on Start (with Re-sync from Server config option)\n"
          + "• Fixed Server files: opens the active server profile folder and refreshes Files app roots on profile changes",
            false),
        new ReleaseEntry("v1.1.1", "2026-12-29",
            "• Automatic playit.gg agent claiming (one-tap browser Approve, no Secret Key copy/paste)\n"
          + "• Added quick Open playit.gg dashboard button in Join from anywhere\n"
          + "• Changelog fixes: Activity lifecycle guards, in-place refresh, richer merged notes, and exact version matching",
            false),
        new ReleaseEntry("v1.1", "2026-12-28",
            "• Visual MOTD Builder with live Minecraft § color & style preview\n"
          + "• Per-profile offline Player History Log (last seen, join counts, Clear history)\n"
          + "• 2×1 Home Screen Widget & Quick Settings tile for one-tap Start / Stop\n"
          + "• Optional Auto-Start on Reboot (OFF by default, crash-loop guard + OEM tip)\n"
          + "• Pure-Java QR Join Card (Bedrock one-tap link + Java toggle)\n"
          + "• Built-in .wasm Plugin Catalog Browser (SHA-256 verification)\n"
          + "• Automatic in-app Changelog viewer & What's New dialog", false),
        new ReleaseEntry("v1.0", "2026-12-28",
            "• In-app APK updater with browser fallback\n"
          + "• Full multi-profile export/import (excludes binary & Playit key)\n"
          + "• Multi-profile Files app roots\n"
          + "• Redacted Support Report & Storage breakdown / log cleanup\n"
          + "• PumpkinMC version pinning, rollback (pumpkin.prev) & idle auto-stop\n"
          + "• Quick gamerules dialog & notification settings shortcut\n"
          + "• Split MainActivity into 6 focused screen classes", false),
        new ReleaseEntry("v0.9", "2026-12",
            "• Moved Console onto Home under Start button (smooth scrollTo)\n"
          + "• Added sidebar Menu & dedicated My servers profile cards\n"
          + "• Connected in-app updater to danttyhg/PocketPumpkin", false),
        new ReleaseEntry("v0.8", "2026-12",
            "• First-time setup guide (Setup.java)\n"
          + "• Heat & low-battery protection (Guard.java)\n"
          + "• Plain-language crash explanations & join alerts\n"
          + "• Scheduled _auto backups while running", false),
        new ReleaseEntry("v0.7", "2026-12",
            "• Confirmed remote Java & Bedrock play via playit.gg\n"
          + "• Multi-server profiles, live sparkline graphs & Share invite sheet\n"
          + "• Console search/filters & safe pumpkin.toml editor\n"
          + "• Nether/End/spawn protection & auto-restart timer", false),
        new ReleaseEntry("v0.6", "2026-12",
            "• Backup export/import/delete with zip-slip validation\n"
          + "• Auto-backup on stop, view/sim distance sliders & chunk caching\n"
          + "• Color-coded console, quick chips, icon picker & .wasm plugins", false),
        new ReleaseEntry("v0.5", "2026-12",
            "• Dark slate theme (#0F1115 / #F97316) & live stats\n"
          + "• Bedrock NetherNet port & external IP configuration", false),
        new ReleaseEntry("v0.4", "2026-12",
            "• Bundled libplayitd.so (playit-agent v2.1.1) for remote tunneling", false),
        new ReleaseEntry("v0.1–v0.3", "2026-12",
            "• Initial PumpkinMC Android launcher, Console, Files, Backups & Player tools", false)
    };

    private Changelog() {}

    /** Shows "What's new" automatically once after upgrading to a newer version. */
    static void showIfUpdated(MainActivity ui) {
        if (ui.isFinishing() || ui.isDestroyed()) return;
        SharedPreferences g = ui.globalPrefs();
        String lastSeen = g.getString(PREF_LAST_SEEN, "");
        String current = MainActivity.APP_VERSION;
        if (current.equals(lastSeen)) return;
        g.edit().putString(PREF_LAST_SEEN, current).apply();
        // Skip popup on a brand-new install where the setup guide is about to run.
        if (lastSeen.isEmpty() && !g.getBoolean("setupDone", false)) return;
        ReleaseEntry entry = findEntryForVersion(current);
        new AlertDialog.Builder(ui)
            .setTitle("What's new in v" + current)
            .setMessage(entry.notes)
            .setPositiveButton("Awesome", null)
            .setNeutralButton("Full changelog", (d, w) -> showDialog(ui))
            .show();
    }

    /** Finds the built-in entry matching the given version string, falling back to the newest entry. */
    static ReleaseEntry findEntryForVersion(String version) {
        String key = normalizeVersion(version);
        for (ReleaseEntry entry : LOCAL_ENTRIES) {
            if (normalizeVersion(entry.version).equalsIgnoreCase(key)) {
                return entry;
            }
        }
        return LOCAL_ENTRIES[0];
    }

    /** Opens the full changelog dialog, refreshing GitHub Releases in place. */
    static void showDialog(MainActivity ui) {
        if (ui.isFinishing() || ui.isDestroyed()) return;
        List<ReleaseEntry> initial = new ArrayList<>();
        for (ReleaseEntry e : LOCAL_ENTRIES) initial.add(e);

        ScrollView scroll = new ScrollView(ui);
        LinearLayout root = new LinearLayout(ui);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));
        root.setBackgroundColor(MainActivity.CARD);
        scroll.addView(root);

        TextView subtitleView = new TextView(ui);
        subtitleView.setTextSize(11);
        subtitleView.setTextColor(MainActivity.TEXT_MUTED);
        subtitleView.setPadding(0, 0, 0, ui.dp(8));
        root.addView(subtitleView);

        LinearLayout entriesContainer = new LinearLayout(ui);
        entriesContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(entriesContainer);

        updateDialogContent(ui, subtitleView, entriesContainer, initial, "Checking GitHub Releases...");

        AlertDialog dialog = new AlertDialog.Builder(ui)
            .setTitle("Changelog")
            .setView(scroll)
            .setPositiveButton("Close", null)
            .create();
        dialog.show();

        ui.bgPool.execute(() -> {
            try {
                List<ReleaseEntry> remote = fetchRemote(MainActivity.UPDATE_REPO);
                if (!remote.isEmpty()) {
                    List<ReleaseEntry> merged = merge(remote, initial);
                    ui.handler.post(() -> {
                        if (ui.isFinishing() || ui.isDestroyed() || !dialog.isShowing()) return;
                        updateDialogContent(ui, subtitleView, entriesContainer, merged, "Synced from GitHub Releases");
                    });
                } else {
                    ui.handler.post(() -> {
                        if (ui.isFinishing() || ui.isDestroyed() || !dialog.isShowing()) return;
                        updateDialogContent(ui, subtitleView, entriesContainer, initial, "Built-in history (no GitHub releases yet)");
                    });
                }
            } catch (Throwable ignored) {
                ui.handler.post(() -> {
                    if (ui.isFinishing() || ui.isDestroyed() || !dialog.isShowing()) return;
                    updateDialogContent(ui, subtitleView, entriesContainer, initial, "Offline — showing built-in history");
                });
            }
        });
    }

    private static void updateDialogContent(MainActivity ui, TextView subtitleView,
                                            LinearLayout container, List<ReleaseEntry> entries,
                                            String subtitle) {
        subtitleView.setText(subtitle == null ? "" : subtitle);
        container.removeAllViews();

        for (ReleaseEntry e : entries) {
            LinearLayout card = new LinearLayout(ui);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));
            card.setBackground(ui.rounded(MainActivity.CARD_ALT, MainActivity.BORDER, 8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, ui.dp(8));

            TextView header = new TextView(ui);
            String badge = e.fromGitHub ? "  •  GitHub" : "";
            String date = e.date.isEmpty() ? "" : "  (" + e.date + ")";
            header.setText(e.version + date + badge);
            header.setTextSize(14);
            header.setTextColor(MainActivity.ACCENT);
            header.setTypeface(null, Typeface.BOLD);
            card.addView(header);

            TextView body = new TextView(ui);
            body.setText(e.notes.isEmpty() ? "No release notes provided." : e.notes);
            body.setTextSize(12);
            body.setTextColor(MainActivity.TEXT_MAIN);
            body.setPadding(0, ui.dp(4), 0, 0);
            body.setLineSpacing(ui.dp(2), 1.0f);
            card.addView(body);

            container.addView(card, lp);
        }
    }

    static List<ReleaseEntry> merge(List<ReleaseEntry> remote, List<ReleaseEntry> local) {
        List<ReleaseEntry> out = new ArrayList<>();
        // Keep matching remote entries unless their body is empty or only an auto-generated Full Changelog link.
        for (ReleaseEntry r : remote) {
            String rKey = normalizeVersion(r.version);
            ReleaseEntry matchedLocal = null;
            for (ReleaseEntry l : local) {
                if (normalizeVersion(l.version).equalsIgnoreCase(rKey)) {
                    matchedLocal = l;
                    break;
                }
            }
            if (matchedLocal != null && isStubNotes(r.notes) && !matchedLocal.notes.isEmpty()) {
                String date = r.date.isEmpty() ? matchedLocal.date : r.date;
                out.add(new ReleaseEntry(r.version, date, matchedLocal.notes, false));
            } else {
                out.add(r);
            }
        }
        // Add any local entries that aren't published on GitHub yet.
        for (ReleaseEntry l : local) {
            boolean dup = false;
            String lKey = normalizeVersion(l.version);
            for (ReleaseEntry r : remote) {
                if (normalizeVersion(r.version).equalsIgnoreCase(lKey)) {
                    dup = true;
                    break;
                }
            }
            if (!dup) out.add(l);
        }
        return out;
    }

    static boolean isStubNotes(String notes) {
        if (notes == null) return true;
        String trimmed = notes.trim();
        if (trimmed.isEmpty()) return true;
        String[] lines = trimmed.split("\\r?\\n");
        for (String line : lines) {
            String s = line.trim();
            if (s.isEmpty()) continue;
            if (!s.matches("(?i)^\\*\\*full changelog\\*\\*:.*$")) {
                return false;
            }
        }
        return true;
    }

    private static String normalizeVersion(String version) {
        if (version == null) return "";
        return version.trim().replaceFirst("^[vV]", "");
    }

    private static List<ReleaseEntry> fetchRemote(String repo) throws Exception {
        long now = System.currentTimeMillis();
        if (cachedRemote != null && now - cachedAtMs < CACHE_TTL_MS) {
            return cachedRemote;
        }
        String api = "https://api.github.com/repos/" + repo + "/releases?per_page=10";
        HttpURLConnection c = (HttpURLConnection) new URL(api).openConnection();
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", "PocketPumpkin/" + MainActivity.APP_VERSION);
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        try {
            if (c.getResponseCode() != 200) return new ArrayList<>();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                    if (out.size() > 512 * 1024) break;
                }
            }
            JSONArray arr = new JSONArray(new String(out.toByteArray(), StandardCharsets.UTF_8));
            List<ReleaseEntry> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || o.optBoolean("draft", false)) continue;
                String tag = o.optString("tag_name", "").trim();
                if (tag.isEmpty()) continue;
                String published = o.optString("published_at", "");
                String date = published.length() >= 10 ? published.substring(0, 10) : "";
                String body = o.optString("body", "").trim();
                list.add(new ReleaseEntry(tag, date, body, true));
            }
            cachedRemote = list;
            cachedAtMs = now;
            return list;
        } finally {
            c.disconnect();
        }
    }
}
