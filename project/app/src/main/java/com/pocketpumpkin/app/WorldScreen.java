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
final class WorldScreen {
    private WorldScreen() {}

    static View build(MainActivity ui) {
        View view = ui.newPage("Profile: " + Profiles.active(ui).name);

        LinearLayout worldCard = ui.card();
        ui.page = worldCard;
        ui.text("BACKUPS & WORLD", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(6));
        ui.button("Back up world now", MainActivity.GREEN, v -> ui.startJob(ServerService.BACKUP, null));
        ui.buttonOutlined("Manage backups (restore / export / delete)", v -> ui.chooseBackup());
        ui.buttonOutlined("Import world backup (.zip)", v -> ui.launchImportBackup());
        ui.button("Make a new world", MainActivity.RED, v -> ui.askNewWorld());
        ui.text("Tip: export a backup to your Downloads folder so it stays safe even if you uninstall the app.",
            12, MainActivity.TEXT_MUTED, false);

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
            WorldScreen.refreshIconPreview(ui);
        });
        WorldScreen.refreshIconPreview(ui);

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout softwareCard = ui.card();
        ui.page = softwareCard;
        ui.text("SERVER SOFTWARE", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(6));
        ui.buttonOutlined("Update Pumpkin", v -> ui.confirm("Update Pumpkin?",
            "Your world is backed up first and the old binary is kept for rollback.",
            () -> ui.startJob(ServerService.UPDATE, null)));
        ui.buttonOutlined("Roll back to previous Pumpkin", v -> ui.confirm("Roll back Pumpkin?",
            "Switches back to the previously saved Pumpkin binary (backs up your world first).",
            () -> ui.startJob(ServerService.ROLLBACK, null)));
        ui.buttonOutlined("Pin Pumpkin version tag", v -> ui.promptPumpkinTag());

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout storageCard = ui.card();
        ui.page = storageCard;
        ui.text("STORAGE & FULL MIGRATION", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.text(StorageStats.measure(ui.serverDir()).summary(), 13, MainActivity.TEXT_MUTED, false);
        ui.buttonOutlined("Clean old server logs", v -> {
            long freed = StorageStats.clearOldLogs(ui.serverDir());
            ui.toast("Freed " + Worlds.formatSize(freed));
        });
        ui.buttonOutlined("Export ALL profiles (.zip)", v -> ui.launchExportAll());
        ui.buttonOutlined("Import ALL profiles (.zip)", v -> ui.launchImportAll());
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
