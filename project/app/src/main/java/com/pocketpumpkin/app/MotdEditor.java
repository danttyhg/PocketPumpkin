package com.pocketpumpkin.app;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Visual Minecraft MOTD builder with live § color and formatting preview. */
final class MotdEditor {
    private static final String[] COLOR_CODES = {
        "0", "1", "2", "3", "4", "5", "6", "7",
        "8", "9", "a", "b", "c", "d", "e", "f"
    };
    private static final int[] COLOR_VALUES = {
        0xFF000000, 0xFF0000AA, 0xFF00AA00, 0xFF00AAAA,
        0xFFAA0000, 0xFFAA00AA, 0xFFFFAA00, 0xFFAAAAAA,
        0xFF555555, 0xFF5555FF, 0xFF55FF55, 0xFF55FFFF,
        0xFFFF5555, 0xFFFF55FF, 0xFFFFFF55, 0xFFFFFFFF
    };
    private static final String[] COLOR_NAMES = {
        "Black", "Dark Blue", "Dark Green", "Dark Aqua",
        "Dark Red", "Dark Purple", "Gold", "Gray",
        "Dark Gray", "Blue", "Green", "Aqua",
        "Red", "Light Purple", "Yellow", "White"
    };

    private MotdEditor() {}

    static String effectiveMotd(SharedPreferences p) {
        String custom = p.getString("motd", "").trim();
        if (!custom.isEmpty()) return custom;
        return p.getString("name", "My Pocket Server");
    }

