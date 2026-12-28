package com.pocketpumpkin.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Full multi-profile export and zip-slip-safe import (excludes Pumpkin binary and playit secret). */
final class FullExport {
    private static final String MANIFEST = "pocketpumpkin_manifest.json";

    private FullExport() {}

    static void exportAll(Context c, OutputStream out) throws IOException {
        List<Profiles.Profile> list = Profiles.list(c);
        JSONObject manifest = new JSONObject();
        JSONArray arr = new JSONArray();
        try {
            manifest.put("format", 1);
            for (Profiles.Profile prof : list) {
                JSONObject po = new JSONObject();
                po.put("id", prof.id);
                po.put("name", prof.name);
                JSONObject prefsObj = new JSONObject();
                Map<String, ?> all = Profiles.prefsFor(c, prof.id).getAll();
                for (Map.Entry<String, ?> e : all.entrySet()) {
                    if ("playitKey".equals(e.getKey())) continue;
                    prefsObj.put(e.getKey(), e.getValue());
                }
                po.put("prefs", prefsObj);
                arr.put(po);
            }
            manifest.put("profiles", arr);
        } catch (Exception e) {
            throw new IOException("Could not create export manifest: " + e.getMessage());
        }

        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry(MANIFEST));
            zip.write(manifest.toString(2).getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();

            for (Profiles.Profile prof : list) {
                File dir = Profiles.dirFor(c, prof.id);
                String prefix = "profiles/" + prof.id;
                addTree(zip, dir, prefix, true);
            }
        } catch (Exception e) {
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException("Export failed: " + e.getMessage());
        }
    }

    static int importAll(Context c, InputStream in) throws IOException {
        File stage = new File(c.getCacheDir(), "full_import_stage");
        deleteTree(stage);
        stage.mkdirs();
        String top = stage.getCanonicalPath() + File.separator;

        boolean hasManifest = false;
        try (ZipInputStream zis = new ZipInputStream(in)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                File outFile = new File(stage, name);
                if (!outFile.getCanonicalPath().startsWith(top)) {
                    deleteTree(stage);
                    throw new IOException("Unsafe path inside migration zip");
                }
                if (name.equals(MANIFEST)) hasManifest = true;
                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    File parent = outFile.getParentFile();
                    if (parent != null) parent.mkdirs();
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        Worlds.copy(zis, fos);
                    }
                }
                zis.closeEntry();
            }
        }

        if (!hasManifest) {
            deleteTree(stage);
            throw new IOException("Not a Pocket Pumpkin full export zip");
        }

        int count = 0;
        try {
            File mf = new File(stage, MANIFEST);
            String json = new String(readBytes(mf), StandardCharsets.UTF_8);
            JSONObject manifest = new JSONObject(json);
            JSONArray profiles = manifest.getJSONArray("profiles");
            SharedPreferences reg = c.getSharedPreferences("profiles", Context.MODE_PRIVATE);
            StringBuilder extraIds = new StringBuilder(reg.getString("ids", ""));

            for (int i = 0; i < profiles.length(); i++) {
                JSONObject po = profiles.getJSONObject(i);
                String id = po.getString("id");
                String name = po.optString("name", "Server");
                if (!id.equals(Profiles.DEFAULT_ID) && !id.matches("p_[a-zA-Z0-9_-]{1,24}")) continue;

                File srcDir = new File(new File(stage, "profiles"), id);
                if (!srcDir.exists()) continue;

                if (!id.equals(Profiles.DEFAULT_ID)) {
                    String current = extraIds.toString();
                    if (!containsId(current, id)) {
                        if (extraIds.length() > 0) extraIds.append(',');
                        extraIds.append(id);
                    }
                }
                reg.edit().putString("name_" + id, name).apply();

                File dstDir = Profiles.dirFor(c, id);
                copyTree(srcDir, dstDir);

                JSONObject prefsObj = po.optJSONObject("prefs");
                if (prefsObj != null) {
                    SharedPreferences.Editor ed = Profiles.prefsFor(c, id).edit();
                    JSONArray keys = prefsObj.names();
                    if (keys != null) {
                        for (int k = 0; k < keys.length(); k++) {
                            String key = keys.getString(k);
                            if ("playitKey".equals(key)) continue;
                            Object val = prefsObj.get(key);
                            if (val instanceof Boolean) ed.putBoolean(key, (Boolean) val);
                            else if (val instanceof Integer) ed.putInt(key, (Integer) val);
                            else if (val instanceof Long) ed.putLong(key, (Long) val);
                            else if (val instanceof String) ed.putString(key, (String) val);
                        }
                    }
                    ed.apply();
                }
                count++;
            }
            reg.edit().putString("ids", extraIds.toString()).apply();
        } catch (Exception e) {
            throw new IOException("Could not restore export: " + e.getMessage());
        } finally {
            deleteTree(stage);
        }
        return count;
    }

    private static boolean containsId(String csv, String target) {
        if (csv == null || csv.isEmpty()) return false;
        for (String s : csv.split(",")) if (s.trim().equals(target)) return true;
        return false;
    }

    private static void addTree(ZipOutputStream zip, File f, String path, boolean skipTopBin) throws IOException {
        File[] children = f.listFiles();
        if (children == null) return;
        for (File child : children) {
            String name = child.getName();
            if (skipTopBin && name.startsWith("pumpkin") && !name.endsWith(".toml")) continue;
            if (skipTopBin && name.equals("restoring")) continue;
            String entryPath = path + "/" + name;
            if (child.isDirectory()) {
                zip.putNextEntry(new ZipEntry(entryPath + "/"));
                zip.closeEntry();
                addTree(zip, child, entryPath, false);
            } else {
                zip.putNextEntry(new ZipEntry(entryPath));
                try (FileInputStream in = new FileInputStream(child)) {
                    Worlds.copy(in, zip);
                }
                zip.closeEntry();
            }
        }
    }

    private static void copyTree(File src, File dst) throws IOException {
        if (src.isDirectory()) {
            dst.mkdirs();
            File[] children = src.listFiles();
            if (children != null) {
                for (File child : children) copyTree(child, new File(dst, child.getName()));
            }
        } else {
            File parent = dst.getParentFile();
            if (parent != null) parent.mkdirs();
            try (FileInputStream in = new FileInputStream(src);
                 FileOutputStream out = new FileOutputStream(dst)) {
                Worlds.copy(in, out);
            }
        }
    }

    private static byte[] readBytes(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Worlds.copy(in, out);
            return out.toByteArray();
        }
    }

    private static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        File[] children = f.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        f.delete();
    }
}
