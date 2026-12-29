package com.pocketpumpkin.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** App-wide settings shared across all server profiles (Pumpkin binary, device guards, updates). */
final class AppSettingsScreen {
    private AppSettingsScreen() {}

    static ViewHolder buildView(MainActivity ui) {
        return new ViewHolder(build(ui));
    }

    static final class ViewHolder {
        final android.view.View view;
        ViewHolder(android.view.View view) { this.view = view; }
    }

    static android.view.View build(MainActivity ui) {
        SharedPreferences g = ui.globalPrefs();
        SharedPreferences p = ui.prefs();
        android.view.View view = ui.newPage("Shared across all server profiles.");

        // 1. Shared PumpkinMC binary
        LinearLayout softwareCard = ui.card();
        ui.page = softwareCard;
        ui.text("PUMPKINMC SOFTWARE", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(6));
        String pinned = g.getString("pumpkinTag", "latest");
        ui.text("Shared binary used by every profile. Current pin: " + pinned, 12, MainActivity.TEXT_MUTED, false);
        ui.buttonOutlined("Update Pumpkin", v -> ui.confirm("Update Pumpkin?",
            "Your world is backed up first and the old binary is kept for rollback.",
            () -> ui.startJob(ServerService.UPDATE, null)));
        ui.buttonOutlined("Roll back to previous Pumpkin", v -> ui.confirm("Roll back Pumpkin?",
            "Switches back to the previously saved Pumpkin binary (backs up your world first).",
            () -> ui.startJob(ServerService.ROLLBACK, null)));
        ui.buttonOutlined("Pin Pumpkin version tag", v -> ui.promptPumpkinTag());

        // 2. Device protection & power
        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout guardCard = ui.card();
        ui.page = guardCard;
        ui.text("DEVICE PROTECTION & POWER", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.text("Overheat protection (battery temperature)", 13, MainActivity.TEXT_MUTED, false);
        ui.heatLimit = ui.spinner(ui.heatLabels, MainActivity.labelFor(ui.heatLabels, ui.heatValues, g.getInt("heatLimit", 45)));
        ui.text("Low battery protection (when not charging)", 13, MainActivity.TEXT_MUTED, false);
        ui.batteryLimit = ui.spinner(ui.lowLabels, MainActivity.labelFor(ui.lowLabels, ui.lowValues, g.getInt("batteryLimit", 15)));
        ui.text("Idle auto-stop (no players online)", 13, MainActivity.TEXT_MUTED, false);
        ui.idleStop = ui.spinner(ui.idleLabels, MainActivity.labelFor(ui.idleLabels, ui.idleValues, g.getInt("idleStopMinutes", 0)));
        ui.autoStartBoot = ui.toggleSwitch("Auto-start active server after phone reboot", g.getBoolean(BootReceiver.PREF_KEY, false));
        ui.text("Tip: Xiaomi (MIUI/HyperOS) and Infinix (XOS/HiOS) may also require enabling OS Autostart in addition to Unrestricted battery.", 11, MainActivity.TEXT_MUTED, false);
        ui.buttonOutlined("Open phone battery settings (set Unrestricted)", v -> ui.openBatterySettings());

        // 3. Notifications & privacy
        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout notifCard = ui.card();
        ui.page = notifCard;
        ui.text("NOTIFICATIONS & PRIVACY", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.joinAlerts = ui.toggleSwitch("Notify me when a player joins", g.getBoolean("joinAlerts", true));
        ui.buttonOutlined("Open notification settings", v -> ui.openNotificationSettings());
        ui.telemetry = ui.toggleSwitch("Send anonymous usage data to Pumpkin", p.getBoolean("telemetry", false));

        // 4. App updates & diagnostics
        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout updateCard = ui.card();
        ui.page = updateCard;
        ui.text("APP UPDATES & SUPPORT", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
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
