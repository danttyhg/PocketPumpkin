package com.pocketpumpkin.app;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Dedicated Home Menu landing screen with no sidebar: My servers, Settings, and Setup guide. */
final class HomeMenuScreen {
    private HomeMenuScreen() {}

    static View build(MainActivity ui) {
        ScrollView scroll = new ScrollView(ui);
        scroll.setBackgroundColor(MainActivity.BG);
        LinearLayout root = new LinearLayout(ui);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ui.dp(20), ui.dp(28), ui.dp(20), ui.dp(24));
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        scroll.addView(root);

        ImageView icon = new ImageView(ui);
        icon.setImageResource(R.drawable.ic_pumpkin);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(ui.dp(72), ui.dp(72));
        iconLp.setMargins(0, ui.dp(8), 0, ui.dp(14));
        root.addView(icon, iconLp);

        TextView title = new TextView(ui);
        title.setText("Pocket Pumpkin");
        title.setTextSize(26);
        title.setTextColor(MainActivity.TEXT_MAIN);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView sub = new TextView(ui);
        sub.setText("Minecraft Server Launcher  •  v" + MainActivity.APP_VERSION);
        sub.setTextSize(13);
        sub.setTextColor(MainActivity.TEXT_MUTED);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, ui.dp(4), 0, ui.dp(26));
        root.addView(sub);

        int count = Profiles.list(ui).size();
        String serverSub = count == 1 ? "1 profile • open dashboard & tools" : count + " profiles • open dashboard & tools";

        root.addView(menuCard(ui, R.drawable.ic_profiles, MainActivity.ACCENT,
            "My servers", serverSub, () -> ui.show(ui.profiles)));

        root.addView(menuCard(ui, R.drawable.ic_settings, MainActivity.CYAN,
            "Settings", "Guard, alerts, changelog & backups", () -> ui.show(ui.settings)));

        root.addView(menuCard(ui, R.drawable.ic_guide, MainActivity.GREEN,
            "Setup guide", "Battery, profile & playit.gg wizard", () -> {
                if (ServerService.busy) ui.toast("Stop the server first");
                else ui.runSetup();
            }));

        TextView autoNote = new TextView(ui);
        autoNote.setText("Updates check automatically when you open the app");
        autoNote.setTextSize(12);
        autoNote.setTextColor(MainActivity.TEXT_MUTED);
        autoNote.setGravity(Gravity.CENTER);
        autoNote.setBackground(ui.rounded(MainActivity.TERM_BG, MainActivity.BORDER, 10));
        autoNote.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12));
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        noteLp.setMargins(0, ui.dp(18), 0, 0);
        root.addView(autoNote, noteLp);

        return scroll;
    }

    private static View menuCard(MainActivity ui, int iconRes, int accent,
                                 String titleText, String subText, Runnable onClick) {
        LinearLayout card = new LinearLayout(ui);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        card.setBackground(ui.pressable(ui.rounded(MainActivity.CARD, MainActivity.BORDER, 16)));
        card.setOnClickListener(v -> onClick.run());

        LinearLayout iconBox = new LinearLayout(ui);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(ui.rounded(MainActivity.CARD_ALT, accent, 12));
        ImageView icon = new ImageView(ui);
        icon.setImageResource(iconRes);
        iconBox.addView(icon, new LinearLayout.LayoutParams(ui.dp(24), ui.dp(24)));
        card.addView(iconBox, new LinearLayout.LayoutParams(ui.dp(46), ui.dp(46)));

        LinearLayout words = new LinearLayout(ui);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(ui.dp(14), 0, ui.dp(8), 0);
        TextView t = new TextView(ui);
        t.setText(titleText);
        t.setTextSize(17);
        t.setTextColor(MainActivity.TEXT_MAIN);
        t.setTypeface(null, Typeface.BOLD);
        words.addView(t);
        TextView s = new TextView(ui);
        s.setText(subText);
        s.setTextSize(12);
        s.setTextColor(MainActivity.TEXT_MUTED);
        s.setPadding(0, ui.dp(2), 0, 0);
        words.addView(s);
        card.addView(words, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView chevron = new TextView(ui);
        chevron.setText("›");
        chevron.setTextSize(26);
        chevron.setTextColor(MainActivity.TEXT_MUTED);
        card.addView(chevron);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, ui.dp(12));
        card.setLayoutParams(lp);
        return card;
    }
}
