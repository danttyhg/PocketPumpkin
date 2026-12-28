package com.pocketpumpkin.app;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Guided playit.gg registration and connection wizard redirecting to playit.gg in the browser. */
final class PlayitSetup {
    private static final String URL_REGISTER = "https://playit.gg/account/login";
    private static final String URL_AGENTS = "https://playit.gg/manage/agents";
    private static final String URL_NEW_TUNNEL = "https://playit.gg/account/setup/new-tunnel";

    private PlayitSetup() {}

    static void openUrl(Context ctx, String url, MainActivity ui) {
        try {
            ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            ui.toast("No browser found. Visit: " + url);
        }
    }

    static void showWizard(MainActivity ui) {
        SharedPreferences p = ui.globalPrefs();

        ScrollView scroll = new ScrollView(ui);
        LinearLayout root = new LinearLayout(ui);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(10));
        root.setBackgroundColor(MainActivity.CARD);
        scroll.addView(root);

        addStepLabel(ui, root, "STEP 1 — PLAYIT.GG ACCOUNT");
        addBody(ui, root, "New to playit.gg? Create a free account first. Already have one? Jump straight to Agents to add your phone.");
        Button registerBtn = ui.makeButton("Create playit.gg account  ›", MainActivity.ACCENT, MainActivity.ACCENT,
            v -> openUrl(ui, URL_REGISTER, ui));
        registerBtn.setTextSize(13);
        addMarginView(ui, root, registerBtn, 4, 6);

        Button openAgents = ui.makeButton("Connect existing account (Agents)  ›", MainActivity.CARD_ALT, MainActivity.BORDER,
            v -> openUrl(ui, URL_AGENTS, ui));
        openAgents.setTextSize(13);
        addMarginView(ui, root, openAgents, 0, 12);

        addStepLabel(ui, root, "STEP 2 — AGENT SECRET KEY");
        addBody(ui, root, "Create an agent on playit.gg, copy its Secret Key, and paste it below. Never share this key publicly.");
        EditText keyInput = makeInput(ui, p.getString("playitKey", ""), "Paste SECRET_KEY here",
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        addMarginView(ui, root, keyInput, 4, 6);
        Button pasteBtn = ui.makeButton("Paste key from clipboard", MainActivity.CARD_ALT, MainActivity.BORDER, v -> {
            ClipboardManager cm = (ClipboardManager) ui.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()) {
                ClipData clip = cm.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0 && clip.getItemAt(0).getText() != null) {
                    keyInput.setText(clip.getItemAt(0).getText().toString().trim());
                    ui.toast("Key pasted");
                    return;
                }
            }
            ui.toast("Clipboard is empty");
        });
        pasteBtn.setTextSize(12);
        addMarginView(ui, root, pasteBtn, 0, 12);

        addStepLabel(ui, root, "STEP 3 — CREATE TUNNELS (OPTIONAL)");
        addBody(ui, root, "Add a Minecraft Java tunnel (port 25565) and/or Bedrock UDP tunnel (port 19132), then enter the public addresses.");
        Button openTunnel = ui.makeButton("Open playit.gg New Tunnel page  ›", MainActivity.CARD_ALT, MainActivity.BORDER,
            v -> openUrl(ui, URL_NEW_TUNNEL, ui));
        openTunnel.setTextSize(13);
        addMarginView(ui, root, openTunnel, 4, 8);

        EditText javaInput = makeInput(ui, p.getString("publicAddress", ""), "Java address (e.g. name.tun.ply.gg)",
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        addMarginView(ui, root, javaInput, 2, 6);

        EditText bedInput = makeInput(ui, p.getString("bedrockAddress", ""), "Bedrock address (optional)",
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        addMarginView(ui, root, bedInput, 2, 6);

        EditText portInput = makeInput(ui, String.valueOf(p.getInt("bedrockPort", 19132)), "Bedrock port (19132)",
            InputType.TYPE_CLASS_NUMBER);
        addMarginView(ui, root, portInput, 2, 4);

        new AlertDialog.Builder(ui)
            .setTitle("Tunnel connection — playit.gg Wizard")
            .setView(scroll)
            .setPositiveButton("Save & enable", (d, w) -> {
                String key = keyInput.getText().toString().trim();
                String javaAddr = javaInput.getText().toString().trim();
                String bedAddr = bedInput.getText().toString().trim();
                int bPort;
                try { bPort = Integer.parseInt(portInput.getText().toString().trim()); }
                catch (NumberFormatException e) { bPort = 19132; }
                if (bPort < 1024 || bPort > 65535) bPort = 19132;

                boolean enable = !key.isEmpty();
                p.edit()
                    .putBoolean("tunnel", enable)
                    .putString("playitKey", key)
                    .putString("publicAddress", javaAddr)
                    .putString("bedrockAddress", bedAddr)
                    .putInt("bedrockPort", bPort)
                    .apply();

                if (ui.tunnelOn != null) ui.tunnelOn.setChecked(enable);
                if (ui.playitKey != null) ui.playitKey.setText(key);
                if (ui.playitAddress != null) ui.playitAddress.setText(javaAddr);
                if (ui.bedrockAddress != null) ui.bedrockAddress.setText(bedAddr);
                if (ui.bedrockPort != null) ui.bedrockPort.setText(String.valueOf(bPort));

                ui.toast(enable
                    ? "Tunnel connection enabled — start your server to connect"
                    : "Saved (add a Secret Key to enable playit.gg)");
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private static void addStepLabel(MainActivity ui, LinearLayout parent, String text) {
        TextView tv = new TextView(ui);
        tv.setText(text);
        tv.setTextSize(11);
        tv.setTextColor(MainActivity.ACCENT);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, ui.dp(4), 0, ui.dp(2));
        parent.addView(tv);
    }

    private static void addBody(MainActivity ui, LinearLayout parent, String text) {
        TextView tv = new TextView(ui);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setTextColor(MainActivity.TEXT_MUTED);
        tv.setPadding(0, 0, 0, ui.dp(4));
        parent.addView(tv);
    }

    private static EditText makeInput(MainActivity ui, String value, String hint, int type) {
        EditText et = new EditText(ui);
        et.setText(value);
        et.setHint(hint);
        et.setHintTextColor(MainActivity.TEXT_MUTED);
        et.setTextColor(MainActivity.TEXT_MAIN);
        et.setTextSize(13);
        et.setInputType(type);
        et.setSingleLine(true);
        et.setBackground(ui.rounded(MainActivity.CARD_ALT, MainActivity.BORDER, 8));
        et.setPadding(ui.dp(12), ui.dp(9), ui.dp(12), ui.dp(9));
        return et;
    }

    private static void addMarginView(MainActivity ui, LinearLayout parent, android.view.View v, int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, ui.dp(topDp), 0, ui.dp(bottomDp));
        parent.addView(v, lp);
    }
}
