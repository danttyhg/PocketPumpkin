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

public class MainActivity extends Activity {
    private static final String APP_VERSION = "0.9";
    private static final String UPDATE_REPO = "danttyhg/PocketPumpkin";
    private static final int REQ_EXPORT_BACKUP = 101;
    private static final int REQ_IMPORT_BACKUP = 102;
    private static final int REQ_PICK_ICON = 103;
    private static final int REQ_ADD_PLUGIN = 104;

    // Palette
    private static final int BG = Color.rgb(15, 17, 21);           // #0F1115
    private static final int CARD = Color.rgb(24, 27, 34);         // #181B22
    private static final int CARD_ALT = Color.rgb(32, 36, 46);     // #20242E
    private static final int BORDER = Color.rgb(44, 49, 62);       // #2C313E
    private static final int TERM_BG = Color.rgb(10, 12, 16);      // #0A0C10
    private static final int TEXT_MAIN = Color.rgb(244, 244, 245); // #F4F4F5
    private static final int TEXT_MUTED = Color.rgb(156, 163, 175);// #9CA3AF
    private static final int ACCENT = Color.rgb(249, 115, 22);     // #F97316
    private static final int GREEN = Color.rgb(22, 163, 74);       // #16A34A
    private static final int RED = Color.rgb(220, 38, 38);         // #DC2626
    private static final int AMBER = Color.rgb(245, 158, 11);      // #F59E0B
    private static final int CYAN = Color.rgb(56, 189, 248);       // #38BDF8
    private static final int GREY = Color.rgb(55, 61, 75);         // #373D4B

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService bgPool = Executors.newSingleThreadExecutor();
    private final String[] difficulties = {"Peaceful", "Easy", "Normal", "Hard"};
    private final String[] modes = {"Survival", "Creative", "Adventure", "Spectator"};
    private final String[] keepLabels = {"Keep last 3", "Keep last 5", "Keep last 10", "Keep all"};
    private final int[] keepValues = {3, 5, 10, 0};
    private final String[] restartLabels = {"Off", "Every 6 hours", "Every 12 hours", "Every 24 hours"};
    private final int[] restartValues = {0, 6, 12, 24};
    private final String[] filterNames = {"All", "Warn/Error", "Chat", "playit", "Backup"};

    private LinearLayout page;
    private View home, console, world, tools, plugins, settings, remote, tomlEditor, profiles, current;

    // App bar, sidebar and home console
    private FrameLayout content;
    private View scrim;
    private ScrollView drawer;
    private final List<TextView> menuItems = new ArrayList<>();
    private TextView barTitle, homeLog, profileName, profileSub, profileAvatar;
    private ScrollView homeLogScroll;
    private LinearLayout profileList;

    private final String[] heatLabels = {"Off", "Stop at 43°C", "Stop at 45°C", "Stop at 47°C"};
    private final int[] heatValues = {0, 43, 45, 47};
    private final String[] lowLabels = {"Off", "Stop at 10%", "Stop at 15%", "Stop at 20%"};
    private final int[] lowValues = {0, 10, 15, 20};
    private final String[] everyLabels = {"Off", "Every hour", "Every 3 hours", "Every 6 hours"};
    private final int[] everyValues = {0, 1, 3, 6};
    private Spinner heatLimit, batteryLimit, backupEvery;
    private Switch joinAlerts;
    private LinearLayout problemCard;
    private TextView problemText;

    // Home widgets
    private LinearLayout updateBanner;
    private TextView updateText;
    private String updateUrl = "";
    private TextView statusText, address, addressSub, publicJavaText, publicBedrockText;
    private View statusDot;
    private Button power, copyPublicJava, copyPublicBedrock;
    private LinearLayout playerList;
    private TextView ramValue, ramSub, cpuValue, cpuSub, pingValue, pingSub;
    private SparklineView ramSpark, cpuSpark, pingSpark;
    private TextView uptimeValue, uptimeSub, tempValue, tempSub, batValue, batSub;
    private List<String> shownPlayers;

    // Console widgets
    private TextView log;
    private ScrollView logScroll;
    private EditText command, consoleSearch;
    private Switch autoScroll;
    private Button[] filterBtns;
    private int activeFilter = 0;
    private String lastRawLog = "";
    private String lastFilteredLog = "";

    // World widgets
    private ImageView iconPreview;
    private TextView iconStatus;
    private String pendingExportBackup;

    // Plugins widgets
    private LinearLayout pluginList;

    // TOML editor widgets
    private EditText tomlInput;
    private TextView tomlStatus;

    // Settings widgets
    private EditText name, max;
    private Spinner difficulty, mode, backupKeep, restartSchedule;
    private SeekBar viewDistBar, simDistBar, spawnProtBar;
    private TextView viewDistLabel, simDistLabel, spawnProtLabel;
    private Switch pvp, hardcore, allowNether, allowEnd, friendsOnly, restart, telemetry, autoBackup, chunkCaching, onlineMode;

    // Remote (playit.gg) widgets
    private Switch tunnelOn;
    private EditText playitKey, playitAddress, bedrockAddress, bedrockPort, bedrockExternalIp;

