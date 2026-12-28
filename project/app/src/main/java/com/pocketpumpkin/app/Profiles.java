package com.pocketpumpkin.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Manages multiple server profiles while keeping the original `server/` folder as the default profile. */
final class Profiles {
    static final String DEFAULT_ID = "default";
    private static final String REGISTRY = "profiles";

    private Profiles() {}

    static final class Profile {
        final String id;
        final String name;
        Profile(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    private static SharedPreferences reg(Context c) {
        return c.getSharedPreferences(REGISTRY, Context.MODE_PRIVATE);
    }

    static String activeId(Context c) {
        String id = reg(c).getString("active", DEFAULT_ID);
        return (id == null || id.isEmpty()) ? DEFAULT_ID : id;
    }

    static void setActive(Context c, String id) {
        reg(c).edit().putString("active", id).apply();
    }

    static List<Profile> list(Context c) {
        List<Profile> out = new ArrayList<>();
        SharedPreferences r = reg(c);
        String defaultName = r.getString("name_" + DEFAULT_ID, "Main Server");
        out.add(new Profile(DEFAULT_ID, defaultName));
        String extra = r.getString("ids", "");
        if (!extra.isEmpty()) {
            for (String id : extra.split(",")) {
                id = id.trim();
                if (id.isEmpty() || id.equals(DEFAULT_ID)) continue;
                String name = r.getString("name_" + id, "Server");
                out.add(new Profile(id, name));
            }
        }
        return out;
    }

    static Profile active(Context c) {
        String id = activeId(c);
        for (Profile p : list(c)) if (p.id.equals(id)) return p;
        return new Profile(DEFAULT_ID, reg(c).getString("name_" + DEFAULT_ID, "Main Server"));
    }

    static String create(Context c, String displayName) {
        String clean = displayName == null ? "" : displayName.trim();
        if (clean.isEmpty()) clean = "New Server";
        String id = "p_" + UUID.randomUUID().toString().substring(0, 8);
        SharedPreferences r = reg(c);
        String extra = r.getString("ids", "");
        String next = extra.isEmpty() ? id : extra + "," + id;
        r.edit().putString("ids", next).putString("name_" + id, clean).apply();
        dirFor(c, id).mkdirs();
        // Copy a sensible server name into the new profile's settings.
        prefsFor(c, id).edit().putString("name", clean).apply();
        return id;
    }

    static void rename(Context c, String id, String newName) {
        String clean = newName == null ? "" : newName.trim();
        if (clean.isEmpty()) return;
        reg(c).edit().putString("name_" + id, clean).apply();
    }

    static boolean delete(Context c, String id) {
        if (DEFAULT_ID.equals(id)) return false;
        SharedPreferences r = reg(c);
        String extra = r.getString("ids", "");
        List<String> kept = new ArrayList<>();
        for (String item : extra.split(",")) {
            item = item.trim();
            if (!item.isEmpty() && !item.equals(id)) kept.add(item);
        }
        r.edit().putString("ids", String.join(",", kept)).remove("name_" + id).apply();
        c.getSharedPreferences("settings_" + id, Context.MODE_PRIVATE).edit().clear().apply();
        if (activeId(c).equals(id)) setActive(c, DEFAULT_ID);
        deleteTree(dirFor(c, id));
        return true;
    }

    /** Shared Pumpkin binary lives in the original server/ folder so all profiles reuse it. */
    static File binaryFile(Context c) {
        File shared = new File(c.getFilesDir(), "server");
        shared.mkdirs();
        return new File(shared, "pumpkin");
    }

    static File dirFor(Context c, String id) {
        File dir = DEFAULT_ID.equals(id)
            ? new File(c.getFilesDir(), "server")
            : new File(new File(c.getFilesDir(), "profiles"), id);
        dir.mkdirs();
        return dir;
    }

    static File activeDir(Context c) {
        return dirFor(c, activeId(c));
    }

    static SharedPreferences prefsFor(Context c, String id) {
        return DEFAULT_ID.equals(id)
            ? c.getSharedPreferences("settings", Context.MODE_PRIVATE)
            : c.getSharedPreferences("settings_" + id, Context.MODE_PRIVATE);
    }

    static SharedPreferences activePrefs(Context c) {
        return prefsFor(c, activeId(c));
    }

    private static void deleteTree(File f) {
        File[] children = f.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        f.delete();
    }
}
