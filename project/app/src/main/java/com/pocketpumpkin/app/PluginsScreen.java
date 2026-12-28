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
final class PluginsScreen {
    private PluginsScreen() {}

    static View build(MainActivity ui) {
        View view = ui.newPage("Profile: " + Profiles.active(ui).name + " • Restart after changes.");

        LinearLayout topCard = ui.card();
        ui.page = topCard;
        ui.button("Browse plugins (online catalog)", MainActivity.ACCENT, v -> PluginCatalog.showBrowser(ui));
        ui.button("Install .wasm plugin from files", MainActivity.GREEN, v -> ui.launchAddPlugin());
        ui.text("Only install .wasm plugins built for PumpkinMC.", 12, MainActivity.TEXT_MUTED, false);

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout listCard = ui.card();
        ui.page = listCard;
        ui.text("INSTALLED PLUGINS", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(6));
        ui.pluginList = new LinearLayout(ui);
        ui.pluginList.setOrientation(LinearLayout.VERTICAL);
        listCard.addView(ui.pluginList);
        PluginsScreen.refresh(ui);
        return view;
    }

    static void refresh(MainActivity ui) {
        if (ui.pluginList == null) return;
        ui.pluginList.removeAllViews();
        File dir = new File(ui.serverDir(), "plugins");
        File[] files = dir.listFiles((d, n) -> n.endsWith(".wasm") || n.endsWith(".wasm.disabled"));
        if (files == null || files.length == 0) {
            TextView empty = new TextView(ui);
            empty.setText("No plugins installed yet.");
            empty.setTextSize(14);
            empty.setTextColor(MainActivity.TEXT_MUTED);
            ui.pluginList.addView(empty);
            return;
        }
        Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File f : files) {
            boolean enabled = f.getName().endsWith(".wasm");
            String label = f.getName() + "  (" + Worlds.formatSize(f.length()) + ")  •  "
                + (enabled ? "ON" : "OFF");
            Button b = ui.makeButton(label, enabled ? MainActivity.CARD_ALT : MainActivity.TERM_BG, enabled ? MainActivity.GREEN : MainActivity.BORDER,
                v -> PluginsScreen.menu(ui, f, enabled));
            b.setTextSize(13);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, ui.dp(4), 0, ui.dp(4));
            ui.pluginList.addView(b, lp);
        }
    }

    static void menu(MainActivity ui, File file, boolean enabled) {
        String[] options = {enabled ? "Disable plugin" : "Enable plugin", "Delete plugin"};
        new AlertDialog.Builder(ui).setTitle(file.getName())
            .setItems(options, (d, i) -> {
                if (i == 0) {
                    String newName = enabled
                        ? file.getName() + ".disabled"
                        : file.getName().substring(0, file.getName().length() - ".disabled".length());
                    File target = new File(file.getParentFile(), newName);
                    if (file.renameTo(target)) ui.toast(enabled ? "Plugin disabled" : "Plugin enabled");
                    else ui.toast("Could not update plugin");
                    PluginsScreen.refresh(ui);
                } else {
                    ui.confirm("Delete " + file.getName() + "?", "Removes the plugin file permanently.", () -> {
                        if (file.delete()) ui.toast("Deleted");
                        else ui.toast("Could not delete plugin");
                        PluginsScreen.refresh(ui);
                    });
                }
            }).show();
    }

}
