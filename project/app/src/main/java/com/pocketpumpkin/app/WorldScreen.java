package com.pocketpumpkin.app;

import android.content.SharedPreferences;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Per-profile world management: backups, auto-backup schedule, gamerules, and storage cleanup. */
final class WorldScreen {
    private WorldScreen() {}

    static View build(MainActivity ui) {
        SharedPreferences p = ui.prefs();
        SharedPreferences g = ui.globalPrefs();
        View view = ui.newPage("Profile: " + Profiles.active(ui).name);

        LinearLayout worldCard = ui.card();
        ui.page = worldCard;
        ui.text("BACKUPS & WORLD", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(6));
        ui.button("Back up world now", MainActivity.GREEN, v -> ui.startJob(ServerService.BACKUP, null));
        ui.buttonOutlined("Manage backups (restore / export / delete)", v -> ui.chooseBackup());
        ui.buttonOutlined("Import world backup (.zip)", v -> ui.launchImportBackup());
        ui.autoBackup = ui.toggleSwitch("Auto-backup world when server stops", p.getBoolean("autoBackup", false));
        ui.text("Backup retention", 13, MainActivity.TEXT_MUTED, false);
        int savedKeep = p.getInt("backupKeep", 5);
        String selKeep = ui.keepLabels[1];
        for (int i = 0; i < ui.keepValues.length; i++) if (ui.keepValues[i] == savedKeep) selKeep = ui.keepLabels[i];
        ui.backupKeep = ui.spinner(ui.keepLabels, selKeep);
        ui.text("Back up while running (all profiles, keeps newest 5)", 13, MainActivity.TEXT_MUTED, false);
        ui.backupEvery = ui.spinner(ui.everyLabels, MainActivity.labelFor(ui.everyLabels, ui.everyValues, g.getInt("backupHours", 0)));
        ui.button("Make a new world", MainActivity.RED, v -> ui.askNewWorld());
        ui.text("Tip: export a backup to your Downloads folder so it stays safe even if you uninstall the app.",
            12, MainActivity.TEXT_MUTED, false);

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout rulesCard = ui.card();
        ui.page = rulesCard;
        ui.text("WORLD GAMERULES", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.text("Quickly toggle keepInventory, doDaylightCycle, mobGriefing, and doWeatherCycle while running.",
            12, MainActivity.TEXT_MUTED, false);
        ui.buttonOutlined("Quick gamerules", v -> ui.showGamerulesDialog());

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout storageCard = ui.card();
        ui.page = storageCard;
        ui.text("STORAGE", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.text(StorageStats.measure(ui.serverDir()).summary(), 13, MainActivity.TEXT_MUTED, false);
        ui.buttonOutlined("Clean old server logs", v -> {
            long freed = StorageStats.clearOldLogs(ui.serverDir());
            ui.toast("Freed " + Worlds.formatSize(freed));
        });
        ui.buttonOutlined("Open profile files (" + Profiles.active(ui).name + ")", v -> ui.openFiles());

        return view;
    }

    static void refreshIconPreview(MainActivity ui) {
        SettingsScreen.refreshIconPreview(ui);
    }
}
