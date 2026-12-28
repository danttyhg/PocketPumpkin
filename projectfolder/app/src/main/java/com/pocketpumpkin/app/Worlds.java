package com.pocketpumpkin.app;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** Backup, restore, export, import, prune and reset of the world folders. Only use while the server is stopped. */
final class Worlds {
    private Worlds() {}

    private static List<File> folders(File server) {
        List<File> found = new ArrayList<>();
        File[] all = server.listFiles();
        if (all != null) {
            for (File f : all) if (f.isDirectory() && f.getName().startsWith("world")) found.add(f);
        }
        return found;
    }

    static List<String> backups(File server) {
        String[] names = new File(server, "backups").list((dir, n) -> n.endsWith(".zip"));
        if (names == null) return new ArrayList<>();
        Arrays.sort(names, Collections.reverseOrder());
        return new ArrayList<>(Arrays.asList(names));
    }

    static File backupFile(File server, String name) {
        return new File(new File(server, "backups"), name);
    }

    static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    /** Returns the new backup's name, or null if there is no world yet. */
    static String backup(File server) throws IOException {
        return backup(server, "");
    }

    /** tag goes on the end of the file name, e.g. "_auto". */
    static synchronized String backup(File server, String tag) throws IOException {
        List<File> worlds = folders(server);
        if (worlds.isEmpty()) return null;
        File dir = new File(server, "backups");
        dir.mkdirs();
        String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
        File target = new File(dir, stamp + tag + ".zip");
        for (int i = 2; target.exists(); i++) target = new File(dir, stamp + "_" + i + tag + ".zip");
        File part = new File(target.getPath() + ".part");
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(part))) {
            for (File world : worlds) add(zip, world, world.getName());
        }
        if (!part.renameTo(target)) throw new IOException("Could not save the backup");
        return target.getName();
    }

    /** Keeps only the newest `keep` backups (0 means keep all). */
    static void pruneBackups(File server, int keep) {
        if (keep <= 0) return;
        List<String> all = backups(server);
        all.removeIf(n -> n.endsWith("_auto.zip"));
        for (int i = keep; i < all.size(); i++) {
            backupFile(server, all.get(i)).delete();
        }
    }

    static void pruneScheduled(File server, int keep) {
        List<String> all = backups(server);
        all.removeIf(n -> !n.endsWith("_auto.zip"));
        for (int i = keep; i < all.size(); i++) backupFile(server, all.get(i)).delete();
    }

    static boolean deleteBackup(File server, String name) {
        File f = backupFile(server, name);
        return f.exists() && f.delete();
    }

    static void exportTo(File server, String name, OutputStream out) throws IOException {
        File src = backupFile(server, name);
        if (!src.exists()) throw new IOException("Backup file not found");
        try (InputStream in = new FileInputStream(src)) {
            copy(in, out);
        }
    }

    /** Imports an external world zip into backups/ safely, then returns its new backup filename. */
    static String importBackup(File server, InputStream in) throws IOException {
        File dir = new File(server, "backups");
        dir.mkdirs();
        String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
        File target = new File(dir, "imported_" + stamp + ".zip");
        for (int i = 2; target.exists(); i++) {
            target = new File(dir, "imported_" + stamp + "_" + i + ".zip");
        }
        File part = new File(target.getPath() + ".part");
        try (OutputStream out = new FileOutputStream(part)) {
            copy(in, out);
        }
        // Validate zip contains a world* directory and no unsafe paths.
        try (ZipFile zip = new ZipFile(part)) {
            boolean hasWorld = false;
            File dummy = new File(server, "restoring");
            String top = dummy.getCanonicalPath() + File.separator;
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                File check = new File(dummy, e.getName());
                if (!check.getCanonicalPath().startsWith(top)) {
                    part.delete();
                    throw new IOException("Unsafe file path inside zip");
                }
                String first = e.getName().split("/")[0];
                if (first.startsWith("world")) hasWorld = true;
            }
            if (!hasWorld) {
                part.delete();
                throw new IOException("That zip doesn't contain a world folder");
            }
        } catch (IOException e) {
            part.delete();
            throw e;
        }
        if (!part.renameTo(target)) throw new IOException("Could not save imported backup");
        return target.getName();
    }

    private static void add(ZipOutputStream zip, File f, String path) throws IOException {
        if (f.isDirectory()) {
            zip.putNextEntry(new ZipEntry(path + "/"));
            zip.closeEntry();
            File[] children = f.listFiles();
            if (children == null) throw new IOException("Could not read " + path);
            for (File child : children) add(zip, child, path + "/" + child.getName());
        } else {
            zip.putNextEntry(new ZipEntry(path));
            try (InputStream in = new FileInputStream(f)) { copy(in, zip); }
            zip.closeEntry();
        }
    }

    static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[65536];
        int n;
        while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
    }

    /** Unpacks fully into a spare folder first, so a bad backup leaves the world alone. */
    static void restore(File server, String name) throws IOException {
        File temp = new File(server, "restoring");
        delete(temp);
        temp.mkdirs();
        try (ZipFile zip = new ZipFile(backupFile(server, name))) {
            String top = temp.getCanonicalPath() + File.separator;
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                File out = new File(temp, e.getName());
                if (!out.getCanonicalPath().startsWith(top)) throw new IOException("Unsafe backup");
                if (e.isDirectory()) {
                    out.mkdirs();
                } else {
                    out.getParentFile().mkdirs();
                    try (InputStream in = zip.getInputStream(e);
                         OutputStream os = new FileOutputStream(out)) { copy(in, os); }
                }
            }
        }
        List<File> restored = folders(temp);
        if (restored.isEmpty()) throw new IOException("That backup has no world in it");
        reset(server);
        for (File f : restored) {
            if (!f.renameTo(new File(server, f.getName()))) throw new IOException("Restore failed");
        }
        delete(temp);
    }

    static void reset(File server) throws IOException {
        for (File world : folders(server)) delete(world);
    }

    private static void delete(File f) throws IOException {
        File[] children = f.listFiles();
        if (children != null) for (File child : children) delete(child);
        if (f.exists() && !f.delete()) throw new IOException("Could not delete " + f.getName());
    }
}
