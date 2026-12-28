package com.pocketpumpkin.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.EditText;

/** Updated guided setup walking through server basics, battery Unrestricted, and Tunnel connection. */
final class Setup {
    private final Activity activity;
    private final SharedPreferences prefs;
    private final Runnable battery, tunnelWizard, done;

    Setup(Activity activity, SharedPreferences prefs, Runnable battery, Runnable tunnelWizard, Runnable done) {
        this.activity = activity;
        this.prefs = prefs;
        this.battery = battery;
        this.tunnelWizard = tunnelWizard;
        this.done = done;
    }

    void start() {
        EditText name = new EditText(activity);
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        name.setText(prefs.getString("name", "My Pocket Server"));
        screen("1 of 4: Name your server")
            .setMessage("Each profile in My servers keeps its own world, plugins, backups, and files.")
            .setView(name)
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
            .setMessage("Android may pause the server when the screen is off. Tap Battery, then choose "
                + "Unrestricted. On Xiaomi or Infinix phones, also enable OS Autostart if you use boot auto-start.")
            .setPositiveButton("Open battery settings", (d, i) -> {
                finish();
                battery.run();
            })
            .setNegativeButton("Later", (d, i) -> finish())
            .show();
    }

    private void finish() {
        done.run();
        screen("Set up Tunnel connection (playit.gg)?")
            .setMessage("Let friends outside your Wi-Fi join with a free playit.gg account. "
                + "You can register a new account or connect an existing one anytime from Tunnel connection inside a server profile.")
            .setPositiveButton("Open playit.gg wizard", (d, i) -> tunnelWizard.run())
            .setNegativeButton("Not now", null)
            .show();
    }
}
