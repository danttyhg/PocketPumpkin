package com.pocketpumpkin.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Checks a GitHub repository's latest Release tag against the installed versionName and can download the APK. */
final class Updates {
    private Updates() {}

    static final class ReleaseInfo {
        final String version;
        final String url;
        final String apkUrl;
        final long apkSize;

        ReleaseInfo(String version, String url, String apkUrl, long apkSize) {
            this.version = version;
            this.url = url;
            this.apkUrl = apkUrl;
            this.apkSize = apkSize;
        }
    }

    static ReleaseInfo check(String repo, String currentVersion) {
        if (repo == null) return null;
        String cleanRepo = repo.trim().replace("https://github.com/", "").replaceAll("^/+|/+$", "");
        if (!cleanRepo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) return null;
        HttpURLConnection c = null;
        try {
            URL url = new URL("https://api.github.com/repos/" + cleanRepo + "/releases/latest");
            c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("User-Agent", "PocketPumpkin");
            if (c.getResponseCode() != 200) return null;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
            }
            JSONObject obj = new JSONObject(sb.toString());
            String tag = obj.optString("tag_name", "").trim();
            String htmlUrl = obj.optString("html_url", "https://github.com/" + cleanRepo + "/releases");
            if (tag.isEmpty()) return null;
            String remote = tag.replaceFirst("^[vV]", "");
            if (!isNewer(remote, currentVersion)) return null;

            String apkUrl = "";
            long apkSize = -1;
            JSONArray assets = obj.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null) continue;
                    String name = asset.optString("name", "").toLowerCase();
                    if (name.endsWith(".apk")) {
                        apkUrl = asset.optString("browser_download_url", "");
                        apkSize = asset.optLong("size", -1);
                        break;
                    }
                }
            }
            return new ReleaseInfo(remote, htmlUrl, apkUrl, apkSize);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    static void downloadApk(String apkUrl, File target) throws IOException {
        File part = new File(target.getPath() + ".part");
        HttpURLConnection c = (HttpURLConnection) new URL(apkUrl).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "PocketPumpkin");
        try {
            if (c.getResponseCode() != 200) {
                throw new IOException("HTTP " + c.getResponseCode());
            }
            long total = c.getContentLengthLong(), done = 0;
            try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(part)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                    done += n;
                }
            }
            if (total > 0 && done != total) {
                part.delete();
                throw new IOException("Download was incomplete");
            }
            if (!part.renameTo(target)) {
                part.delete();
                throw new IOException("Could not save APK");
            }
        } catch (IOException e) {
            part.delete();
            throw e;
        } finally {
            c.disconnect();
        }
    }

    private static boolean isNewer(String remote, String local) {
        String[] r = remote.split("\\.");
        String[] l = local.split("\\.");
        int n = Math.max(r.length, l.length);
        for (int i = 0; i < n; i++) {
            int rv = parsePart(i < r.length ? r[i] : "0");
            int lv = parsePart(i < l.length ? l[i] : "0");
            if (rv != lv) return rv > lv;
        }
        return false;
    }

    private static int parsePart(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); }
        catch (NumberFormatException e) { return 0; }
    }
}
