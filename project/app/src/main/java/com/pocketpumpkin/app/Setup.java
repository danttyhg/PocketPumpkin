package com.pocketpumpkin.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.EditText;

/** Asks the basic questions one screen at a time. */
final class Setup {
    private final Activity activity;
    private final SharedPreferences prefs;
    private final Runnable battery, playit, done;

    Setup(Activity activity, SharedPreferences prefs, Runnable battery, Runnable playit, Runnable done) {
        this.activity = activity;
        this.prefs = prefs;
        this.battery = battery;
        this.playit = playit;
        this.done = done;
    }

    void start() {
        EditText name = new EditText(activity);
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        name.setText(prefs.getString("name", "My Pocket Server"));
        screen("1 of 4: Name your server").setView(name)
            .setPositiveButton("Next", (d, i) -> {
                String value = name.getText().toString().trim();
                if (!value.isEmpty()) prefs.edit().putString("name", value).apply();
                choose("2 of 4: Game mode", "gamemode",
                    new String[] {"Survival", "Creative", "Adventure", "Spectator"},
                    () -> choose("3 of 4: Difficulty", "difficulty",
                        new String[] {"Peaceful", "Easy", "Normal", "Hard"}, this::lastStep));
            })
            .setNegativeButton("Skip setup", (d, i) -> done.run())
            .show();
    }

    private AlertDialog.Builder screen(String title) {
        return new AlertDialog.Builder(activity).setTitle(title).setCancelable(false);
    }

    private void choose(String title, String key, String[] options, Runnable next) {
        screen(title)
            .setItems(options, (d, i) -> {
                prefs.edit().putString(key, options[i]).apply();
                next.run();
            })
            .show();
    }

    private void lastStep() {
        screen("4 of 4: Keep it running")
            .setMessage("Android may pause the server when the screen is off. In the next screen "
                + "tap Battery, then choose Unrestricted. Come back here when done.")
            .setPositiveButton("Open settings", (d, i) -> {
                finish();
                battery.run();
            })
            .setNegativeButton("Later", (d, i) -> finish())
            .show();
    }

    private void finish() {
        done.run();
        screen("Friends outside your Wi-Fi?")
            .setMessage("You need a free playit.gg account for that. You can also do this later "
                + "from Join from anywhere in the menu.")
            .setPositiveButton("Set it up", (d, i) -> playit.run())
            .setNegativeButton("Not now", null)
            .show();
    }
}
