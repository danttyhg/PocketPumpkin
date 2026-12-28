package com.pocketpumpkin.app;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/** Fetches a lightweight curated .wasm plugin catalog from GitHub and installs safely. */
final class PluginCatalog {
    static final String CATALOG_URL =
        "https://raw.githubusercontent.com/danttyhg/PocketPumpkin/main/plugins.json";
    private static final long MAX_PLUGIN_BYTES = 50L * 1024L * 1024L;
    private static final long CACHE_TTL_MS = 10L * 60L * 1000L;

    private static volatile List<Item> cachedItems;
    private static volatile long cachedAtMs = 0L;

    static final class Item {
        final String name;
        final String description;
        final String author;
        final String version;
        final String url;
        final String sha256;

        Item(String name, String description, String author, String version, String url, String sha256) {
            this.name = name;
            this.description = description;
            this.author = author;
            this.version = version;
            this.url = url;
            this.sha256 = sha256;
        }

        String fileName() {
            String safe = name.replaceAll("[^A-Za-z0-9._-]", "_");
            if (safe.isEmpty()) safe = "plugin";
            return safe.endsWith(".wasm") ? safe : safe + ".wasm";
        }
    }

    private PluginCatalog() {}

    static List<Item> fetch() throws Exception {
        long now = System.currentTimeMillis();
        if (cachedItems != null && now - cachedAtMs < CACHE_TTL_MS) {
            return cachedItems;
        }
        HttpURLConnection c = (HttpURLConnection) new URL(CATALOG_URL).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        try {
            int code = c.getResponseCode();
            if (code == 404) {
                throw new IOException("No plugin catalog published yet at plugins.json.");
            }
            if (code != 200) {
                throw new IOException("Catalog unavailable (HTTP " + code + ").");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                    if (out.size() > 1024 * 1024) throw new IOException("Catalog file too large.");
                }
            }
            String json = new String(out.toByteArray(), StandardCharsets.UTF_8).trim();
            JSONArray arr = json.startsWith("[")
                ? new JSONArray(json)
                : new JSONObject(json).optJSONArray("plugins");
            List<Item> list = new ArrayList<>();
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String name = o.optString("name", "").trim();
                    String url = o.optString("url", "").trim();
                    if (name.isEmpty() || url.isEmpty() || !url.startsWith("https://")) continue;
                    list.add(new Item(
                        name,
                        o.optString("description", "").trim(),
                        o.optString("author", "").trim(),
                        o.optString("version", "").trim(),
                        url,
                        o.optString("sha256", "").trim().toLowerCase()
                    ));
                }
            }
            cachedItems = list;
            cachedAtMs = now;
            return list;
        } finally {
            c.disconnect();
        }
    }

    static void downloadAndInstall(Item item, File pluginsDir) throws Exception {
        pluginsDir.mkdirs();
        File target = new File(pluginsDir, item.fileName());
        File part = new File(pluginsDir, item.fileName() + ".part");
        HttpURLConnection c = (HttpURLConnection) new URL(item.url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        MessageDigest sha = item.sha256.isEmpty() ? null : MessageDigest.getInstance("SHA-256");
        long total = 0;
        try {
            int code = c.getResponseCode();
            if (code != 200) {
                throw new IOException("Download failed (HTTP " + code + ").");
            }
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(part)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) != -1) {
                    total += n;
                    if (total > MAX_PLUGIN_BYTES) {
                        throw new IOException("Plugin exceeds 50 MB safety limit.");
                    }
                    out.write(buf, 0, n);
                    if (sha != null) sha.update(buf, 0, n);
                }
            }
            if (total == 0) {
                throw new IOException("Downloaded plugin file was empty.");
            }
            if (sha != null) {
                String actual = hex(sha.digest());
                if (!actual.equals(item.sha256)) {
                    throw new IOException("Checksum mismatch — download rejected for safety.");
                }
            }
            if (target.exists()) target.delete();
            if (!part.renameTo(target)) {
                throw new IOException("Could not save plugin file.");
            }
        } catch (Exception e) {
            part.delete();
            throw e;
        } finally {
            c.disconnect();
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format("%02x", b & 0xFF));
        return sb.toString();
    }

    static void showBrowser(MainActivity ui) {
        ui.toast("Loading plugin catalog...");
        ui.bgPool.execute(() -> {
            try {
                List<Item> items = fetch();
                ui.handler.post(() -> showCatalogDialog(ui, items));
            } catch (Exception e) {
                String msg = e.getMessage() == null ? "Check your internet connection." : e.getMessage();
                ui.handler.post(() -> new AlertDialog.Builder(ui)
                    .setTitle("Plugin Catalog")
                    .setMessage("Could not load catalog.\n\n" + msg)
                    .setPositiveButton("OK", null)
                    .show());
            }
        });
    }

    private static void showCatalogDialog(MainActivity ui, List<Item> items) {
        if (items.isEmpty()) {
            new AlertDialog.Builder(ui)
                .setTitle("Plugin Catalog")
                .setMessage("The curated catalog is currently empty. You can still install local .wasm files from your phone.")
                .setPositiveButton("OK", null)
                .show();
            return;
        }
        ScrollView scroll = new ScrollView(ui);
        LinearLayout list = new LinearLayout(ui);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));
        list.setBackgroundColor(MainActivity.CARD);
        scroll.addView(list);

        for (Item item : items) {
            LinearLayout row = new LinearLayout(ui);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));
            row.setBackground(ui.rounded(MainActivity.CARD_ALT, MainActivity.BORDER, 8));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(0, 0, 0, ui.dp(8));

            TextView title = new TextView(ui);
            String ver = item.version.isEmpty() ? "" : "  v" + item.version;
            title.setText(item.name + ver);
            title.setTextSize(14);
            title.setTextColor(MainActivity.TEXT_MAIN);
            title.setTypeface(null, Typeface.BOLD);
            row.addView(title);

            if (!item.description.isEmpty()) {
                TextView desc = new TextView(ui);
                desc.setText(item.description);
                desc.setTextSize(12);
                desc.setTextColor(MainActivity.TEXT_MUTED);
                desc.setPadding(0, ui.dp(2), 0, ui.dp(4));
                row.addView(desc);
            }

            if (!item.author.isEmpty()) {
                TextView auth = new TextView(ui);
                auth.setText("By " + item.author + (item.sha256.isEmpty() ? "" : " • SHA-256 verified"));
                auth.setTextSize(11);
                auth.setTextColor(MainActivity.CYAN);
                auth.setPadding(0, 0, 0, ui.dp(6));
                row.addView(auth);
            }

            Button install = ui.makeButton("Install " + item.fileName(), MainActivity.GREEN, MainActivity.GREEN, v -> {
                ui.toast("Downloading " + item.name + "...");
                File dir = new File(ui.serverDir(), "plugins");
                ui.bgPool.execute(() -> {
                    try {
                        downloadAndInstall(item, dir);
                        ui.handler.post(() -> {
                            ui.toast("Installed " + item.fileName() + " — restart server to load");
                            PluginsScreen.refresh(ui);
                        });
                    } catch (Exception e) {
                        ui.handler.post(() -> ui.toast("Install failed: " + e.getMessage()));
                    }
                });
            });
            install.setTextSize(12);
            row.addView(install);
            list.addView(row, rlp);
        }

        new AlertDialog.Builder(ui)
            .setTitle("Browse .wasm Plugins")
            .setView(scroll)
            .setNegativeButton("Close", null)
            .show();
    }
}
