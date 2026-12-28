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
final class ConsoleScreen {
    private ConsoleScreen() {}

    static View build(MainActivity ui) {
        LinearLayout screen = new LinearLayout(ui);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackgroundColor(MainActivity.BG);
        screen.setPadding(ui.pad, ui.dp(8), ui.pad, ui.dp(14));
        ui.page = screen;

        // Top toolbar
        LinearLayout topBar = new LinearLayout(ui);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(0, 0, 0, ui.dp(6));
        screen.addView(topBar, tlp);

        Button copyBtn = ui.makeButton("Copy", MainActivity.CARD_ALT, MainActivity.BORDER, v -> {
            String text = ui.lastFilteredLog.isEmpty() ? ServerService.log() : ui.lastFilteredLog;
            if (text.isEmpty()) ui.toast("Console is empty");
            else ui.copyText("Server log", text);
        });
        copyBtn.setTextSize(12);
        copyBtn.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));
        topBar.addView(copyBtn, ui.wrapWithMargin(0, 0, ui.dp(6), 0));

        Button clearBtn = ui.makeButton("Clear", MainActivity.CARD_ALT, MainActivity.BORDER, v -> {
            ServerService.clearLog();
            ui.lastRawLog = "";
            ui.lastFilteredLog = "";
            ui.log.setText("");
            ui.renderHomeLog("");
            ui.toast("Log cleared");
        });
        clearBtn.setTextSize(12);
        clearBtn.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));
        topBar.addView(clearBtn, ui.wrapWithMargin(0, 0, ui.dp(6), 0));

        topBar.addView(new View(ui), new LinearLayout.LayoutParams(0, 1, 1f));

        ui.autoScroll = new Switch(ui);
        ui.autoScroll.setText("Auto ");
        ui.autoScroll.setTextColor(MainActivity.TEXT_MAIN);
        ui.autoScroll.setTextSize(12);
        ui.autoScroll.setChecked(ui.globalPrefs().getBoolean("autoScroll", true));
        ui.autoScroll.setOnCheckedChangeListener((btn, checked) ->
            ui.globalPrefs().edit().putBoolean("autoScroll", checked).apply());
        topBar.addView(ui.autoScroll);

        // Search box
        ui.consoleSearch = new EditText(ui);
        ui.consoleSearch.setHint("Search log...");
        ui.consoleSearch.setTextColor(MainActivity.TEXT_MAIN);
        ui.consoleSearch.setHintTextColor(MainActivity.TEXT_MUTED);
        ui.consoleSearch.setTextSize(13);
        ui.consoleSearch.setSingleLine(true);
        ui.consoleSearch.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8));
        ui.styleInput(ui.consoleSearch);
        ui.consoleSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                ConsoleScreen.render(ui, ServerService.log(), false);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.setMargins(0, 0, 0, ui.dp(6));
        screen.addView(ui.consoleSearch, slp);

        // Filter pills
        HorizontalScrollView filterScroll = new HorizontalScrollView(ui);
        filterScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout filterRow = new LinearLayout(ui);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setPadding(0, 0, 0, ui.dp(6));
        ui.filterBtns = new Button[ui.filterNames.length];
        for (int i = 0; i < ui.filterNames.length; i++) {
            final int idx = i;
            Button fb = ui.makeButton(ui.filterNames[i], i == 0 ? MainActivity.ACCENT : MainActivity.CARD, i == 0 ? MainActivity.ACCENT : MainActivity.BORDER, v -> {
                ui.activeFilter = idx;
                for (int j = 0; j < ui.filterBtns.length; j++) {
                    ui.paint(ui.filterBtns[j], j == idx ? MainActivity.ACCENT : MainActivity.CARD, j == idx ? MainActivity.ACCENT : MainActivity.BORDER);
                }
                ConsoleScreen.render(ui, ServerService.log(), false);
            });
            fb.setTextSize(11);
            fb.setPadding(ui.dp(12), ui.dp(5), ui.dp(12), ui.dp(5));
            ui.filterBtns[i] = fb;
            filterRow.addView(fb, ui.wrapWithMargin(0, 0, ui.dp(6), 0));
        }
        filterScroll.addView(filterRow);
        screen.addView(filterScroll);

        // Terminal container
        ui.log = new TextView(ui);
        ui.log.setTextSize(11);
        ui.log.setTextColor(Color.rgb(220, 230, 224));
        ui.log.setTypeface(Typeface.MONOSPACE);
        ui.log.setTextIsSelectable(true);
        ui.log.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));

        ui.logScroll = new ScrollView(ui);
        GradientDrawable termBg = new GradientDrawable();
        termBg.setColor(MainActivity.TERM_BG);
        termBg.setCornerRadius(ui.dp(14));
        termBg.setStroke(ui.dp(1), MainActivity.BORDER);
        ui.logScroll.setBackground(termBg);
        ui.logScroll.addView(ui.log);
        screen.addView(ui.logScroll, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Quick-command chips
        HorizontalScrollView chipScroll = new HorizontalScrollView(ui);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(ui);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, ui.dp(8), 0, ui.dp(2));
        String[] quickCmds = {"list", "save-all", "help", "time set day", "weather clear", "say Hello!"};
        for (String qc : quickCmds) {
            Button chip = ui.makeButton(qc, MainActivity.CARD, MainActivity.BORDER, v -> {
                if (!ServerService.busy || ServerService.job) {
                    ui.toast("Start the server first");
                    return;
                }
                ServerService.send(qc);
                ui.scrollToEnd(ui.logScroll);
            });
            chip.setTextSize(12);
            chip.setTextColor(MainActivity.ACCENT);
            chip.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));
            chips.addView(chip, ui.wrapWithMargin(0, 0, ui.dp(6), 0));
        }
        chipScroll.addView(chips);
        screen.addView(chipScroll);

        // Command input row
        LinearLayout inputRow = new LinearLayout(ui);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams irlp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        irlp.setMargins(0, ui.dp(6), 0, 0);
        screen.addView(inputRow, irlp);

        ui.command = ui.commandBox();
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMargins(0, 0, ui.dp(8), 0);
        inputRow.addView(ui.command, clp);

        Button send = ui.makeButton("Send", MainActivity.GREEN, MainActivity.GREEN, v -> ui.sendCommand(ui.command));
        send.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(12));
        inputRow.addView(send, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        return screen;
    }

    static void render(MainActivity ui, String raw, boolean allowScroll) {
        String query = ui.consoleSearch == null ? "" : ui.consoleSearch.getText().toString().trim().toLowerCase(Locale.US);
        String filtered;
        if (ui.activeFilter == 0 && query.isEmpty()) {
            filtered = raw;
        } else {
            StringBuilder sb = new StringBuilder();
            String[] lines = raw.split("\n");
            for (String line : lines) {
                boolean matchFilter = true;
                if (ui.activeFilter == 1) {
                    matchFilter = line.contains("WARN") || line.contains("ERROR") || line.contains("FATAL");
                } else if (ui.activeFilter == 2) {
                    matchFilter = line.contains("joined the game") || line.contains("left the game")
                        || line.contains("<") && line.contains(">") || line.startsWith("> say");
                } else if (ui.activeFilter == 3) {
                    matchFilter = line.startsWith("[playit]");
                } else if (ui.activeFilter == 4) {
                    matchFilter = line.startsWith("[backup]") || line.startsWith("[restart]");
                }
                boolean matchQuery = query.isEmpty() || line.toLowerCase(Locale.US).contains(query);
                if (matchFilter && matchQuery) sb.append(line).append('\n');
            }
            filtered = sb.toString();
        }
        ui.lastFilteredLog = filtered;
        ui.log.setText(MainActivity.colorizeLog(filtered));
        if (allowScroll && ui.current == ui.console) ui.scrollToEnd(ui.logScroll);
    }

}
