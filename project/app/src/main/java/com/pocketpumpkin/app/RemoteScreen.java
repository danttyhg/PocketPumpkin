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
final class RemoteScreen {
    private RemoteScreen() {}

    static View build(MainActivity ui) {
        SharedPreferences p = ui.globalPrefs();
        View view = ui.newPage("Uses playit.gg (shared across all profiles).");

        LinearLayout mainCard = ui.card();
        ui.page = mainCard;
        ui.text("PLAYIT.GG CONNECTION", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.button("Connect playit.gg automatically", MainActivity.ACCENT, v -> PlayitClaim.start(ui));
        ui.buttonOutlined("Open playit.gg dashboard", v -> {
            try {
                ui.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://playit.gg/account/tunnels")));
            } catch (ActivityNotFoundException e) {
                ui.toast("No browser found");
            }
        });
        ui.tunnelOn = ui.toggleSwitch("Use playit.gg", p.getBoolean("tunnel", false));
        ui.text("Agent secret key (keep it private)", 13, MainActivity.TEXT_MUTED, false);
        ui.playitKey = ui.field(p.getString("playitKey", ""),
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        ui.playitKey.setHint("Paste SECRET_KEY here");
        ui.text("Java public address", 13, MainActivity.TEXT_MUTED, false);
        ui.playitAddress = ui.field(p.getString("publicAddress", ""),
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        ui.playitAddress.setHint("e.g. your-server.tun.ply.gg");

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        LinearLayout bedrockCard = ui.card();
        ui.page = bedrockCard;
        ui.text("BEDROCK TUNNEL (EXPERIMENTAL)", 11, MainActivity.ACCENT, true).setPadding(0, 0, 0, ui.dp(4));
        ui.text("Pumpkin's Bedrock (NetherNet) needs to listen on the same port number playit gives your tunnel.",
            12, MainActivity.TEXT_MUTED, false);
        ui.text("Bedrock public address", 13, MainActivity.TEXT_MUTED, false);
        ui.bedrockAddress = ui.field(p.getString("bedrockAddress", ""),
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        ui.bedrockAddress.setHint("e.g. your-server.gl.at.ply.gg:12345");
        ui.text("Bedrock tunnel port (1024–65535)", 13, MainActivity.TEXT_MUTED, false);
        ui.bedrockPort = ui.field(String.valueOf(p.getInt("bedrockPort", 19132)),
            InputType.TYPE_CLASS_NUMBER);
        ui.text("Bedrock external IP (optional)", 13, MainActivity.TEXT_MUTED, false);
        ui.bedrockExternalIp = ui.field(p.getString("bedrockExternalIp", ""),
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        ui.bedrockExternalIp.setHint("Leave empty for auto-detect");

        ui.page = (LinearLayout) ((ScrollView) view).getChildAt(0);
        ui.button("Save settings", MainActivity.GREEN, v -> {
            RemoteScreen.save(ui);
            ui.toast("Saved");
            ui.show(ui.home);
        });
        return view;
    }

    static void save(MainActivity ui) {
        int bPort;
        try { bPort = Integer.parseInt(ui.bedrockPort.getText().toString().trim()); }
        catch (NumberFormatException e) { bPort = 19132; }
        if (bPort < 1024 || bPort > 65535) bPort = 19132;
        ui.bedrockPort.setText(String.valueOf(bPort));
        ui.globalPrefs().edit()
            .putBoolean("tunnel", ui.tunnelOn.isChecked())
            .putString("playitKey", ui.playitKey.getText().toString().trim())
            .putString("publicAddress", ui.playitAddress.getText().toString().trim())
            .putString("bedrockAddress", ui.bedrockAddress.getText().toString().trim())
            .putInt("bedrockPort", bPort)
            .putString("bedrockExternalIp", ui.bedrockExternalIp.getText().toString().trim())
            .apply();
    }

}
