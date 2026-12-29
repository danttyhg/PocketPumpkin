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
final class ProfilesScreen {
    private ProfilesScreen() {}

    static void askNew(MainActivity ui) {
        EditText input = new EditText(ui);
        input.setHint("Profile name (e.g. Creative)");
        new AlertDialog.Builder(ui).setTitle("New server profile")
            .setMessage("Gets its own world, backups, plugins, and settings.")
            .setView(input)
            .setPositiveButton("Create", (d, i) -> {
                String n = input.getText().toString().trim();
                if (n.isEmpty()) n = "New Server";
                String id = Profiles.create(ui, n);
                Profiles.setActive(ui, id);
                ui.reloadForProfile();
                ui.notifyFilesRootsChanged();
                ui.toast("Created & switched to " + n);
            })
            .setNegativeButton("Cancel", null).show();
    }

    static void askRename(MainActivity ui, Profiles.Profile profile) {
        EditText input = new EditText(ui);
        input.setText(profile.name);
        new AlertDialog.Builder(ui).setTitle("Rename server")
            .setView(input)
            .setPositiveButton("Save", (d, i) -> {
                Profiles.rename(ui, profile.id, input.getText().toString());
                ui.notifyFilesRootsChanged();
                ProfilesScreen.refresh(ui);
            })
            .setNegativeButton("Cancel", null).show();
    }

    static String describe(SharedPreferences p) {
        return p.getString("gamemode", "Survival") + "  •  " + p.getString("difficulty", "Normal")
            + "  •  up to " + p.getInt("players", 8) + " players";
    }

    static View build(MainActivity ui) {
        View view = ui.newPage("Each server has its own world, plugins, backups, files and settings.");
        ui.profileList = new LinearLayout(ui);
        ui.profileList.setOrientation(LinearLayout.VERTICAL);
        ui.page.addView(ui.profileList);
        ProfilesScreen.refresh(ui);

        LinearLayout migCard = ui.card();
        ui.page = migCard;
        ui.text("FULL MIGRATION (ALL PROFILES)", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.text("Exports worlds, configs, plugins, and settings for every profile (excludes binary & playit key).",
            12, MainActivity.TEXT_MUTED, false);
        ui.buttonOutlined("Export ALL profiles (.zip)", v -> ui.launchExportAll());
        ui.buttonOutlined("Import ALL profiles (.zip)", v -> ui.launchImportAll());
        return view;
    }

    static void refresh(MainActivity ui) {
        Profiles.Profile active = Profiles.active(ui);
        if (ui.profileName != null) {
            ui.profileName.setText(active.name);
            ui.profileSub.setText(ProfilesScreen.describe(ui.prefs()));
            ui.paintAvatar(ui.profileAvatar, active.name);
        }
        if (ui.profileList == null) return;
        ui.profileList.removeAllViews();
        LinearLayout before = ui.page;
        for (Profiles.Profile profile : Profiles.list(ui)) {
            boolean selected = profile.id.equals(active.id);
            ui.page = ui.profileList;
            LinearLayout box = ui.card();
            box.setBackground(ui.pressable(ui.rounded(MainActivity.CARD, selected ? MainActivity.ACCENT : MainActivity.BORDER, 18)));
            box.setOnClickListener(v -> ProfilesScreen.switchTo(ui, profile));
            LinearLayout top = new LinearLayout(ui);
            top.setGravity(Gravity.CENTER_VERTICAL);
            box.addView(top);
            top.addView(ui.avatar(profile.name), new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
            LinearLayout words = new LinearLayout(ui);
            words.setOrientation(LinearLayout.VERTICAL);
            words.setPadding(ui.dp(12), 0, 0, 0);
            top.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
            ui.page = words;
            ui.text(profile.name, 17, MainActivity.TEXT_MAIN, true).setPadding(0, 0, 0, 0);
            ui.text(ProfilesScreen.describe(Profiles.prefsFor(ui, profile.id)), 12, MainActivity.TEXT_MUTED, false).setPadding(0, 0, 0, 0);
            if (selected) ui.text("● Active", 12, MainActivity.ACCENT, true).setPadding(0, ui.dp(2), 0, 0);

            LinearLayout actions = new LinearLayout(ui);
            actions.setGravity(Gravity.END);
            actions.setPadding(0, ui.dp(8), 0, 0);
            box.addView(actions);
            actions.addView(ui.makeButton("Rename", MainActivity.CARD_ALT, MainActivity.BORDER, v -> {
                if (ServerService.busy) ui.toast("Stop the server first");
                else ProfilesScreen.askRename(ui, profile);
            }));
            if (!Profiles.DEFAULT_ID.equals(profile.id)) {
                actions.addView(ui.makeButton("Delete", MainActivity.CARD_ALT, MainActivity.RED, v -> ProfilesScreen.delete(ui, profile)),
                    ui.wrapWithMargin(ui.dp(8), 0, 0, 0));
            }
        }
        ui.page = ui.profileList;
        LinearLayout add = ui.card();
        GradientDrawable dashed = ui.rounded(MainActivity.BG, 0, 18);
        dashed.setStroke(ui.dp(2), MainActivity.ACCENT, ui.dp(8), ui.dp(6));
        add.setBackground(ui.pressable(dashed));
        add.setOnClickListener(v -> {
            if (ServerService.busy) ui.toast("Stop the server first");
            else ProfilesScreen.askNew(ui);
        });
        ui.page = add;
        TextView plus = ui.text("+", 34, MainActivity.ACCENT, false);
        plus.setGravity(Gravity.CENTER);
        plus.setPadding(0, 0, 0, 0);
        ui.text("New server", 14, MainActivity.TEXT_MAIN, true).setGravity(Gravity.CENTER);
        ui.page = before;
    }

    static void switchTo(MainActivity ui, Profiles.Profile profile) {
        if (profile.id.equals(Profiles.activeId(ui))) {
            ui.show(ui.home);
        } else if (ServerService.busy) {
            ui.toast("Stop the server before switching");
        } else {
            Profiles.setActive(ui, profile.id);
            ui.reloadForProfile();
            ui.toast("Switched to " + profile.name);
        }
    }

    static void delete(MainActivity ui, Profiles.Profile profile) {
        if (ServerService.busy) {
            ui.toast("Stop the server first");
            return;
        }
        ui.confirm("Delete " + profile.name + "?",
            "Deletes this server's world, backups and plugins permanently.", () -> {
                Profiles.delete(ui, profile.id);
                ui.reloadForProfile();
                ui.show(ui.profiles);
                ui.toast("Server deleted");
            });
    }

}
