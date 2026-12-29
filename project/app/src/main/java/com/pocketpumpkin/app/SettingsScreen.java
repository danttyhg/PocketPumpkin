package com.pocketpumpkin.app;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;

/** Per-profile server configuration (gameplay, icon, performance, dimensions, and files). */
final class SettingsScreen {
    private SettingsScreen() {}

    static View build(MainActivity ui) {
        SharedPreferences p = ui.prefs();
        View view = ui.newPage("Profile: " + Profiles.active(ui).name + " • Applies on next start.");

        if (p.getBoolean("manualToml", false)) {
            LinearLayout manualBanner = ui.card();
            ui.page = manualBanner;
            ui.text("MANUAL PUMPKIN.TOML ACTIVE", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(2));
            ui.text("This server uses your exact pumpkin.toml on Start so hand-edited changes aren't overwritten.",
                12, MainActivity.TEXT_MUTED, false);
            ui.buttonOutlined("Open Edit pumpkin.toml", v -> ui.show(ui.tomlEditor));
            ui.buttonOutlined("Switch back to app sliders", v -> {
                ui.prefs().edit().putBoolean("manualToml", false).apply();
                ui.toast("App settings will sync to pumpkin.toml on next Start");
                ui.reloadForProfile();
                ui.show(ui.settings);
            });
            ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        }

        LinearLayout generalCard = ui.card();
        ui.page = generalCard;
        ui.text("GENERAL", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(6));
        ui.text("Server name", 13, MainActivity.TEXT_MUTED, false);
        ui.name = ui.field(p.getString("name", "My Pocket Server"), InputType.TYPE_CLASS_TEXT);
        ui.buttonOutlined("Visual MOTD Builder (colors & styles)", v -> MotdEditor.showDialog(ui));
        ui.text("Max players (1–50)", 13, MainActivity.TEXT_MUTED, false);
        ui.max = ui.field(String.valueOf(p.getInt("players", 8)), InputType.TYPE_CLASS_NUMBER);
        ui.text("Difficulty", 13, MainActivity.TEXT_MUTED, false);
        ui.difficulty = ui.spinner(ui.difficulties, p.getString("difficulty", "Normal"));
        ui.text("Game mode", 13, MainActivity.TEXT_MUTED, false);
        ui.mode = ui.spinner(ui.modes, p.getString("gamemode", "Survival"));

        // Server icon belongs with general server identity (moved from WorldScreen).
        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout iconCard = ui.card();
        ui.page = iconCard;
        ui.text("SERVER ICON (64×64 PNG)", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(6));
        LinearLayout iconRow = new LinearLayout(ui);
        iconRow.setOrientation(LinearLayout.HORIZONTAL);
        iconRow.setGravity(Gravity.CENTER_VERTICAL);
        iconCard.addView(iconRow);

        ui.iconPreview = new ImageView(ui);
        ui.iconPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable prevBg = new GradientDrawable();
        prevBg.setColor(MainActivity.TERM_BG);
        prevBg.setCornerRadius(ui.dp(12));
        prevBg.setStroke(ui.dp(1), MainActivity.BORDER);
        ui.iconPreview.setBackground(prevBg);
        LinearLayout.LayoutParams ipLp = new LinearLayout.LayoutParams(ui.dp(56), ui.dp(56));
        ipLp.setMargins(0, 0, ui.dp(12), 0);
        iconRow.addView(ui.iconPreview, ipLp);

        ui.iconStatus = new TextView(ui);
        ui.iconStatus.setTextSize(13);
        ui.iconStatus.setTextColor(MainActivity.TEXT_MUTED);
        iconRow.addView(ui.iconStatus, new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        ui.buttonOutlined("Pick icon from gallery", v -> ui.launchPickIcon());
        ui.buttonOutlined("Remove server icon", v -> {
            File iconFile = new File(ui.serverDir(), "icon.png");
            if (iconFile.exists() && iconFile.delete()) ui.toast("Server icon removed");
            else ui.toast("No custom icon set");
            refreshIconPreview(ui);
        });
        refreshIconPreview(ui);

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout perfCard = ui.card();
        ui.page = perfCard;
        ui.text("PERFORMANCE & NETWORK", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(6));
        int vd = Math.max(4, Math.min(16, p.getInt("viewDistance", 8)));
        ui.viewDistLabel = ui.text("View distance: " + vd + " chunks", 13, MainActivity.TEXT_MAIN, false);
        ui.viewDistBar = ui.makeSeekBar(4, 16, vd, val -> ui.viewDistLabel.setText("View distance: " + val + " chunks"));
        int sd = Math.max(4, Math.min(16, p.getInt("simDistance", 6)));
        ui.simDistLabel = ui.text("Simulation distance: " + sd + " chunks", 13, MainActivity.TEXT_MAIN, false);
        ui.simDistBar = ui.makeSeekBar(4, 16, sd, val -> ui.simDistLabel.setText("Simulation distance: " + val + " chunks"));
        ui.chunkCaching = ui.toggleSwitch("Bedrock chunk caching", p.getBoolean("chunkCaching", true));
        ui.onlineMode = ui.toggleSwitch("Verify player accounts (online mode)", p.getBoolean("onlineMode", true));

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout rulesCard = ui.card();
        ui.page = rulesCard;
        ui.text("DIMENSIONS & RULES", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.allowNether = ui.toggleSwitch("Allow Nether", p.getBoolean("allowNether", true));
        ui.allowEnd = ui.toggleSwitch("Allow End", p.getBoolean("allowEnd", true));
        int sp = Math.max(0, Math.min(64, p.getInt("spawnProtection", 16)));
        ui.spawnProtLabel = ui.text("Spawn protection radius: " + sp + " blocks", 13, MainActivity.TEXT_MAIN, false);
        ui.spawnProtBar = ui.makeSeekBar(0, 64, sp, val -> ui.spawnProtLabel.setText("Spawn protection radius: " + val + " blocks"));
        ui.pvp = ui.toggleSwitch("Players can hurt each other (PvP)", p.getBoolean("pvp", true));
        ui.hardcore = ui.toggleSwitch("Hardcore", p.getBoolean("hardcore", false));

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout stabilityCard = ui.card();
        ui.page = stabilityCard;
        ui.text("STABILITY & RESTARTS", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.restart = ui.toggleSwitch("Restart if the server crashes", p.getBoolean("restart", true));
        ui.text("Scheduled auto-restart", 13, MainActivity.TEXT_MUTED, false);
        int savedHours = p.getInt("restartHours", 0);
        String selRestart = ui.restartLabels[0];
        for (int i = 0; i < ui.restartValues.length; i++) if (ui.restartValues[i] == savedHours) selRestart = ui.restartLabels[i];
        ui.restartSchedule = ui.spinner(ui.restartLabels, selRestart);

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout filesCard = ui.card();
        ui.page = filesCard;
        ui.text("ADVANCED & FILES", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.buttonOutlined("Edit pumpkin.toml", v -> ui.show(ui.tomlEditor));
        ui.buttonOutlined("Open server files (" + Profiles.active(ui).name + ")", v -> ui.openFiles());

        return view;
    }

    static void refreshIconPreview(MainActivity ui) {
        if (ui.iconPreview == null || ui.iconStatus == null) return;
        File iconFile = new File(ui.serverDir(), "icon.png");
        if (iconFile.exists()) {
            Bitmap bmp = BitmapFactory.decodeFile(iconFile.getAbsolutePath());
            if (bmp != null) {
                ui.iconPreview.setImageBitmap(bmp);
                ui.iconStatus.setText("Custom icon active (icon.png)");
                return;
            }
        }
        ui.iconPreview.setImageResource(R.drawable.ic_pumpkin);
        ui.iconStatus.setText("Default Pumpkin icon");
    }
}
