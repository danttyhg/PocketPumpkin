package com.pocketpumpkin.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;
import java.util.ArrayList;
import android.widget.ImageButton;
import android.widget.FrameLayout;
import android.view.inputmethod.InputMethodManager;
import android.text.TextUtils;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.Drawable;
import android.content.res.ColorStateList;
import java.util.concurrent.Executors;

/** Extracted UI screen from MainActivity for cleaner architecture and Graphify indexing. */
final class SettingsScreen {
    private SettingsScreen() {}

    static View build(MainActivity ui) {
        SharedPreferences p = ui.prefs();
        View view = ui.newPage("Profile: " + Profiles.active(ui).name + " • Applies on next start.");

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
        ui.text("WORLD & DIMENSIONS", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.allowNether = ui.toggleSwitch("Allow Nether", p.getBoolean("allowNether", true));
        ui.allowEnd = ui.toggleSwitch("Allow End", p.getBoolean("allowEnd", true));
        int sp = Math.max(0, Math.min(64, p.getInt("spawnProtection", 16)));
        ui.spawnProtLabel = ui.text("Spawn protection radius: " + sp + " blocks", 13, MainActivity.TEXT_MAIN, false);
        ui.spawnProtBar = ui.makeSeekBar(0, 64, sp, val -> ui.spawnProtLabel.setText("Spawn protection radius: " + val + " blocks"));
        ui.pvp = ui.toggleSwitch("Players can hurt each other (PvP)", p.getBoolean("pvp", true));
        ui.hardcore = ui.toggleSwitch("Hardcore", p.getBoolean("hardcore", false));
        ui.friendsOnly = ui.toggleSwitch("Only friends on my list can join", p.getBoolean("friendsOnly", false));

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout safetyCard = ui.card();
        ui.page = safetyCard;
        ui.text("SAFETY, BACKUPS & SCHEDULE", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.restart = ui.toggleSwitch("Restart if the server crashes", p.getBoolean("restart", true));

        ui.text("Scheduled auto-restart", 13, MainActivity.TEXT_MUTED, false);
        int savedHours = p.getInt("restartHours", 0);
        String selRestart = ui.restartLabels[0];
        for (int i = 0; i < ui.restartValues.length; i++) if (ui.restartValues[i] == savedHours) selRestart = ui.restartLabels[i];
        ui.restartSchedule = ui.spinner(ui.restartLabels, selRestart);

        ui.autoBackup = ui.toggleSwitch("Auto-backup world when server stops (optional)", p.getBoolean("autoBackup", false));
        ui.text("Backup retention", 13, MainActivity.TEXT_MUTED, false);
        int savedKeep = p.getInt("backupKeep", 5);
        String selKeep = ui.keepLabels[1];
        for (int i = 0; i < ui.keepValues.length; i++) if (ui.keepValues[i] == savedKeep) selKeep = ui.keepLabels[i];
        ui.backupKeep = ui.spinner(ui.keepLabels, selKeep);

        ui.autoStartBoot = ui.toggleSwitch("Auto-start active server after phone reboot", ui.globalPrefs().getBoolean(BootReceiver.PREF_KEY, false));
        ui.text("Tip: Xiaomi (MIUI/HyperOS) and Infinix (XOS/HiOS) may also require enabling OS Autostart in addition to Unrestricted battery.", 11, MainActivity.TEXT_MUTED, false);
        ui.buttonOutlined("Open phone battery settings (set Unrestricted)", v -> ui.openBatterySettings());
        ui.telemetry = ui.toggleSwitch("Send anonymous usage data to Pumpkin", p.getBoolean("telemetry", false));

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout guardCard = ui.card();
        ui.page = guardCard;
        ui.text("PROTECTION & ALERTS (ALL PROFILES)", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        SharedPreferences g = ui.globalPrefs();
        ui.text("Overheat protection (battery temperature)", 13, MainActivity.TEXT_MUTED, false);
        ui.heatLimit = ui.spinner(ui.heatLabels, MainActivity.labelFor(ui.heatLabels, ui.heatValues, g.getInt("heatLimit", 45)));
        ui.text("Low battery protection (when not charging)", 13, MainActivity.TEXT_MUTED, false);
        ui.batteryLimit = ui.spinner(ui.lowLabels, MainActivity.labelFor(ui.lowLabels, ui.lowValues, g.getInt("batteryLimit", 15)));
        ui.text("Back up while running (keeps the newest 5)", 13, MainActivity.TEXT_MUTED, false);
        ui.backupEvery = ui.spinner(ui.everyLabels, MainActivity.labelFor(ui.everyLabels, ui.everyValues, g.getInt("backupHours", 0)));
        ui.text("Idle auto-stop (no players online)", 13, MainActivity.TEXT_MUTED, false);
        ui.idleStop = ui.spinner(ui.idleLabels, MainActivity.labelFor(ui.idleLabels, ui.idleValues, g.getInt("idleStopMinutes", 0)));
        ui.joinAlerts = ui.toggleSwitch("Notify me when a player joins", g.getBoolean("joinAlerts", true));
        ui.buttonOutlined("Open notification settings", v -> ui.openNotificationSettings());
        ui.buttonOutlined("Quick gamerules", v -> ui.showGamerulesDialog());

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout updateCard = ui.card();
        ui.page = updateCard;
        ui.text("APP UPDATES", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.text("Version " + MainActivity.APP_VERSION + ". New versions are checked for automatically.", 13, MainActivity.TEXT_MUTED, false);
        ui.buttonOutlined("Check for updates now", v -> ui.checkForUpdates(true));
        ui.buttonOutlined("View changelog (all versions)", v -> Changelog.showDialog(ui));
        ui.buttonOutlined("Copy support report", v -> {
            String report = SupportReport.build(ui, MainActivity.APP_VERSION);
            ClipboardManager cm = (ClipboardManager) ui.getSystemService(Activity.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Pocket Pumpkin Support Report", report));
                ui.toast("Support report copied (playit key redacted)");
            }
        });
        return view;
    }

}
