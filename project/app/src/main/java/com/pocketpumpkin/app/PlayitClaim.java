package com.pocketpumpkin.app;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Automates playit.gg agent claiming via the official /claim/setup and /claim/exchange API
 * so users only tap Approve in the browser instead of copying a Secret Key manually.
 */
final class PlayitClaim {
    private static final String API_SETUP = "https://api.playit.gg/claim/setup";
    private static final String API_EXCHANGE = "https://api.playit.gg/claim/exchange";
    private static final String CLAIM_BASE_URL = "https://playit.gg/claim/";
    private static final String AGENT_VERSION = "playit 2.1.1";
    private static final int MAX_POLLS = 150; // ~5 minutes at 2s intervals
    private static final long POLL_INTERVAL_MS = 2000L;

    private PlayitClaim() {}

    static void start(MainActivity ui) {
        String code = generateCode();
        String claimUrl = CLAIM_BASE_URL + code;
        AtomicBoolean cancelled = new AtomicBoolean(false);

        LinearLayout layout = new LinearLayout(ui);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(ui.dp(20), ui.dp(14), ui.dp(20), ui.dp(8));

        TextView statusText = new TextView(ui);
        statusText.setText("Opening playit.gg in your browser…\nSign in and tap Approve to link this phone automatically.");
        statusText.setTextSize(14);
        statusText.setTextColor(MainActivity.TEXT_MAIN);
        layout.addView(statusText);

        TextView codeText = new TextView(ui);
        codeText.setText("Claim code: " + code);
        codeText.setTextSize(13);
        codeText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        codeText.setTextColor(MainActivity.ACCENT);
        codeText.setPadding(0, ui.dp(12), 0, ui.dp(4));
        layout.addView(codeText);

        TextView noteText = new TextView(ui);
        noteText.setText("No need to copy a Secret Key—Pocket Pumpkin will save it as soon as you approve.");
        noteText.setTextSize(12);
        noteText.setTextColor(MainActivity.TEXT_MUTED);
        noteText.setPadding(0, ui.dp(4), 0, 0);
        layout.addView(noteText);

        AlertDialog dialog = new AlertDialog.Builder(ui)
            .setTitle("Connect playit.gg")
            .setView(layout)
            .setPositiveButton("Open link", null)
            .setNeutralButton("Copy link", null)
            .setNegativeButton("Cancel", (d, w) -> cancelled.set(true))
            .setOnCancelListener(d -> cancelled.set(true))
            .create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> openBrowser(ui, claimUrl));
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) ui.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("playit.gg claim link", claimUrl));
                ui.toast("Claim link copied");
            }
        });

        openBrowser(ui, claimUrl);

        new Thread(() -> runClaimLoop(ui, dialog, statusText, code, cancelled), "playit-claim").start();
    }

    private static void runClaimLoop(MainActivity ui, AlertDialog dialog, TextView statusText,
                                     String code, AtomicBoolean cancelled) {
        try {
            JSONObject setupPayload = new JSONObject();
            setupPayload.put("code", code);
            setupPayload.put("agent_type", "assignable");
            setupPayload.put("version", AGENT_VERSION);
            String setupBody = setupPayload.toString();

            for (int i = 0; i < MAX_POLLS && !cancelled.get(); i++) {
                if (ui.isFinishing() || ui.isDestroyed()) return;

                try {
                    String raw = postJson(API_SETUP, setupBody);
                    String state = extractState(raw);
                    if ("WaitingForUserVisit".equals(state)) {
                        updateStatus(ui, statusText, "Waiting for you to open the playit.gg link in your browser…");
                    } else if ("WaitingForUser".equals(state)) {
                        updateStatus(ui, statusText, "Link opened! Tap Approve / Continue in playit.gg…");
                    } else if ("UserAccepted".equals(state)) {
                        updateStatus(ui, statusText, "Approved! Saving agent secret key…");
                        exchangeAndSave(ui, dialog, statusText, code, cancelled);
                        return;
                    } else if ("UserRejected".equals(state)) {
                        finishWithError(ui, dialog, "Claim was rejected on playit.gg.");
                        return;
                    }
                } catch (IOException | JSONException ignored) {
                    updateStatus(ui, statusText, "Waiting for playit.gg response… (retrying)");
                }

                try {
                    Thread.sleep(POLL_INTERVAL_MS);
                } catch (InterruptedException e) {
                    return;
                }
            }

            if (!cancelled.get()) {
                finishWithError(ui, dialog, "Claim timed out. Please try again.");
            }
        } catch (JSONException e) {
            finishWithError(ui, dialog, "Could not prepare playit.gg request.");
        }
    }

    private static void exchangeAndSave(MainActivity ui, AlertDialog dialog, TextView statusText,
                                        String code, AtomicBoolean cancelled) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("code", code);
            String raw = postJson(API_EXCHANGE, payload.toString());
            JSONObject json = new JSONObject(raw);
            JSONObject data = json.optJSONObject("data");
            String secretKey = data != null ? data.optString("secret_key", "") : json.optString("secret_key", "");
            if (secretKey.isEmpty()) {
                finishWithError(ui, dialog, "playit.gg did not return a secret key.");
                return;
            }
            if (cancelled.get()) return;

            ui.runOnUiThread(() -> {
                if (ui.isFinishing() || ui.isDestroyed()) return;
                ui.globalPrefs().edit()
                    .putBoolean("tunnel", true)
                    .putString("playitKey", secretKey)
                    .apply();
                if (ui.tunnelOn != null) ui.tunnelOn.setChecked(true);
                if (ui.playitKey != null) ui.playitKey.setText(secretKey);
                if (dialog.isShowing()) dialog.dismiss();
                ui.toast("playit.gg connected! Add your tunnel on playit.gg and enter the address below.");
            });
        } catch (IOException | JSONException e) {
            if (!cancelled.get()) {
                finishWithError(ui, dialog, "Could not finish linking: " + e.getMessage());
            }
        }
    }

    private static String extractState(String raw) throws JSONException {
        JSONObject json = new JSONObject(raw);
        Object data = json.opt("data");
        return data != null ? String.valueOf(data) : "";
    }

    private static void updateStatus(MainActivity ui, TextView statusText, String message) {
        ui.runOnUiThread(() -> {
            if (ui.isFinishing() || ui.isDestroyed()) return;
            statusText.setText(message);
        });
    }

    private static void finishWithError(MainActivity ui, AlertDialog dialog, String message) {
        ui.runOnUiThread(() -> {
            if (ui.isFinishing() || ui.isDestroyed()) return;
            if (dialog.isShowing()) dialog.dismiss();
            ui.toast(message);
        });
    }

    private static void openBrowser(MainActivity ui, String url) {
        try {
            ui.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            ui.toast("No browser found. Open: " + url);
        }
    }

    private static String generateCode() {
        byte[] bytes = new byte[5];
        new SecureRandom().nextBytes(bytes);
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private static String postJson(String endpoint, String jsonBody) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            byte[] out = jsonBody.getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(out);
            }
            int code = conn.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            if (stream == null) throw new IOException("HTTP " + code);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
            }
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code + ": " + sb);
            }
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }
}