    static Spanned render(String raw) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        if (raw == null || raw.isEmpty()) return out;
        int color = 0xFFAAAAAA;
        boolean bold = false, italic = false, underline = false, strike = false;
        int i = 0;
        int len = raw.length();
        while (i < len) {
            char ch = raw.charAt(i);
            if (ch == '§' && i + 1 < len) {
                char code = Character.toLowerCase(raw.charAt(i + 1));
                int colorIdx = colorIndex(code);
                if (colorIdx >= 0) {
                    color = COLOR_VALUES[colorIdx];
                    bold = false;
                    italic = false;
                    underline = false;
                    strike = false;
                } else if (code == 'l') {
                    bold = true;
                } else if (code == 'o') {
                    italic = true;
                } else if (code == 'n') {
                    underline = true;
                } else if (code == 'm') {
                    strike = true;
                } else if (code == 'r') {
                    color = 0xFFAAAAAA;
                    bold = false;
                    italic = false;
                    underline = false;
                    strike = false;
                }
                i += 2;
                continue;
            }
            int start = out.length();
            out.append(ch);
            int end = out.length();
            out.setSpan(new ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (bold && italic) {
                out.setSpan(new StyleSpan(Typeface.BOLD_ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (bold) {
                out.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (italic) {
                out.setSpan(new StyleSpan(Typeface.ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (underline) {
                out.setSpan(new UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (strike) {
                out.setSpan(new StrikethroughSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            i++;
        }
        return out;
    }

    private static int colorIndex(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return 10 + (c - 'a');
        return -1;
    }

    static void showDialog(MainActivity ui) {
        SharedPreferences p = ui.prefs();
        String fallbackName = p.getString("name", "My Pocket Server");
        String initial = p.getString("motd", "");

        LinearLayout root = new LinearLayout(ui);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = ui.dp(16);
        root.setPadding(pad, ui.dp(12), pad, ui.dp(8));
        root.setBackgroundColor(MainActivity.CARD);

        TextView previewLabel = new TextView(ui);
        previewLabel.setText("LIVE PREVIEW (MINECRAFT STYLE)");
        previewLabel.setTextSize(11);
        previewLabel.setTextColor(MainActivity.ACCENT);
        previewLabel.setTypeface(null, Typeface.BOLD);
        root.addView(previewLabel);

        TextView preview = new TextView(ui);
        preview.setTextSize(15);
        preview.setTypeface(Typeface.MONOSPACE);
        preview.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
        GradientDrawable prevBg = new GradientDrawable();
        prevBg.setColor(0xFF1E1E1E);
        prevBg.setCornerRadius(ui.dp(8));
        prevBg.setStroke(ui.dp(1), MainActivity.BORDER);
        preview.setBackground(prevBg);
        preview.setMinLines(2);
        LinearLayout.LayoutParams prevLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        prevLp.setMargins(0, ui.dp(6), 0, ui.dp(10));
        root.addView(preview, prevLp);

        EditText input = new EditText(ui);
        input.setText(initial);
        input.setHint("Leave blank to use server name: " + fallbackName);
        input.setHintTextColor(MainActivity.TEXT_MUTED);
        input.setTextColor(MainActivity.TEXT_MAIN);
        input.setTextSize(14);
        input.setBackground(ui.rounded(MainActivity.CARD_ALT, MainActivity.BORDER, 8));
        input.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));
        input.setSelection(initial.length());
        root.addView(input);

        Runnable updatePreview = () -> {
            String text = input.getText().toString();
            String shown = text.trim().isEmpty() ? fallbackName : text;
            preview.setText(render(shown));
        };
        updatePreview.run();

        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { updatePreview.run(); }
        });

        TextView colorsLabel = new TextView(ui);
        colorsLabel.setText("Tap a color or style to insert § code at cursor:");
        colorsLabel.setTextSize(12);
        colorsLabel.setTextColor(MainActivity.TEXT_MUTED);
        colorsLabel.setPadding(0, ui.dp(10), 0, ui.dp(6));
        root.addView(colorsLabel);

        HorizontalScrollView colorScroll = new HorizontalScrollView(ui);
        colorScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout colorRow = new LinearLayout(ui);
        colorRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < COLOR_CODES.length; i++) {
            final String code = "§" + COLOR_CODES[i];
            final int col = COLOR_VALUES[i];
            Button swatch = new Button(ui);
            swatch.setText(code);
            swatch.setAllCaps(false);
            swatch.setTextSize(11);
            swatch.setContentDescription(COLOR_NAMES[i]);
            int lum = (int) (0.299 * Color.red(col) + 0.587 * Color.green(col) + 0.114 * Color.blue(col));
            swatch.setTextColor(lum > 140 ? Color.BLACK : Color.WHITE);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(col);
            bg.setCornerRadius(ui.dp(6));
            bg.setStroke(ui.dp(1), MainActivity.BORDER);
            swatch.setBackground(bg);
            swatch.setPadding(ui.dp(8), 0, ui.dp(8), 0);
            swatch.setMinimumWidth(0);
            swatch.setMinWidth(ui.dp(40));
            swatch.setOnClickListener(v -> insertAtCursor(input, code));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, ui.dp(34));
            lp.setMargins(0, 0, ui.dp(6), 0);
            colorRow.addView(swatch, lp);
        }
        colorScroll.addView(colorRow);
        root.addView(colorScroll);

        LinearLayout styleRow = new LinearLayout(ui);
        styleRow.setOrientation(LinearLayout.HORIZONTAL);
        styleRow.setGravity(Gravity.START);
        LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        srLp.setMargins(0, ui.dp(8), 0, ui.dp(4));
        String[][] styles = {
            {"B §l", "§l"},
            {"I §o", "§o"},
            {"U §n", "§n"},
            {"S §m", "§m"},
            {"Reset §r", "§r"}
        };
        for (String[] st : styles) {
            Button btn = new Button(ui);
            btn.setText(st[0]);
            btn.setAllCaps(false);
            btn.setTextSize(12);
            btn.setTextColor(MainActivity.TEXT_MAIN);
            btn.setBackground(ui.rounded(MainActivity.CARD_ALT, MainActivity.BORDER, 6));
            btn.setPadding(ui.dp(8), 0, ui.dp(8), 0);
            btn.setMinimumWidth(0);
            btn.setOnClickListener(v -> insertAtCursor(input, st[1]));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, ui.dp(34));
            lp.setMargins(0, 0, ui.dp(6), 0);
            styleRow.addView(btn, lp);
        }
        root.addView(styleRow, srLp);

        new AlertDialog.Builder(ui)
            .setTitle("Visual MOTD Builder")
            .setView(root)
            .setPositiveButton("Save MOTD", (d, w) -> {
                String value = input.getText().toString().replace("\r", " ").replace("\n", " ").trim();
                p.edit().putString("motd", value).apply();
                ui.toast(value.isEmpty() ? "MOTD reset to server name" : "MOTD saved (applies on next start)");
            })
            .setNeutralButton("Reset to plain name", (d, w) -> {
                p.edit().putString("motd", "").apply();
                ui.toast("MOTD reset to server name");
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private static void insertAtCursor(EditText edit, String token) {
        int start = Math.max(0, edit.getSelectionStart());
        int end = Math.max(0, edit.getSelectionEnd());
        int lo = Math.min(start, end);
        int hi = Math.max(start, end);
        edit.getText().replace(lo, hi, token);
        edit.setSelection(lo + token.length());
    }
}