    private String ip;
    private int tickCount = 0;
    private volatile boolean sampling = false;
    private int pad;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        pad = dp(18);
        try {
            getWindow().setStatusBarColor(BG);
            getWindow().setNavigationBarColor(BG);
        } catch (Throwable ignored) {}
        home = buildHome();
        console = buildConsole();
        world = buildWorld();
        tools = buildTools();
        plugins = buildPlugins();
        settings = buildSettings();
        remote = buildRemote();
        tomlEditor = buildTomlEditor();
        profiles = buildProfiles();
        setContentView(buildShell());
        show(home);
        checkForUpdates(false);
        // Only offer the guide by itself on a brand new install.
        if (!globalPrefs().getBoolean("setupDone", false)
                && !new File(serverDir(), "pumpkin.toml").exists()) runSetup();
    }

    private void runSetup() {
        new Setup(this, prefs(), this::openBatterySettings, () -> show(remote), () -> {
            globalPrefs().edit().putBoolean("setupDone", true).apply();
            reloadForProfile();
        }).start();
    }

    private void openBatterySettings() {
        Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.fromParts("package", getPackageName(), null));
        try { startActivity(intent); }
        catch (ActivityNotFoundException e) { toast("Open Android Settings → Apps → Pocket Pumpkin → Battery"); }
    }

    private static String labelFor(String[] labels, int[] values, int saved) {
        for (int i = 0; i < values.length; i++) if (values[i] == saved) return labels[i];
        return labels[0];
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    private File serverDir() {
        return Profiles.activeDir(this);
    }

    private SharedPreferences globalPrefs() {
        return getSharedPreferences("settings", MODE_PRIVATE);
    }

    private SharedPreferences prefs() {
        return Profiles.activePrefs(this);
    }

    private ScrollView newPage(String subtitle) {
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(pad, dp(8), pad, dp(24));
        // Takes focus first, so opening a page never jumps to a text box.
        page.setFocusableInTouchMode(true);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        scroll.addView(page);
        if (subtitle != null) {
            TextView s = text(subtitle, 13, TEXT_MUTED, false);
            s.setPadding(0, 0, 0, dp(8));
        }
        return scroll;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), BORDER);
        c.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(6));
        page.addView(c, lp);
        return c;
    }

    private View buildHome() {
        View view = newPage((String) null);

        // Update available banner (hidden until GitHub check finds newer release)
        updateBanner = new LinearLayout(this);
        updateBanner.setOrientation(LinearLayout.HORIZONTAL);
        updateBanner.setGravity(Gravity.CENTER_VERTICAL);
        updateBanner.setPadding(dp(14), dp(10), dp(10), dp(10));
        GradientDrawable ubBg = new GradientDrawable();
        ubBg.setColor(Color.rgb(67, 20, 7));
        ubBg.setCornerRadius(dp(14));
        ubBg.setStroke(dp(1), ACCENT);
        updateBanner.setBackground(ubBg);
        updateBanner.setVisibility(View.GONE);
        LinearLayout.LayoutParams ublp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ublp.setMargins(0, dp(2), 0, dp(6));
        page.addView(updateBanner, ublp);

        updateText = new TextView(this);
        updateText.setTextColor(TEXT_MAIN);
        updateText.setTextSize(13);
        updateBanner.addView(updateText, new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button dlBtn = makeButton("Get", ACCENT, ACCENT, v -> {
            if (!updateUrl.isEmpty()) {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl))); }
                catch (ActivityNotFoundException ignored) {}
            }
        });
        dlBtn.setTextSize(12);
        dlBtn.setPadding(dp(14), dp(6), dp(14), dp(6));
        updateBanner.addView(dlBtn, wrapWithMargin(dp(6), 0, dp(4), 0));

        Button dismissBtn = makeButton("×", CARD_ALT, BORDER, v -> updateBanner.setVisibility(View.GONE));
        dismissBtn.setTextSize(14);
        dismissBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        updateBanner.addView(dismissBtn, wrapWithMargin(0, 0, 0, 0));

        // Active profile card
        LinearLayout profileCard = card();
        profileCard.setOrientation(LinearLayout.HORIZONTAL);
        profileCard.setGravity(Gravity.CENTER_VERTICAL);
        profileCard.setOnClickListener(v -> show(profiles));
        profileAvatar = avatar(Profiles.active(this).name);
        profileCard.addView(profileAvatar, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(12), 0, 0, 0);
        profileCard.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout before = page;
        page = words;
        profileName = text(Profiles.active(this).name, 16, TEXT_MAIN, true);
        profileName.setPadding(0, 0, 0, 0);
        profileSub = text(describe(prefs()), 12, TEXT_MUTED, false);
        profileSub.setPadding(0, 0, 0, 0);
        page = before;
        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextSize(24);
        arrow.setTextColor(TEXT_MUTED);
        profileCard.addView(arrow);

        // Power button card
        LinearLayout powerCard = card();
        page = powerCard;
        power = button("START SERVER", GREEN, v -> toggle());
        power.setTextSize(20);
        power.setTypeface(null, Typeface.BOLD);
        power.setMinHeight(dp(62));

        // What went wrong (hidden unless there is something to say)
        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        problemCard = card();
        page = problemCard;
        text("WHAT HAPPENED", 11, AMBER, true);
        problemText = text("", 14, TEXT_MAIN, false);
        buttonOutlined("Open console", v -> show(console));
        buttonOutlined("Dismiss", v -> {
            ServerService.problem = null;
            problemCard.setVisibility(View.GONE);
        });
        problemCard.setVisibility(View.GONE);

        // Console on the home screen
        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout consoleCard = card();
        page = consoleCard;
        text("CONSOLE", 11, ACCENT, true).setPadding(0, 0, 0, dp(6));
        homeLog = new TextView(this);
        homeLog.setTextSize(10);
        homeLog.setTextColor(Color.rgb(220, 230, 224));
        homeLog.setTypeface(Typeface.MONOSPACE);
        homeLog.setPadding(dp(10), dp(8), dp(10), dp(8));
        homeLogScroll = new ScrollView(this);
        homeLogScroll.setBackground(rounded(TERM_BG, BORDER, 12));
        homeLogScroll.addView(homeLog);
        renderHomeLog("");
        // Scrolling inside the console must not scroll the whole page.
        homeLogScroll.setOnTouchListener((v, event) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            return false;
        });
        page.addView(homeLogScroll, new LinearLayout.LayoutParams(-1, dp(200)));
        LinearLayout homeInput = new LinearLayout(this);
        homeInput.setGravity(Gravity.CENTER_VERTICAL);
        homeInput.setPadding(0, dp(8), 0, 0);
        page.addView(homeInput);
        EditText quick = commandBox();
        homeInput.addView(quick, new LinearLayout.LayoutParams(0, -2, 1f));
        homeInput.addView(makeButton("Send", GREEN, GREEN, v -> sendCommand(quick)),
            wrapWithMargin(dp(8), 0, 0, 0));
        buttonOutlined("Open full console", v -> show(console));

        // Live Analytics Row 1 with sparklines: RAM | CPU | PING
        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout statsRow1 = makeStatsRow();
        ramSpark = new SparklineView(this, ACCENT, 12f);
        cpuSpark = new SparklineView(this, CYAN, 100f);
        pingSpark = new SparklineView(this, GREEN, 150f);
        TextView[] ramViews = addStatCard(statsRow1, "RAM", "--", "Phone", ramSpark, 0, dp(5));
        ramValue = ramViews[0]; ramSub = ramViews[1];
        TextView[] cpuViews = addStatCard(statsRow1, "CPU", "Idle", "Stopped", cpuSpark, dp(5), dp(5));
        cpuValue = cpuViews[0]; cpuSub = cpuViews[1];
        TextView[] pingViews = addStatCard(statsRow1, "PING", "--", "Checking", pingSpark, dp(5), 0);
        pingValue = pingViews[0]; pingSub = pingViews[1];

        // Live Analytics Row 2: UPTIME | TEMP | BATTERY
        LinearLayout statsRow2 = makeStatsRow();
        TextView[] upViews = addStatCard(statsRow2, "UPTIME", "00:00", "Stopped", null, 0, dp(5));
        uptimeValue = upViews[0]; uptimeSub = upViews[1];
        TextView[] tempViews = addStatCard(statsRow2, "TEMP", "--", "Battery", null, dp(5), dp(5));
        tempValue = tempViews[0]; tempSub = tempViews[1];
        TextView[] batViews = addStatCard(statsRow2, "BATTERY", "--", "Power", null, dp(5), 0);
        batValue = batViews[0]; batSub = batViews[1];

        // Local Wi-Fi Address Card
        LinearLayout wifiCard = card();
        page = wifiCard;
        text("SAME WI-FI", 11, ACCENT, true).setPadding(0, 0, 0, dp(2));
        address = text("Checking Wi-Fi...", 20, TEXT_MAIN, true);
        address.setPadding(0, dp(2), 0, dp(2));
        addressSub = text("Java: port 25565  •  Bedrock: port 19132", 12, TEXT_MUTED, false);
        addressSub.setPadding(0, 0, 0, dp(8));

        LinearLayout addrBtnRow = new LinearLayout(this);
        addrBtnRow.setOrientation(LinearLayout.HORIZONTAL);
        wifiCard.addView(addrBtnRow);

        Button copyWifi = makeButton("Copy address", CARD_ALT, BORDER, v -> {
            if (ip == null) { toast("Connect to Wi-Fi first"); return; }
            copyText("Server address", ip + ":25565");
        });
        LinearLayout.LayoutParams cwlp = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cwlp.setMargins(0, 0, dp(4), 0);
        addrBtnRow.addView(copyWifi, cwlp);

        Button shareInvite = makeButton("Share invite", ACCENT, ACCENT, v -> shareJoinCard());
        LinearLayout.LayoutParams silp = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        silp.setMargins(dp(4), 0, 0, 0);
        addrBtnRow.addView(shareInvite, silp);

        // Public playit.gg Address Card
        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout publicCard = card();
        page = publicCard;
        text("JOIN FROM ANYWHERE (PLAYIT.GG)", 11, ACCENT, true).setPadding(0, 0, 0, dp(4));
        publicJavaText = text("Java: not set up", 14, TEXT_MAIN, true);
        publicJavaText.setPadding(0, dp(2), 0, dp(4));
        copyPublicJava = buttonOutlined("Copy Java address", v -> {
            String value = globalPrefs().getString("publicAddress", "");
            if (value.isEmpty()) { toast("Set it up in Join from anywhere first"); return; }
            copyText("Java server address", value);
        });
        publicBedrockText = text("Bedrock: not set up", 14, TEXT_MAIN, true);
        publicBedrockText.setPadding(0, dp(8), 0, dp(4));
        copyPublicBedrock = buttonOutlined("Copy Bedrock address", v -> {
            String value = globalPrefs().getString("bedrockAddress", "");
            if (value.isEmpty()) { toast("Set it up in Join from anywhere first"); return; }
            copyText("Bedrock server address", value);
        });

        // Players Online Card
        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout playersCard = card();
        page = playersCard;
        text("PLAYERS ONLINE", 11, ACCENT, true).setPadding(0, 0, 0, dp(4));
        playerList = new LinearLayout(this);
        playerList.setOrientation(LinearLayout.VERTICAL);
        playersCard.addView(playerList);

        return view;
    }

    private void askNewProfile() {
        EditText input = new EditText(this);
        input.setHint("Profile name (e.g. Creative)");
        new AlertDialog.Builder(this).setTitle("New server profile")
            .setMessage("Gets its own world, backups, plugins, and settings.")
            .setView(input)
            .setPositiveButton("Create", (d, i) -> {
                String n = input.getText().toString().trim();
                if (n.isEmpty()) n = "New Server";
                String id = Profiles.create(this, n);
                Profiles.setActive(this, id);
                reloadForProfile();
                toast("Created & switched to " + n);
            })
            .setNegativeButton("Cancel", null).show();
    }

    private void askRenameProfile(Profiles.Profile profile) {
        EditText input = new EditText(this);
        input.setText(profile.name);
        new AlertDialog.Builder(this).setTitle("Rename server")
            .setView(input)
            .setPositiveButton("Save", (d, i) -> {
                Profiles.rename(this, profile.id, input.getText().toString());
                refreshProfiles();
            })
            .setNegativeButton("Cancel", null).show();
    }

    private void reloadForProfile() {
        settings = buildSettings();
        world = buildWorld();
        plugins = buildPlugins();
        tomlEditor = buildTomlEditor();
        refreshProfiles();
        show(home);
    }

    private static String describe(SharedPreferences p) {
        return p.getString("gamemode", "Survival") + "  •  " + p.getString("difficulty", "Normal")
            + "  •  up to " + p.getInt("players", 8) + " players";
    }

    /** A coloured square with the server's first letter. */
    private TextView avatar(String serverName) {
        TextView a = new TextView(this);
        a.setTextSize(18);
        a.setTextColor(Color.WHITE);
        a.setTypeface(null, Typeface.BOLD);
        a.setGravity(Gravity.CENTER);
        paintAvatar(a, serverName);
        return a;
    }

    private void paintAvatar(TextView a, String serverName) {
        int[] colors = {ACCENT, GREEN, Color.rgb(37, 99, 235), Color.rgb(147, 51, 234), Color.rgb(219, 39, 119)};
        String trimmed = serverName.trim();
        String letter = trimmed.isEmpty() ? "?"
            : trimmed.substring(0, trimmed.offsetByCodePoints(0, 1)).toUpperCase(Locale.US);
        a.setText(letter);
        a.setBackground(rounded(colors[Math.abs(trimmed.hashCode() % colors.length)], 0, 12));
    }

    private View buildProfiles() {
        View view = newPage("Each server has its own world, plugins, backups and settings.");
        profileList = new LinearLayout(this);
        profileList.setOrientation(LinearLayout.VERTICAL);
        page.addView(profileList);
        refreshProfiles();
        return view;
    }

    private void refreshProfiles() {
        Profiles.Profile active = Profiles.active(this);
        if (profileName != null) {
            profileName.setText(active.name);
            profileSub.setText(describe(prefs()));
            paintAvatar(profileAvatar, active.name);
        }
        if (profileList == null) return;
        profileList.removeAllViews();
        LinearLayout before = page;
        for (Profiles.Profile profile : Profiles.list(this)) {
            boolean selected = profile.id.equals(active.id);
            page = profileList;
            LinearLayout box = card();
            box.setBackground(pressable(rounded(CARD, selected ? ACCENT : BORDER, 18)));
            box.setOnClickListener(v -> switchProfile(profile));
            LinearLayout top = new LinearLayout(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            box.addView(top);
            top.addView(avatar(profile.name), new LinearLayout.LayoutParams(dp(48), dp(48)));
            LinearLayout words = new LinearLayout(this);
            words.setOrientation(LinearLayout.VERTICAL);
            words.setPadding(dp(12), 0, 0, 0);
            top.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
            page = words;
            text(profile.name, 17, TEXT_MAIN, true).setPadding(0, 0, 0, 0);
            text(describe(Profiles.prefsFor(this, profile.id)), 12, TEXT_MUTED, false).setPadding(0, 0, 0, 0);
            if (selected) text("● Active", 12, ACCENT, true).setPadding(0, dp(2), 0, 0);

            LinearLayout actions = new LinearLayout(this);
            actions.setGravity(Gravity.END);
            actions.setPadding(0, dp(8), 0, 0);
            box.addView(actions);
            actions.addView(makeButton("Rename", CARD_ALT, BORDER, v -> {
                if (ServerService.busy) toast("Stop the server first");
                else askRenameProfile(profile);
            }));
            if (!Profiles.DEFAULT_ID.equals(profile.id)) {
                actions.addView(makeButton("Delete", CARD_ALT, RED, v -> deleteProfile(profile)),
                    wrapWithMargin(dp(8), 0, 0, 0));
            }
        }
        page = profileList;
        LinearLayout add = card();
        GradientDrawable dashed = rounded(BG, 0, 18);
        dashed.setStroke(dp(2), ACCENT, dp(8), dp(6));
        add.setBackground(pressable(dashed));
        add.setOnClickListener(v -> {
            if (ServerService.busy) toast("Stop the server first");
            else askNewProfile();
        });
        page = add;
        TextView plus = text("+", 34, ACCENT, false);
        plus.setGravity(Gravity.CENTER);
        plus.setPadding(0, 0, 0, 0);
        text("New server", 14, TEXT_MAIN, true).setGravity(Gravity.CENTER);
        page = before;
    }

    private void switchProfile(Profiles.Profile profile) {
        if (profile.id.equals(Profiles.activeId(this))) {
            show(home);
        } else if (ServerService.busy) {
            toast("Stop the server before switching");
        } else {
            Profiles.setActive(this, profile.id);
            reloadForProfile();
            toast("Switched to " + profile.name);
        }
    }

    private void deleteProfile(Profiles.Profile profile) {
        if (ServerService.busy) {
            toast("Stop the server first");
            return;
        }
        confirm("Delete " + profile.name + "?",
            "Deletes this server's world, backups and plugins permanently.", () -> {
                Profiles.delete(this, profile.id);
                reloadForProfile();
                show(profiles);
                toast("Server deleted");
            });
    }

    private void shareJoinCard() {
        String serverName = prefs().getString("name", "My Pocket Server");
        boolean tunnelOn = globalPrefs().getBoolean("tunnel", false);
        String javaPub = globalPrefs().getString("publicAddress", "").trim();
        String bedPub = globalPrefs().getString("bedrockAddress", "").trim();
        int bPort = ServerService.activeBedrockPort(globalPrefs());
        String diff = prefs().getString("difficulty", "Normal");
        String gm = prefs().getString("gamemode", "Survival");

        StringBuilder msg = new StringBuilder();
        msg.append("Join my Minecraft server: ").append(serverName).append("\n");
        msg.append("Mode: ").append(gm).append(" • Difficulty: ").append(diff).append("\n\n");
        if (tunnelOn && (!javaPub.isEmpty() || !bedPub.isEmpty())) {
            if (!javaPub.isEmpty()) msg.append("Java (anywhere): ").append(javaPub).append("\n");
            if (!bedPub.isEmpty()) msg.append("Bedrock (anywhere): ").append(bedPub).append("\n");
        }
        if (ip != null) {
            msg.append("Java (Wi-Fi): ").append(ip).append(":25565\n");
            msg.append("Bedrock (Wi-Fi): ").append(ip).append("  Port: ").append(bPort).append("\n");
        }
        String text = msg.toString().trim();
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, text);
        try {
            startActivity(Intent.createChooser(share, "Share server invite"));
        } catch (ActivityNotFoundException e) {
            copyText("Server invite", text);
        }
    }

    private LinearLayout makeStatsRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(4));
        page.addView(row, lp);
        return row;
    }

    private TextView[] addStatCard(LinearLayout row, String label, String val, String sub,
                                   SparklineView spark, int leftMargin, int rightMargin) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(11), dp(9), dp(11), dp(9));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), BORDER);
        box.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(leftMargin, 0, rightMargin, 0);
        row.addView(box, lp);

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(10);
        l.setTextColor(TEXT_MUTED);
        l.setTypeface(null, Typeface.BOLD);
        box.addView(l);

        TextView v = new TextView(this);
        v.setText(val);
        v.setTextSize(16);
        v.setTextColor(TEXT_MAIN);
        v.setTypeface(null, Typeface.BOLD);
        v.setPadding(0, dp(2), 0, 0);
        box.addView(v);

        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextSize(10);
        s.setTextColor(TEXT_MUTED);
        box.addView(s);

        if (spark != null) {
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(24));
            slp.setMargins(0, dp(4), 0, 0);
            box.addView(spark, slp);
        }

        return new TextView[] {v, s};
    }

    private View buildConsole() {
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackgroundColor(BG);
        screen.setPadding(pad, dp(8), pad, dp(14));
        page = screen;

        // Top toolbar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(0, 0, 0, dp(6));
        screen.addView(topBar, tlp);

        Button copyBtn = makeButton("Copy", CARD_ALT, BORDER, v -> {
            String text = lastFilteredLog.isEmpty() ? ServerService.log() : lastFilteredLog;
            if (text.isEmpty()) toast("Console is empty");
            else copyText("Server log", text);
        });
        copyBtn.setTextSize(12);
        copyBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        topBar.addView(copyBtn, wrapWithMargin(0, 0, dp(6), 0));

        Button clearBtn = makeButton("Clear", CARD_ALT, BORDER, v -> {
            ServerService.clearLog();
            lastRawLog = "";
            lastFilteredLog = "";
            log.setText("");
            renderHomeLog("");
            toast("Log cleared");
        });
        clearBtn.setTextSize(12);
        clearBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        topBar.addView(clearBtn, wrapWithMargin(0, 0, dp(6), 0));

        topBar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        autoScroll = new Switch(this);
        autoScroll.setText("Auto ");
        autoScroll.setTextColor(TEXT_MAIN);
        autoScroll.setTextSize(12);
        autoScroll.setChecked(globalPrefs().getBoolean("autoScroll", true));
        autoScroll.setOnCheckedChangeListener((btn, checked) ->
            globalPrefs().edit().putBoolean("autoScroll", checked).apply());
        topBar.addView(autoScroll);

        // Search box
        consoleSearch = new EditText(this);
        consoleSearch.setHint("Search log...");
        consoleSearch.setTextColor(TEXT_MAIN);
        consoleSearch.setHintTextColor(TEXT_MUTED);
        consoleSearch.setTextSize(13);
        consoleSearch.setSingleLine(true);
        consoleSearch.setPadding(dp(12), dp(8), dp(12), dp(8));
        styleInput(consoleSearch);
        consoleSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderConsole(ServerService.log(), false);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.setMargins(0, 0, 0, dp(6));
        screen.addView(consoleSearch, slp);

        // Filter pills
        HorizontalScrollView filterScroll = new HorizontalScrollView(this);
        filterScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setPadding(0, 0, 0, dp(6));
        filterBtns = new Button[filterNames.length];
        for (int i = 0; i < filterNames.length; i++) {
            final int idx = i;
            Button fb = makeButton(filterNames[i], i == 0 ? ACCENT : CARD, i == 0 ? ACCENT : BORDER, v -> {
                activeFilter = idx;
                for (int j = 0; j < filterBtns.length; j++) {
                    paint(filterBtns[j], j == idx ? ACCENT : CARD, j == idx ? ACCENT : BORDER);
                }
                renderConsole(ServerService.log(), false);
            });
            fb.setTextSize(11);
            fb.setPadding(dp(12), dp(5), dp(12), dp(5));
            filterBtns[i] = fb;
            filterRow.addView(fb, wrapWithMargin(0, 0, dp(6), 0));
        }
        filterScroll.addView(filterRow);
        screen.addView(filterScroll);

        // Terminal container
        log = new TextView(this);
        log.setTextSize(11);
        log.setTextColor(Color.rgb(220, 230, 224));
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextIsSelectable(true);
        log.setPadding(dp(12), dp(10), dp(12), dp(10));

        logScroll = new ScrollView(this);
        GradientDrawable termBg = new GradientDrawable();
        termBg.setColor(TERM_BG);
        termBg.setCornerRadius(dp(14));
        termBg.setStroke(dp(1), BORDER);
        logScroll.setBackground(termBg);
        logScroll.addView(log);
        screen.addView(logScroll, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Quick-command chips
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, dp(8), 0, dp(2));
        String[] quickCmds = {"list", "save-all", "help", "time set day", "weather clear", "say Hello!"};
        for (String qc : quickCmds) {
            Button chip = makeButton(qc, CARD, BORDER, v -> {
                if (!ServerService.busy || ServerService.job) {
                    toast("Start the server first");
                    return;
                }
                ServerService.send(qc);
                scrollToEnd(logScroll);
            });
            chip.setTextSize(12);
            chip.setTextColor(ACCENT);
            chip.setPadding(dp(12), dp(6), dp(12), dp(6));
            chips.addView(chip, wrapWithMargin(0, 0, dp(6), 0));
        }
        chipScroll.addView(chips);
        screen.addView(chipScroll);

        // Command input row
        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams irlp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        irlp.setMargins(0, dp(6), 0, 0);
        screen.addView(inputRow, irlp);

        command = commandBox();
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMargins(0, 0, dp(8), 0);
        inputRow.addView(command, clp);

        Button send = makeButton("Send", GREEN, GREEN, v -> sendCommand(command));
        send.setPadding(dp(20), dp(12), dp(20), dp(12));
        inputRow.addView(send, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        return screen;
    }

    private void renderConsole(String raw, boolean allowScroll) {
        String query = consoleSearch == null ? "" : consoleSearch.getText().toString().trim().toLowerCase(Locale.US);
        String filtered;
        if (activeFilter == 0 && query.isEmpty()) {
            filtered = raw;
        } else {
            StringBuilder sb = new StringBuilder();
            String[] lines = raw.split("\n");
            for (String line : lines) {
                boolean matchFilter = true;
                if (activeFilter == 1) {
                    matchFilter = line.contains("WARN") || line.contains("ERROR") || line.contains("FATAL");
                } else if (activeFilter == 2) {
                    matchFilter = line.contains("joined the game") || line.contains("left the game")
                        || line.contains("<") && line.contains(">") || line.startsWith("> say");
                } else if (activeFilter == 3) {
                    matchFilter = line.startsWith("[playit]");
                } else if (activeFilter == 4) {
                    matchFilter = line.startsWith("[backup]") || line.startsWith("[restart]");
                }
                boolean matchQuery = query.isEmpty() || line.toLowerCase(Locale.US).contains(query);
                if (matchFilter && matchQuery) sb.append(line).append('\n');
            }
            filtered = sb.toString();
        }
        lastFilteredLog = filtered;
        log.setText(colorizeLog(filtered));
        if (allowScroll && current == console) scrollToEnd(logScroll);
    }

    private View buildTomlEditor() {
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackgroundColor(BG);
        screen.setPadding(pad, dp(8), pad, dp(16));
        page = screen;

        tomlStatus = text("Auto-saves a .bak copy before writing. Restart server after editing.",
            12, TEXT_MUTED, false);

        tomlInput = new EditText(this);
        tomlInput.setTypeface(Typeface.MONOSPACE);
        tomlInput.setTextSize(11);
        tomlInput.setTextColor(Color.rgb(220, 230, 224));
        tomlInput.setGravity(Gravity.TOP | Gravity.START);
        tomlInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        tomlInput.setPadding(dp(12), dp(12), dp(12), dp(12));
        styleInput(tomlInput);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        elp.setMargins(0, dp(8), 0, dp(8));
        screen.addView(tomlInput, elp);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        screen.addView(btnRow);

        Button saveBtn = makeButton("Save (with .bak)", GREEN, GREEN, v -> saveTomlFile());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        slp.setMargins(0, 0, dp(4), 0);
        btnRow.addView(saveBtn, slp);

        Button restoreBtn = makeButton("Restore .bak", CARD_ALT, BORDER, v -> restoreTomlBak());
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        rlp.setMargins(dp(4), 0, 0, 0);
        btnRow.addView(restoreBtn, rlp);

        return screen;
    }

    private void loadTomlFile() {
        File file = new File(serverDir(), "pumpkin.toml");
        if (!file.exists()) {
            tomlInput.setText("");
            tomlStatus.setText("No pumpkin.toml yet — start the server once to generate it.");
            return;
        }
        try {
            String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            tomlInput.setText(text);
            tomlStatus.setText("Loaded " + file.getName() + " (" + Worlds.formatSize(file.length()) + ")");
        } catch (IOException e) {
            tomlStatus.setText("Could not read file: " + e.getMessage());
        }
    }

    private void saveTomlFile() {
        if (ServerService.busy) {
            toast("Stop the server before editing pumpkin.toml");
            return;
        }
        File file = new File(serverDir(), "pumpkin.toml");
        File bak = new File(serverDir(), "pumpkin.toml.bak");
        try {
            if (file.exists()) {
                byte[] old = Files.readAllBytes(file.toPath());
                Files.write(bak.toPath(), old);
            }
            Files.write(file.toPath(), tomlInput.getText().toString().getBytes(StandardCharsets.UTF_8));
            toast("Saved! Previous version backed up to pumpkin.toml.bak");
            tomlStatus.setText("Saved successfully (backup at pumpkin.toml.bak)");
        } catch (IOException e) {
            toast("Save failed: " + e.getMessage());
        }
    }

    private void restoreTomlBak() {
        File file = new File(serverDir(), "pumpkin.toml");
        File bak = new File(serverDir(), "pumpkin.toml.bak");
        if (!bak.exists()) {
            toast("No pumpkin.toml.bak found yet");
            return;
        }
        confirm("Restore pumpkin.toml.bak?", "Replaces the current pumpkin.toml with your previous saved copy.", () -> {
            try {
                byte[] data = Files.readAllBytes(bak.toPath());
                Files.write(file.toPath(), data);
                loadTomlFile();
                toast("Restored from backup");
            } catch (IOException e) {
                toast("Restore failed: " + e.getMessage());
            }
        });
    }

    private LinearLayout.LayoutParams wrapWithMargin(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(l, t, r, b);
        return lp;
    }

    private View buildWorld() {
        View view = newPage("Profile: " + Profiles.active(this).name);

        LinearLayout worldCard = card();
        page = worldCard;
        text("BACKUPS & WORLD", 11, ACCENT, true).setPadding(0, 0, 0, dp(6));
        button("Back up world now", GREEN, v -> startJob(ServerService.BACKUP, null));
        buttonOutlined("Manage backups (restore / export / delete)", v -> chooseBackup());
        buttonOutlined("Import world backup (.zip)", v -> launchImportBackup());
        button("Make a new world", RED, v -> askNewWorld());
        text("Tip: export a backup to your Downloads folder so it stays safe even if you uninstall the app.",
            12, TEXT_MUTED, false);

        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout iconCard = card();
        page = iconCard;
        text("SERVER ICON (64×64 PNG)", 11, ACCENT, true).setPadding(0, 0, 0, dp(6));
        LinearLayout iconRow = new LinearLayout(this);
        iconRow.setOrientation(LinearLayout.HORIZONTAL);
        iconRow.setGravity(Gravity.CENTER_VERTICAL);
        iconCard.addView(iconRow);

        iconPreview = new ImageView(this);
        iconPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable prevBg = new GradientDrawable();
        prevBg.setColor(TERM_BG);
        prevBg.setCornerRadius(dp(12));
        prevBg.setStroke(dp(1), BORDER);
        iconPreview.setBackground(prevBg);
        LinearLayout.LayoutParams ipLp = new LinearLayout.LayoutParams(dp(56), dp(56));
        ipLp.setMargins(0, 0, dp(12), 0);
        iconRow.addView(iconPreview, ipLp);

        iconStatus = new TextView(this);
        iconStatus.setTextSize(13);
        iconStatus.setTextColor(TEXT_MUTED);
        iconRow.addView(iconStatus, new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        buttonOutlined("Pick icon from gallery", v -> launchPickIcon());
        buttonOutlined("Remove server icon", v -> {
            File iconFile = new File(serverDir(), "icon.png");
            if (iconFile.exists() && iconFile.delete()) toast("Server icon removed");
            else toast("No custom icon set");
            refreshIconPreview();
        });
        refreshIconPreview();

        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout softwareCard = card();
        page = softwareCard;
        text("SERVER SOFTWARE", 11, ACCENT, true).setPadding(0, 0, 0, dp(6));
        buttonOutlined("Update Pumpkin", v -> confirm("Update Pumpkin?",
            "Your world is backed up first. Players may then need a newer Minecraft version.",
            () -> startJob(ServerService.UPDATE, null)));
        return view;
    }

    private void refreshIconPreview() {
        if (iconPreview == null || iconStatus == null) return;
        File iconFile = new File(serverDir(), "icon.png");
        if (iconFile.exists()) {
            Bitmap bmp = BitmapFactory.decodeFile(iconFile.getAbsolutePath());
            if (bmp != null) {
                iconPreview.setImageBitmap(bmp);
                iconStatus.setText("Custom icon active (icon.png)");
                return;
            }
        }
        iconPreview.setImageResource(R.drawable.ic_pumpkin);
        iconStatus.setText("Default Pumpkin icon");
    }

    private View buildPlugins() {
        View view = newPage("Profile: " + Profiles.active(this).name + " • Restart after changes.");

        LinearLayout topCard = card();
        page = topCard;
        button("Install .wasm plugin from files", GREEN, v -> launchAddPlugin());
        text("Only install .wasm plugins built for PumpkinMC.", 12, TEXT_MUTED, false);

        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout listCard = card();
        page = listCard;
        text("INSTALLED PLUGINS", 11, ACCENT, true).setPadding(0, 0, 0, dp(6));
        pluginList = new LinearLayout(this);
        pluginList.setOrientation(LinearLayout.VERTICAL);
        listCard.addView(pluginList);
        refreshPlugins();
        return view;
    }

    private void refreshPlugins() {
        if (pluginList == null) return;
        pluginList.removeAllViews();
        File dir = new File(serverDir(), "plugins");
        File[] files = dir.listFiles((d, n) -> n.endsWith(".wasm") || n.endsWith(".wasm.disabled"));
        if (files == null || files.length == 0) {
            TextView empty = new TextView(this);
            empty.setText("No plugins installed yet.");
            empty.setTextSize(14);
            empty.setTextColor(TEXT_MUTED);
            pluginList.addView(empty);
            return;
        }
        Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File f : files) {
            boolean enabled = f.getName().endsWith(".wasm");
            String label = f.getName() + "  (" + Worlds.formatSize(f.length()) + ")  •  "
                + (enabled ? "ON" : "OFF");
            Button b = makeButton(label, enabled ? CARD_ALT : TERM_BG, enabled ? GREEN : BORDER,
                v -> pluginMenu(f, enabled));
            b.setTextSize(13);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(4), 0, dp(4));
            pluginList.addView(b, lp);
        }
    }

    private void pluginMenu(File file, boolean enabled) {
        String[] options = {enabled ? "Disable plugin" : "Enable plugin", "Delete plugin"};
        new AlertDialog.Builder(this).setTitle(file.getName())
            .setItems(options, (d, i) -> {
                if (i == 0) {
                    String newName = enabled
                        ? file.getName() + ".disabled"
                        : file.getName().substring(0, file.getName().length() - ".disabled".length());
                    File target = new File(file.getParentFile(), newName);
                    if (file.renameTo(target)) toast(enabled ? "Plugin disabled" : "Plugin enabled");
                    else toast("Could not update plugin");
                    refreshPlugins();
                } else {
                    confirm("Delete " + file.getName() + "?", "Removes the plugin file permanently.", () -> {
                        if (file.delete()) toast("Deleted");
                        else toast("Could not delete plugin");
                        refreshPlugins();
                    });
                }
            }).show();
    }

    private View buildTools() {
        View view = newPage("Server must be running. Type the exact player name.");

        LinearLayout toolsCard = card();
        page = toolsCard;
        EditText who = field("", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        who.setHint("Player name");
        String[][] actions = {
            {"Allow to join (friends list)", "whitelist add "},
            {"Remove from friends list", "whitelist remove "},
            {"Make admin", "op "},
            {"Remove admin", "deop "},
            {"Kick", "kick "},
            {"Ban", "ban "},
            {"Unban", "pardon "}};
        for (String[] action : actions) {
            int color = action[1].equals("ban ") ? RED : CARD_ALT;
            int stroke = action[1].equals("ban ") ? RED : BORDER;
            Button b = makeButton(action[0], color, stroke, v -> playerCommand(action[1], who.getText().toString()));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(5), 0, dp(5));
            page.addView(b, lp);
        }
        return view;
    }

    private View buildSettings() {
        SharedPreferences p = prefs();
        View view = newPage("Profile: " + Profiles.active(this).name + " • Applies on next start.");

        LinearLayout generalCard = card();
        page = generalCard;
        text("GENERAL", 11, ACCENT, true).setPadding(0, 0, 0, dp(6));
        text("Server name", 13, TEXT_MUTED, false);
        name = field(p.getString("name", "My Pocket Server"), InputType.TYPE_CLASS_TEXT);
        text("Max players (1–50)", 13, TEXT_MUTED, false);
        max = field(String.valueOf(p.getInt("players", 8)), InputType.TYPE_CLASS_NUMBER);
        text("Difficulty", 13, TEXT_MUTED, false);
        difficulty = spinner(difficulties, p.getString("difficulty", "Normal"));
        text("Game mode", 13, TEXT_MUTED, false);
        mode = spinner(modes, p.getString("gamemode", "Survival"));

        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout perfCard = card();
        page = perfCard;
        text("PERFORMANCE & NETWORK", 11, ACCENT, true).setPadding(0, 0, 0, dp(6));
        int vd = Math.max(4, Math.min(16, p.getInt("viewDistance", 8)));
        viewDistLabel = text("View distance: " + vd + " chunks", 13, TEXT_MAIN, false);
        viewDistBar = makeSeekBar(4, 16, vd, val -> viewDistLabel.setText("View distance: " + val + " chunks"));
        int sd = Math.max(4, Math.min(16, p.getInt("simDistance", 6)));
        simDistLabel = text("Simulation distance: " + sd + " chunks", 13, TEXT_MAIN, false);
        simDistBar = makeSeekBar(4, 16, sd, val -> simDistLabel.setText("Simulation distance: " + val + " chunks"));
        chunkCaching = toggleSwitch("Bedrock chunk caching", p.getBoolean("chunkCaching", true));
        onlineMode = toggleSwitch("Verify player accounts (online mode)", p.getBoolean("onlineMode", true));

        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout rulesCard = card();
        page = rulesCard;
        text("WORLD & DIMENSIONS", 11, ACCENT, true).setPadding(0, 0, 0, dp(4));
        allowNether = toggleSwitch("Allow Nether", p.getBoolean("allowNether", true));
        allowEnd = toggleSwitch("Allow End", p.getBoolean("allowEnd", true));
        int sp = Math.max(0, Math.min(64, p.getInt("spawnProtection", 16)));
        spawnProtLabel = text("Spawn protection radius: " + sp + " blocks", 13, TEXT_MAIN, false);
        spawnProtBar = makeSeekBar(0, 64, sp, val -> spawnProtLabel.setText("Spawn protection radius: " + val + " blocks"));
        pvp = toggleSwitch("Players can hurt each other (PvP)", p.getBoolean("pvp", true));
        hardcore = toggleSwitch("Hardcore", p.getBoolean("hardcore", false));
        friendsOnly = toggleSwitch("Only friends on my list can join", p.getBoolean("friendsOnly", false));

        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout safetyCard = card();
        page = safetyCard;
        text("SAFETY, BACKUPS & SCHEDULE", 11, ACCENT, true).setPadding(0, 0, 0, dp(4));
        restart = toggleSwitch("Restart if the server crashes", p.getBoolean("restart", true));

        text("Scheduled auto-restart", 13, TEXT_MUTED, false);
        int savedHours = p.getInt("restartHours", 0);
        String selRestart = restartLabels[0];
        for (int i = 0; i < restartValues.length; i++) if (restartValues[i] == savedHours) selRestart = restartLabels[i];
        restartSchedule = spinner(restartLabels, selRestart);

        autoBackup = toggleSwitch("Auto-backup world when server stops (optional)", p.getBoolean("autoBackup", false));
        text("Backup retention", 13, TEXT_MUTED, false);
        int savedKeep = p.getInt("backupKeep", 5);
        String selKeep = keepLabels[1];
        for (int i = 0; i < keepValues.length; i++) if (keepValues[i] == savedKeep) selKeep = keepLabels[i];
        backupKeep = spinner(keepLabels, selKeep);

        buttonOutlined("Open phone battery settings (set Unrestricted)", v -> openBatterySettings());
        telemetry = toggleSwitch("Send anonymous usage data to Pumpkin", p.getBoolean("telemetry", false));

        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout guardCard = card();
        page = guardCard;
        text("PROTECTION & ALERTS (ALL PROFILES)", 11, ACCENT, true).setPadding(0, 0, 0, dp(4));
        SharedPreferences g = globalPrefs();
        text("Overheat protection (battery temperature)", 13, TEXT_MUTED, false);
        heatLimit = spinner(heatLabels, labelFor(heatLabels, heatValues, g.getInt("heatLimit", 45)));
        text("Low battery protection (when not charging)", 13, TEXT_MUTED, false);
        batteryLimit = spinner(lowLabels, labelFor(lowLabels, lowValues, g.getInt("batteryLimit", 15)));
        text("Back up while running (keeps the newest 5)", 13, TEXT_MUTED, false);
        backupEvery = spinner(everyLabels, labelFor(everyLabels, everyValues, g.getInt("backupHours", 0)));
        joinAlerts = toggleSwitch("Notify me when a player joins", g.getBoolean("joinAlerts", true));

        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout updateCard = card();
        page = updateCard;
        text("APP UPDATES", 11, ACCENT, true).setPadding(0, 0, 0, dp(4));
        text("Version " + APP_VERSION + ". New versions are checked for automatically.", 13, TEXT_MUTED, false);
        buttonOutlined("Check for updates now", v -> checkForUpdates(true));
        return view;
    }

    private void checkForUpdates(boolean notifyIfLatest) {
        bgPool.execute(() -> {
            Updates.ReleaseInfo info = Updates.check(UPDATE_REPO, APP_VERSION);
            handler.post(() -> {
                if (info != null) {
                    updateUrl = info.url;
                    updateText.setText("Update available: v" + info.version + " (you have v" + APP_VERSION + ")");
                    updateBanner.setVisibility(View.VISIBLE);
                    if (notifyIfLatest) {
                        toast("Update found: v" + info.version);
                        show(home);
                    }
                } else if (notifyIfLatest) {
                    toast("No newer version found (you have v" + APP_VERSION + ")");
                }
            });
        });
    }

    private interface IntConsumer { void accept(int value); }

    private SeekBar makeSeekBar(int min, int max, int currentVal, IntConsumer onChange) {
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(currentVal - min);
        bar.setPadding(dp(4), dp(8), dp(4), dp(12));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                onChange.accept(min + progress);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        page.addView(bar);
        return bar;
    }

    private View buildRemote() {
        SharedPreferences p = globalPrefs();
        View view = newPage("Uses playit.gg (shared across all profiles).");

        LinearLayout mainCard = card();
        page = mainCard;
        text("PLAYIT.GG CONNECTION", 11, ACCENT, true).setPadding(0, 0, 0, dp(4));
        tunnelOn = toggleSwitch("Use playit.gg", p.getBoolean("tunnel", false));
        text("Agent secret key (keep it private)", 13, TEXT_MUTED, false);
        playitKey = field(p.getString("playitKey", ""),
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        playitKey.setHint("Paste SECRET_KEY here");
        text("Java public address", 13, TEXT_MUTED, false);
        playitAddress = field(p.getString("publicAddress", ""),
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        playitAddress.setHint("e.g. your-server.tun.ply.gg");

        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout bedrockCard = card();
        page = bedrockCard;
        text("BEDROCK TUNNEL (EXPERIMENTAL)", 11, ACCENT, true).setPadding(0, 0, 0, dp(4));
        text("Pumpkin's Bedrock (NetherNet) needs to listen on the same port number playit gives your tunnel.",
            12, TEXT_MUTED, false);
        text("Bedrock public address", 13, TEXT_MUTED, false);
        bedrockAddress = field(p.getString("bedrockAddress", ""),
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        bedrockAddress.setHint("e.g. your-server.gl.at.ply.gg:12345");
        text("Bedrock tunnel port (1024–65535)", 13, TEXT_MUTED, false);
        bedrockPort = field(String.valueOf(p.getInt("bedrockPort", 19132)),
            InputType.TYPE_CLASS_NUMBER);
        text("Bedrock external IP (optional)", 13, TEXT_MUTED, false);
        bedrockExternalIp = field(p.getString("bedrockExternalIp", ""),
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        bedrockExternalIp.setHint("Leave empty for auto-detect");

        page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        button("Save settings", GREEN, v -> {
            saveRemote();
            toast("Saved");
            show(home);
        });
        return view;
    }

    private void saveRemote() {
        int bPort;
        try { bPort = Integer.parseInt(bedrockPort.getText().toString().trim()); }
        catch (NumberFormatException e) { bPort = 19132; }
        if (bPort < 1024 || bPort > 65535) bPort = 19132;
        bedrockPort.setText(String.valueOf(bPort));
        globalPrefs().edit()
            .putBoolean("tunnel", tunnelOn.isChecked())
            .putString("playitKey", playitKey.getText().toString().trim())
            .putString("publicAddress", playitAddress.getText().toString().trim())
            .putString("bedrockAddress", bedrockAddress.getText().toString().trim())
            .putInt("bedrockPort", bPort)
            .putString("bedrockExternalIp", bedrockExternalIp.getText().toString().trim())
            .apply();
    }

    private View buildShell() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(6), pad, dp(6));
        column.addView(bar);
        ImageButton menu = new ImageButton(this);
        menu.setImageResource(R.drawable.ic_menu);
        menu.setContentDescription("Menu");
        menu.setBackground(pressable(rounded(BG, 0, 24)));
        menu.setOnClickListener(v -> openDrawer(true));
        bar.addView(menu, new LinearLayout.LayoutParams(dp(48), dp(48)));
        barTitle = new TextView(this);
        barTitle.setTextSize(20);
        barTitle.setTextColor(TEXT_MAIN);
        barTitle.setTypeface(null, Typeface.BOLD);
        barTitle.setPadding(dp(8), 0, 0, 0);
        bar.addView(barTitle, new LinearLayout.LayoutParams(0, -2, 1f));

        LinearLayout pill = new LinearLayout(this);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(12), dp(6), dp(12), dp(6));
        pill.setBackground(rounded(CARD_ALT, BORDER, 99));
        bar.addView(pill);
        statusDot = new View(this);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(TEXT_MUTED);
        statusDot.setBackground(dot);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dlp.setMargins(0, 0, dp(6), 0);
        pill.addView(statusDot, dlp);
        statusText = new TextView(this);
        statusText.setText("Stopped");
        statusText.setTextSize(12);
        statusText.setTextColor(TEXT_MAIN);
        statusText.setMaxWidth(dp(130));
        statusText.setSingleLine(true);
        statusText.setEllipsize(TextUtils.TruncateAt.END);
        pill.addView(statusText);

        content = new FrameLayout(this);
        column.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));

        scrim = new View(this);
        scrim.setBackgroundColor(0xAA000000);
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(v -> openDrawer(false));
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        buildDrawer(root);
        return root;
    }

    private void buildDrawer(FrameLayout root) {
        drawer = new ScrollView(this);
        drawer.setBackgroundColor(CARD);
        drawer.setClickable(true);
        drawer.setVisibility(View.GONE);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(12), dp(16), dp(12), dp(20));
        drawer.addView(list);
        int width = Math.min(dp(290), getResources().getDisplayMetrics().widthPixels * 4 / 5);
        root.addView(drawer, new FrameLayout.LayoutParams(width, -1));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(8), 0, 0, dp(14));
        list.addView(header);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_pumpkin);
        header.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView title = new TextView(this);
        title.setText("Pocket Pumpkin\nv" + APP_VERSION);
        title.setTextSize(16);
        title.setTextColor(TEXT_MAIN);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(dp(12), 0, 0, 0);
        header.addView(title);

        section(list, "SERVER");
        item(list, "Home", R.drawable.ic_home, () -> home, null);
        item(list, "Full console", R.drawable.ic_console, () -> console, null);
        item(list, "My servers", R.drawable.ic_profiles, () -> profiles, null);
        item(list, "Player tools", R.drawable.ic_players, () -> tools, null);
        item(list, "World & backups", R.drawable.ic_world, () -> world, null);
        item(list, "Plugins", R.drawable.ic_plugin, () -> plugins, null);
        section(list, "APP");
        item(list, "Join from anywhere", R.drawable.ic_link, () -> remote, null);
        item(list, "Settings", R.drawable.ic_settings, () -> settings, null);
        item(list, "Edit pumpkin.toml", R.drawable.ic_edit, () -> tomlEditor, null);
        item(list, "Server files", R.drawable.ic_folder, null, this::openFiles);
        item(list, "Setup guide", R.drawable.ic_guide, null, () -> {
            if (ServerService.busy) toast("Stop the server first");
            else {
                show(home);
                runSetup();
            }
        });
        item(list, "Check for updates", R.drawable.ic_update, null, () -> checkForUpdates(true));
    }

    private void section(LinearLayout list, String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(11);
        t.setTextColor(TEXT_MUTED);
        t.setTypeface(null, Typeface.BOLD);
        t.setPadding(dp(12), dp(10), 0, dp(4));
        list.addView(t);
    }

    /** One sidebar row. It either opens a page or runs an action. */
    private void item(LinearLayout list, String label, int icon, Supplier<View> target, Runnable action) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(15);
        t.setTextColor(TEXT_MAIN);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(12), dp(12), dp(12), dp(12));
        t.setCompoundDrawablesWithIntrinsicBounds(icon, 0, 0, 0);
        t.setCompoundDrawablePadding(dp(16));
        t.setBackground(pressable(rounded(CARD, 0, 12)));
        t.setOnClickListener(v -> {
            openDrawer(false);
            if (target != null) show(target.get());
            else action.run();
        });
        list.addView(t, new LinearLayout.LayoutParams(-1, -2));
        if (target != null) {
            menuItems.add(t);
            // Pages get rebuilt when the profile changes, so look them up each time.
            t.setTag(target);
        }
    }

    private void openDrawer(boolean open) {
        if (open) {
            hideKeyboard();
            for (TextView t : menuItems) {
                boolean here = ((Supplier<?>) t.getTag()).get() == current;
                t.setBackground(pressable(rounded(here ? CARD_ALT : CARD, here ? ACCENT : 0, 12)));
            }
            drawer.setVisibility(View.VISIBLE);
            scrim.setVisibility(View.VISIBLE);
            drawer.setTranslationX(-drawer.getLayoutParams().width);
            drawer.animate().translationX(0).setDuration(180).withEndAction(null);
        } else if (drawer.getVisibility() == View.VISIBLE) {
            scrim.setVisibility(View.GONE);
            drawer.animate().translationX(-drawer.getLayoutParams().width).setDuration(150)
                .withEndAction(() -> drawer.setVisibility(View.GONE));
        }
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus == null) return;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(), 0);
        focus.clearFocus();
    }

    private String titleFor(View view) {
        if (view == console) return "Console";
        if (view == profiles) return "My servers";
        if (view == tools) return "Player tools";
        if (view == world) return "World & backups";
        if (view == plugins) return "Plugins";
        if (view == remote) return "Join from anywhere";
        if (view == settings) return "Settings";
        if (view == tomlEditor) return "pumpkin.toml";
        return "Pocket Pumpkin";
    }

    private void show(View view) {
        if (current == remote && view != remote) saveRemote();
        if (current == settings && view != settings) {
            save();
            refreshProfiles();
        }
        hideKeyboard();
        current = view;
        content.removeAllViews();
        content.addView(view);
        barTitle.setText(titleFor(view));
        if (view == home) scrollToEnd(homeLogScroll);
        if (view == console) scrollToEnd(logScroll);
        if (view == world) refreshIconPreview();
        if (view == plugins) refreshPlugins();
        if (view == profiles) refreshProfiles();
        if (view == tomlEditor) loadTomlFile();
    }

    @Override public void onBackPressed() {
        if (drawer.getVisibility() == View.VISIBLE) openDrawer(false);
        else if (current != home) show(home);
        else super.onBackPressed();
    }

    private void save() {
        int count;
        try { count = Integer.parseInt(max.getText().toString()); }
        catch (NumberFormatException e) { count = 8; }
        count = Math.max(1, Math.min(50, count));
        max.setText(String.valueOf(count));
        int keepIdx = Math.max(0, Math.min(keepValues.length - 1, backupKeep.getSelectedItemPosition()));
        int restIdx = Math.max(0, Math.min(restartValues.length - 1, restartSchedule.getSelectedItemPosition()));
        prefs().edit()
            .putString("name", name.getText().toString())
            .putInt("players", count)
            .putString("difficulty", (String) difficulty.getSelectedItem())
            .putString("gamemode", (String) mode.getSelectedItem())
            .putInt("viewDistance", 4 + viewDistBar.getProgress())
            .putInt("simDistance", 4 + simDistBar.getProgress())
            .putBoolean("chunkCaching", chunkCaching.isChecked())
            .putBoolean("onlineMode", onlineMode.isChecked())
            .putBoolean("allowNether", allowNether.isChecked())
            .putBoolean("allowEnd", allowEnd.isChecked())
            .putInt("spawnProtection", spawnProtBar.getProgress())
            .putBoolean("pvp", pvp.isChecked())
            .putBoolean("hardcore", hardcore.isChecked())
            .putBoolean("friendsOnly", friendsOnly.isChecked())
            .putBoolean("restart", restart.isChecked())
            .putInt("restartHours", restartValues[restIdx])
            .putBoolean("autoBackup", autoBackup.isChecked())
            .putInt("backupKeep", keepValues[keepIdx])
            .putBoolean("telemetry", telemetry.isChecked())
            .apply();
        globalPrefs().edit()
            .putInt("heatLimit", heatValues[Math.max(0, heatLimit.getSelectedItemPosition())])
            .putInt("batteryLimit", lowValues[Math.max(0, batteryLimit.getSelectedItemPosition())])
            .putInt("backupHours", everyValues[Math.max(0, backupEvery.getSelectedItemPosition())])
            .putBoolean("joinAlerts", joinAlerts.isChecked())
            .apply();
    }

    private void toggle() {
        Intent intent = new Intent(this, ServerService.class);
        if (ServerService.busy) startService(intent.setAction(ServerService.STOP));
        else startForegroundService(intent);
    }

    private void startJob(String action, String value) {
        if (ServerService.busy) {
            toast("Stop the server first, or wait for the current task");
            return;
        }
        startForegroundService(new Intent(this, ServerService.class)
            .setAction(action).putExtra("value", value));
        show(home);
    }

    private void chooseBackup() {
        File dir = serverDir();
        List<String> names = Worlds.backups(dir);
        if (names.isEmpty()) { toast("No backups yet"); return; }
        String[] labels = new String[names.size()];
        for (int i = 0; i < names.size(); i++) {
            File f = Worlds.backupFile(dir, names.get(i));
            labels[i] = names.get(i) + "  (" + Worlds.formatSize(f.length()) + ")";
        }
        new AlertDialog.Builder(this).setTitle("Backups")
            .setItems(labels, (d, i) -> backupActionMenu(names.get(i))).show();
    }

    private void backupActionMenu(String backupName) {
        String[] actions = {"Restore this backup", "Export copy to phone (Downloads/Drive)", "Delete backup"};
        new AlertDialog.Builder(this).setTitle(backupName)
            .setItems(actions, (d, i) -> {
                if (i == 0) {
                    confirm("Restore " + backupName + "?",
                        "This replaces the current world (it backs up first).",
                        () -> startJob(ServerService.RESTORE, backupName));
                } else if (i == 1) {
                    pendingExportBackup = backupName;
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("application/zip");
                    intent.putExtra(Intent.EXTRA_TITLE, "PocketPumpkin_" + backupName);
                    try { startActivityForResult(intent, REQ_EXPORT_BACKUP); }
                    catch (ActivityNotFoundException e) { toast("No file picker available"); }
                } else {
                    confirm("Delete " + backupName + "?", "This cannot be undone.", () -> {
                        if (Worlds.deleteBackup(serverDir(), backupName)) toast("Backup deleted");
                        else toast("Could not delete backup");
                    });
                }
            }).show();
    }

    private void launchImportBackup() {
        if (ServerService.busy) { toast("Stop the server first"); return; }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try { startActivityForResult(intent, REQ_IMPORT_BACKUP); }
        catch (ActivityNotFoundException e) { toast("No file picker available"); }
    }

    private void launchPickIcon() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try { startActivityForResult(intent, REQ_PICK_ICON); }
        catch (ActivityNotFoundException e) { toast("No photo picker available"); }
    }

    private void launchAddPlugin() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try { startActivityForResult(intent, REQ_ADD_PLUGIN); }
        catch (ActivityNotFoundException e) { toast("No file picker available"); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();

        if (req == REQ_EXPORT_BACKUP && pendingExportBackup != null) {
            final String name = pendingExportBackup;
            pendingExportBackup = null;
            bgPool.execute(() -> {
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) throw new IOException("Cannot write file");
                    Worlds.exportTo(serverDir(), name, out);
                    handler.post(() -> toast("Backup exported!"));
                } catch (IOException e) {
                    handler.post(() -> toast("Export failed: " + e.getMessage()));
                }
            });
        } else if (req == REQ_IMPORT_BACKUP) {
            bgPool.execute(() -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException("Cannot read file");
                    String imported = Worlds.importBackup(serverDir(), in);
                    handler.post(() -> confirm("Restore imported world?",
                        "Imported as " + imported + ". Restore it now? (Your current world will be backed up first.)",
                        () -> startJob(ServerService.RESTORE, imported)));
                } catch (IOException e) {
                    handler.post(() -> toast("Import failed: " + e.getMessage()));
                }
            });
        } else if (req == REQ_PICK_ICON) {
            bgPool.execute(() -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException("Cannot read image");
                    Bitmap raw = BitmapFactory.decodeStream(in);
                    if (raw == null) throw new IOException("Invalid image file");
                    int size = Math.min(raw.getWidth(), raw.getHeight());
                    int x = (raw.getWidth() - size) / 2;
                    int y = (raw.getHeight() - size) / 2;
                    Bitmap square = Bitmap.createBitmap(raw, x, y, size, size);
                    Bitmap scaled = Bitmap.createScaledBitmap(square, 64, 64, true);
                    try (FileOutputStream out = new FileOutputStream(new File(serverDir(), "icon.png"))) {
                        scaled.compress(Bitmap.CompressFormat.PNG, 100, out);
                    }
                    handler.post(() -> {
                        toast("Server icon saved! Restart server to apply.");
                        refreshIconPreview();
                    });
                } catch (IOException e) {
                    handler.post(() -> toast("Could not save icon: " + e.getMessage()));
                }
            });
        } else if (req == REQ_ADD_PLUGIN) {
            final String fileName = resolveDisplayName(uri);
            if (!fileName.toLowerCase(Locale.US).endsWith(".wasm")) {
                toast("Please select a .wasm plugin file");
                return;
            }
            bgPool.execute(() -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException("Cannot read file");
                    File dir = new File(serverDir(), "plugins");
                    dir.mkdirs();
                    String safeName = fileName.replaceAll("[^A-Za-z0-9._-]", "_");
                    try (FileOutputStream out = new FileOutputStream(new File(dir, safeName))) {
                        Worlds.copy(in, out);
                    }
                    handler.post(() -> {
                        toast("Plugin installed! Restart server to load.");
                        refreshPlugins();
                    });
                } catch (IOException e) {
                    handler.post(() -> toast("Install failed: " + e.getMessage()));
                }
            });
        }
    }

    private String resolveDisplayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Throwable ignored) {}
        String last = uri.getLastPathSegment();
        return last == null ? "plugin.wasm" : last;
    }

    private void askNewWorld() {
        EditText seed = new EditText(this);
        seed.setHint("Seed (leave empty for random)");
        new AlertDialog.Builder(this).setTitle("Make a new world?")
            .setMessage("The current world is backed up, then replaced.")
            .setView(seed)
            .setPositiveButton("Make it", (d, i) ->
                startJob(ServerService.NEW_WORLD, seed.getText().toString().trim()))
            .setNegativeButton("Cancel", null).show();
    }

    private void confirm(String title, String message, Runnable yes) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setPositiveButton("Yes", (d, i) -> yes.run())
            .setNegativeButton("Cancel", null).show();
    }

    private void playerCommand(String start, String player) {
        String value = player.trim();
        if (!value.matches("[A-Za-z0-9_.]{1,32}")) {
            toast("Type a name without spaces (use _ instead)");
        } else if (!ServerService.busy || ServerService.job) {
            toast("Start the server first");
        } else {
            ServerService.send(start + value);
            toast("Sent. The console shows the result.");
        }
    }

    private void playerMenu(String player) {
        String[] labels = {"Make admin", "Remove admin", "Add to friends list", "Kick", "Ban"};
        String[] commands = {"op ", "deop ", "whitelist add ", "kick ", "ban "};
        new AlertDialog.Builder(this).setTitle(player)
            .setItems(labels, (d, i) -> {
                if (commands[i].equals("ban ")) {
                    confirm("Ban " + player + "?", "You can unban them in Player tools.",
                        () -> playerCommand(commands[i], player));
                } else {
                    playerCommand(commands[i], player);
                }
            }).show();
    }

    private EditText commandBox() {
        EditText box = new EditText(this);
        box.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        box.setHint("Type a command, e.g. help");
        box.setTextColor(TEXT_MAIN);
        box.setHintTextColor(TEXT_MUTED);
        box.setTextSize(14);
        box.setImeOptions(EditorInfo.IME_ACTION_SEND);
        box.setPadding(dp(14), dp(12), dp(14), dp(12));
        styleInput(box);
        box.setOnEditorActionListener((v, action, event) -> {
            sendCommand(box);
            return true;
        });
        return box;
    }

    private void sendCommand(EditText box) {
        String value = box.getText().toString().trim();
        if (value.startsWith("/")) value = value.substring(1);
        if (value.isEmpty()) return;
        ServerService.send(value);
        box.setText("");
    }

    /** scrollTo rather than fullScroll, so the typing box keeps the keyboard. */
    private void scrollToEnd(ScrollView scroll) {
        if (autoScroll != null && !autoScroll.isChecked()) return;
        scroll.post(() -> scroll.scrollTo(0, scroll.getChildAt(0).getHeight()));
    }

    private void renderHomeLog(String raw) {
        String tail = raw;
        if (tail.length() > 6000) {
            tail = tail.substring(tail.indexOf('\n', tail.length() - 6000) + 1);
        }
        homeLog.setText(tail.isEmpty() ? "Press Start and messages appear here." : colorizeLog(tail));
        scrollToEnd(homeLogScroll);
    }

    private void openFiles() {
        Uri uri = DocumentsContract.buildRootUri(FilesProvider.AUTHORITY, FilesProvider.ROOT);
        try {
            startActivity(new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, DocumentsContract.Root.MIME_TYPE_ITEM));
        } catch (ActivityNotFoundException | SecurityException e) {
            toast("Open your Files app and choose Pocket Pumpkin in the menu");
        }
    }

    private void copyText(String label, String value) {
        getSystemService(ClipboardManager.class)
            .setPrimaryClip(ClipData.newPlainText(label, value));
        toast("Copied");
    }

    private static CharSequence colorizeLog(String raw) {
        SpannableStringBuilder out = new SpannableStringBuilder(raw);
        int start = 0;
        int len = raw.length();
        while (start < len) {
            int end = raw.indexOf('\n', start);
            if (end < 0) end = len;
            String line = raw.substring(start, end);
            int color = 0;
            if (line.contains("ERROR") || line.contains("FATAL")) color = RED;
            else if (line.contains("WARN")) color = AMBER;
            else if (line.startsWith("[playit]")) color = CYAN;
            else if (line.startsWith("[backup]") || line.startsWith("[restart]")) color = GREEN;
            else if (line.startsWith("> ")) color = ACCENT;
            if (color != 0 && end > start) {
                out.setSpan(new ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            start = end + 1;
        }
        return out;
    }

    private static float parseFloatLead(String s) {
        try {
            String num = s.replaceAll("[^0-9.]", "");
            return num.isEmpty() ? 0f : Float.parseFloat(num);
        } catch (NumberFormatException e) {
            return 0f;
        }
    }

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            boolean busy = ServerService.busy;
            boolean job = ServerService.job;
            statusText.setText(ServerService.status);
            ((GradientDrawable) statusDot.getBackground()).setColor(
                job ? AMBER : busy ? GREEN : TEXT_MUTED);
            power.setText(job ? "PLEASE WAIT..." : busy ? "STOP SERVER" : "START SERVER");
            power.setEnabled(!job);
            paint(power, job ? GREY : busy ? RED : GREEN, job ? BORDER : busy ? RED : GREEN);

            ip = localIp();
            int bPort = ServerService.activeBedrockPort(globalPrefs());
            address.setText(ip == null ? "Connect to Wi-Fi first" : ip + ":25565");
            addressSub.setText("Java: port 25565  •  Bedrock: port " + bPort);

            boolean tunnelEnabled = globalPrefs().getBoolean("tunnel", false);
            String javaAddr = globalPrefs().getString("publicAddress", "");
            String bedrockAddr = globalPrefs().getString("bedrockAddress", "");
            publicJavaText.setText(tunnelEnabled && !javaAddr.isEmpty()
                ? "Java: " + javaAddr : "Java: not set up");
            copyPublicJava.setVisibility(tunnelEnabled && !javaAddr.isEmpty() ? View.VISIBLE : View.GONE);
            publicBedrockText.setText(tunnelEnabled && !bedrockAddr.isEmpty()
                ? "Bedrock: " + bedrockAddr : "Bedrock: not set up");
            copyPublicBedrock.setVisibility(tunnelEnabled && !bedrockAddr.isEmpty() ? View.VISIBLE : View.GONE);

            showPlayers(ServerService.players());

            String trouble = ServerService.problem;
            problemCard.setVisibility(trouble == null ? View.GONE : View.VISIBLE);
            if (trouble != null) problemText.setText(trouble);

            String latest = ServerService.log();
            if (!latest.equals(lastRawLog)) {
                lastRawLog = latest;
                renderConsole(latest, true);
                renderHomeLog(latest);
            }

            if (current == home && !sampling) {
                final boolean doPing = (tickCount % 4 == 0);
                sampling = true;
                final long pid = ServerService.serverPid();
                final long started = ServerService.startedAtMs();
                bgPool.execute(() -> {
                    Stats.Snapshot snap = Stats.sample(MainActivity.this, pid, started, doPing);
                    handler.post(() -> {
                        ramValue.setText(snap.ramMain);
                        ramSub.setText(snap.ramSub);
                        ramSpark.push(parseFloatLead(snap.ramMain));

                        cpuValue.setText(snap.cpuMain);
                        cpuSub.setText(snap.cpuSub);
                        cpuSpark.push(parseFloatLead(snap.cpuMain));

                        uptimeValue.setText(snap.uptimeMain);
                        uptimeSub.setText(started > 0 ? "Running" : "Stopped");
                        tempValue.setText(snap.tempMain);
                        tempSub.setText(snap.tempSub);
                        if (snap.tempC > 0) {
                            tempValue.setTextColor(
                                snap.tempC < 38f ? GREEN : snap.tempC < 43f ? AMBER : RED);
                        }
                        batValue.setText(snap.batMain);
                        batSub.setText(snap.batSub);
                        if (snap.pingMain != null) {
                            pingValue.setText(snap.pingMain);
                            pingSub.setText(snap.pingSub);
                            int pc = snap.pingMs < 0 ? RED
                                : snap.pingMs < 80 ? GREEN
                                : snap.pingMs < 150 ? AMBER : RED;
                            pingValue.setTextColor(pc);
                            pingSpark.setColor(pc);
                            pingSpark.push(snap.pingMs < 0 ? 0f : snap.pingMs);
                        }
                        sampling = false;
                    });
                });
            }
            tickCount++;
            handler.postDelayed(this, 1000);
        }
    };

    private void showPlayers(List<String> players) {
        if (players.equals(shownPlayers)) return;
        shownPlayers = players;
        playerList.removeAllViews();
        if (players.isEmpty()) {
            TextView none = new TextView(this);
            none.setText("Nobody online yet");
            none.setTextSize(14);
            none.setTextColor(TEXT_MUTED);
            none.setPadding(0, dp(2), 0, dp(2));
            playerList.addView(none);
            return;
        }
        for (String player : players) {
            Button b = makeButton(player + "  ›", CARD_ALT, BORDER, v -> playerMenu(player));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(4), 0, dp(4));
            playerList.addView(b, lp);
        }
    }

    @Override protected void onResume() { super.onResume(); refresh.run(); }

    @Override protected void onPause() {
        handler.removeCallbacks(refresh);
        if (current == settings) save();
        if (current == remote) saveRemote();
        super.onPause();
    }

    @Override protected void onDestroy() {
        bgPool.shutdownNow();
        super.onDestroy();
    }

    private static String localIp() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.getName().matches("(wlan|ap|swlan).*")) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (a instanceof Inet4Address) return a.getHostAddress();
                }
            }
        } catch (SocketException e) {
            return null;
        }
        return null;
    }

    private void toast(String value) {
        Toast.makeText(this, value, Toast.LENGTH_LONG).show();
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, dp(6), 0, dp(3));
        page.addView(t);
        return t;
    }

    private GradientDrawable rounded(int color, int strokeColor, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        if (strokeColor != 0) shape.setStroke(dp(1), strokeColor);
        return shape;
    }

    private Drawable pressable(Drawable shape) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), shape, null);
    }

    private void paint(Button b, int color, int strokeColor) {
        b.setBackground(pressable(rounded(color, strokeColor, 14)));
    }

    private Button makeButton(String value, int color, int strokeColor, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(value);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setPadding(dp(16), dp(10), dp(16), dp(10));
        b.setTextColor(TEXT_MAIN);
        b.setTextSize(14);
        b.setOnClickListener(action);
        paint(b, color, strokeColor);
        return b;
    }

    private Button button(String value, int color, View.OnClickListener action) {
        Button b = makeButton(value, color, color, action);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(5), 0, dp(5));
        page.addView(b, lp);
        return b;
    }

    private Button buttonOutlined(String value, View.OnClickListener action) {
        Button b = makeButton(value, CARD_ALT, BORDER, action);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(4));
        page.addView(b, lp);
        return b;
    }

    private void styleInput(EditText e) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(TERM_BG);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), BORDER);
        e.setBackground(bg);
    }

    private EditText field(String value, int type) {
        EditText e = new EditText(this);
        e.setInputType(type);
        e.setText(value);
        e.setTextColor(TEXT_MAIN);
        e.setHintTextColor(TEXT_MUTED);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        styleInput(e);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(2), 0, dp(8));
        page.addView(e, lp);
        return e;
    }

    private Spinner spinner(String[] options, String selected) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
            this, android.R.layout.simple_spinner_dropdown_item, options);
        s.setAdapter(adapter);
        for (int i = 0; i < options.length; i++) {
            if (options[i].equals(selected)) s.setSelection(i);
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(TERM_BG);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), BORDER);
        s.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(2), 0, dp(8));
        page.addView(s, lp);
        return s;
    }

    private Switch toggleSwitch(String label, boolean on) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextColor(TEXT_MAIN);
        s.setTextSize(14);
        s.setChecked(on);
        s.setPadding(0, dp(10), 0, dp(10));
        page.addView(s);
        return s;
    }
}
