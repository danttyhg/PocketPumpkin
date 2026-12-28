package com.pocketpumpkin.app;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Checks a GitHub repository's latest Release tag against the installed versionName. */
final class Updates {
    private Updates() {}

    static final class ReleaseInfo {
        final String version;
        final String url;
        ReleaseInfo(String version, String url) {
            this.version = version;
            this.url = url;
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
            if (isNewer(remote, currentVersion)) return new ReleaseInfo(remote, htmlUrl);
            return null;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (c != null) c.disconnect();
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
