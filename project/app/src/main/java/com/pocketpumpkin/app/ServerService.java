package com.pocketpumpkin.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Downloads and runs the active server profile, keeping it alive while the screen is off. */
public class ServerService extends Service {
    static final String STOP = "stop";
    private static final String URL_PUMPKIN_LATEST =
        "https://github.com/Pumpkin-MC/Pumpkin/releases/latest/download/pumpkin-aarch64-android";
    private static volatile boolean alertChannelReady = false;

    static volatile String status = "Stopped";
    static volatile boolean busy = false;
    static volatile boolean job = false;
    static final String BACKUP = "backup", RESTORE = "restore", NEW_WORLD = "new", UPDATE = "update", ROLLBACK = "rollback";
    private static final Set<String> players = new LinkedHashSet<>();
    private static final Pattern JOIN =
        Pattern.compile("INFO\\s+([A-Za-z0-9_.][A-Za-z0-9_. ]{0,31}) (joined|left) the game\\s*$");
    private static volatile Process process;
    private static volatile long serverPid = -1;
    private static volatile long startedAtMs = -1;
    private static volatile Process tunnel;
    private static volatile boolean stopRequested = false;
    private static volatile boolean scheduledRestarting = false;
    private static final StringBuilder log = new StringBuilder();
    private PowerManager.WakeLock wakeLock;
    /** Advice shown on the home screen after something went wrong, or null. */
    static volatile String problem;
    private static final StringBuilder recent = new StringBuilder();
    private static volatile String guardReason;

    static synchronized String log() { return log.toString(); }

    static synchronized void clearLog() { log.setLength(0); }

    private static synchronized String recent() { return recent.toString(); }

    private static synchronized void clearRecent() { recent.setLength(0); }

    static long serverPid() { return serverPid; }

    static long startedAtMs() { return startedAtMs; }

    static synchronized List<String> players() { return new ArrayList<>(players); }

    private static synchronized void clearPlayers() { players.clear(); }

    private static synchronized void addLog(String line) {
        String clean = line.replaceAll("\u001B\\[[0-9;]*m", "");
        Matcher m = JOIN.matcher(clean);
        if (m.find()) {
            if (m.group(2).equals("joined")) players.add(m.group(1));
            else players.remove(m.group(1));
        }
        recent.append(clean).append('\n');
        if (recent.length() > 8000) recent.delete(0, recent.length() - 8000);
        log.append(clean).append('\n');
        if (log.length() > 40000) log.delete(0, log.length() - 40000);
    }

    static void send(String command) {
        Process running = process;
        if (running == null) {
            addLog("Start the server first.");
            return;
        }
        addLog("> " + command);
        new Thread(() -> {
            try {
                OutputStream in = running.getOutputStream();
                synchronized (running) {
                    in.write((command + "\n").getBytes(StandardCharsets.UTF_8));
                    in.flush();
                }
            } catch (IOException e) {
                addLog("Could not send the command.");
            }
        }).start();
    }

    private static long extractPid(Process p) {
        if (p == null) return -1;
        try {
            Field f = p.getClass().getDeclaredField("pid");
            f.setAccessible(true);
            Object v = f.get(p);
            if (v instanceof Number) return ((Number) v).longValue();
        } catch (Throwable ignored) {}
        return -1;
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) {
            stopServer();
        } else if (!busy) {
            busy = true;
            stopRequested = false;
            scheduledRestarting = false;
            problem = null;
            guardReason = null;
            clearRecent();
            startForeground(1, buildNotification("Starting..."));
            wakeLock = ((PowerManager) getSystemService(POWER_SERVICE))
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pumpkin:server");
            wakeLock.acquire();
            String action = intent == null ? null : intent.getAction();
            String argument = intent == null ? null : intent.getStringExtra("value");
            job = action != null;
            if (job) new Thread(() -> runJob(action, argument)).start();
            else new Thread(this::run).start();
        }
        return START_NOT_STICKY;
    }

    private void refreshExternalControls() {
        ServerWidget.refreshAll(this);
        ServerTileService.requestRefresh(this);
    }

    private void updateNotification(String text) {
        try {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.notify(1, buildNotification(text));
        } catch (Throwable ignored) {}
    }

    private void startRestartTimer(final Process target, final int hours) {
        if (hours <= 0) return;
        new Thread(() -> {
            long delayMs = hours * 3600L * 1000L;
            long warnAt = Math.max(0, delayMs - 10_000L);
            long start = SystemClock.elapsedRealtime();
            try {
                while (SystemClock.elapsedRealtime() - start < warnAt) {
                    if (stopRequested || process != target) return;
                    Thread.sleep(5000);
                }
                if (stopRequested || process != target) return;
                addLog("[restart] Scheduled restart in 10 seconds...");
                send("say Server restarting in 10 seconds...");
                Thread.sleep(10_000L);
                if (stopRequested || process != target) return;
                scheduledRestarting = true;
                addLog("[restart] Saving and restarting now...");
                send("stop");
            } catch (InterruptedException ignored) {}
        }).start();
    }

    /** While this server runs: checks heat and battery, and makes scheduled backups. */
    private void startWatcher(final Process target, final File dir) {
        new Thread(() -> {
            SharedPreferences global = getSharedPreferences("settings", MODE_PRIVATE);
            long lastBackup = SystemClock.elapsedRealtime();
            long idleSince = -1;
            int strikes = 0;
            boolean warned = false;
            try {
                while (!stopRequested && process == target) {
                    Thread.sleep(30_000L);
                    if (stopRequested || process != target) return;
                    int heat = global.getInt("heatLimit", 45);
                    int battery = global.getInt("batteryLimit", 15);
                    Guard.Reading r = Guard.read(this);
                    String unsafe = Guard.problem(r, heat, battery);
                    // Two readings in a row, so one odd value does not stop the game.
                    strikes = unsafe == null ? 0 : strikes + 1;
                    if (strikes >= 2) {
                        addLog("[guard] Stopping because " + unsafe + ".");
                        send("say Server stopping in 10 seconds to protect the phone.");
                        Thread.sleep(10_000L);
                        if (stopRequested || process != target) return;
                        guardReason = unsafe;
                        alert(1001, "Server stopped because " + unsafe);
                        stopServer();
                        return;
                    }
                    String close = Guard.problem(r, heat > 0 ? heat - 2 : 0,
                        battery > 0 ? battery + 5 : 0);
                    if (close != null && !warned) alert(1002, "Heads up: " + close);
                    warned = close != null;

                    int hours = global.getInt("backupHours", 0);
                    long now = SystemClock.elapsedRealtime();
                    if (hours > 0 && now - lastBackup >= hours * 3600_000L) {
                        lastBackup = now;
                        backupWhileRunning(target, dir);
                    }

                    int idleMin = global.getInt("idleStopMinutes", 0);
                    if (idleMin > 0) {
                        if (players().isEmpty()) {
                            if (idleSince < 0) idleSince = now;
                            else if (now - idleSince >= idleMin * 60_000L) {
                                addLog("[guard] Stopping after " + idleMin + "m with no players online.");
                                guardReason = "no players were online for " + idleMin + " minutes";
                                alert(1003, "Server stopped after " + idleMin + "m idle");
                                stopServer();
                                return;
                            }
                        } else {
                            idleSince = -1;
                        }
                    } else {
                        idleSince = -1;
                    }
                }
            } catch (InterruptedException ignored) {}
        }).start();
    }

    /** Saves, pauses saving, zips the world, then turns saving back on. */
    private void backupWhileRunning(Process target, File dir) throws InterruptedException {
        addLog("[backup] Scheduled backup starting...");
        send("save-all flush");
        Thread.sleep(15_000L);
        if (stopRequested || process != target) return;
        send("save-off");
        try {
            Thread.sleep(2000L);
            String saved = Worlds.backup(dir, "_auto");
            if (saved != null) {
                addLog("[backup] Scheduled backup saved: " + saved);
                Worlds.pruneScheduled(dir, 5);
            }
        } catch (IOException e) {
            addLog("[backup] ERROR: Scheduled backup failed: " + e.getMessage());
        } finally {
            if (process == target) send("save-on");
        }
    }

    private void alert(int id, String text) {
        try {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (!alertChannelReady) {
                nm.createNotificationChannel(new NotificationChannel(
                    "alerts", "Alerts", NotificationManager.IMPORTANCE_DEFAULT));
                alertChannelReady = true;
            }
            PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            nm.notify(id == 1 ? 2 : id, new Notification.Builder(this, "alerts")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Pocket Pumpkin")
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
        } catch (Throwable ignored) {}
    }

    private void run() {
        String result = "Stopped";
        try {
            File dir = Profiles.activeDir(this);
            File binary = Profiles.binaryFile(this);
            SharedPreferences p = Profiles.activePrefs(this);
            SharedPreferences global = getSharedPreferences("settings", MODE_PRIVATE);
            String unsafe = Guard.problem(Guard.read(this),
                global.getInt("heatLimit", 45), global.getInt("batteryLimit", 15));
            if (unsafe != null) {
                problem = "Not started because " + unsafe
                    + ". Let it cool or plug it in. You can change the limits in Settings.";
                return;
            }
            if (!binary.exists()) download(binary);
            if (stopRequested) return;
            File tomlFile = new File(dir, "pumpkin.toml");
            if (p.getBoolean("manualToml", false) && tomlFile.exists()) {
                addLog("[launcher] Manual pumpkin.toml mode active — keeping your custom file.");
            } else {
                writeSettings(tomlFile, p);
            }
            startTunnel();

            int restarts = 0;
            while (!stopRequested) {
                scheduledRestarting = false;
                clearRecent();
                status = "Starting...";
                updateNotification("Starting " + Profiles.active(this).name + "...");
                refreshExternalControls();
                ProcessBuilder builder = new ProcessBuilder(binary.getAbsolutePath());
                builder.directory(dir);
                builder.redirectErrorStream(true);
                builder.environment().put("HOME", dir.getAbsolutePath());
                builder.environment().put("TMPDIR", getCacheDir().getAbsolutePath());
                Process started = builder.start();
                process = started;
                serverPid = extractPid(started);
                startedAtMs = SystemClock.elapsedRealtime();
                status = "Running";
                updateNotification(Profiles.active(this).name + " • Running");
                refreshExternalControls();
                startRestartTimer(started, p.getInt("restartHours", 0));
                startWatcher(started, dir);
                global.edit().putBoolean(BootReceiver.PREF_CRASH_FLAG, false).apply();
                if (stopRequested) stopServer();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                        started.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        int before = players.size();
                        List<String> known = players();
                        addLog(line);
                        for (String player : players()) {
                            if (!known.contains(player)) {
                                PlayerHistory.recordJoin(dir, player);
                                if (global.getBoolean("joinAlerts", true)) {
                                    alert(player.hashCode(), player + " joined your server");
                                }
                            }
                        }
                        int after = players.size();
                        if (after != before) {
                            updateNotification(after == 0
                                ? Profiles.active(this).name + " • 0 players online"
                                : Profiles.active(this).name + " • " + after
                                    + (after == 1 ? " player online" : " players online"));
                            refreshExternalControls();
                        }
                    }
                }
                int code = started.waitFor();
                process = null;
                serverPid = -1;
                startedAtMs = -1;
                clearPlayers();
                if (stopRequested) break;
                if (scheduledRestarting) {
                    status = "Restarting...";
                    Thread.sleep(2000);
                    continue;
                }
                if (code == 0) break;
                problem = CrashHelp.explain(recent(), code);
                boolean again = p.getBoolean("restart", true);
                if (!again || restarts >= 3) {
                    global.edit().putBoolean(BootReceiver.PREF_CRASH_FLAG, true).apply();
                    result = "Stopped with an error (code " + code + ")";
                    break;
                }
                restarts++;
                addLog("Server crashed. Restarting (" + restarts + " of 3)...");
                status = "Restarting...";
                updateNotification("Restarting (" + restarts + " of 3)...");
                Thread.sleep(3000);
            }

            if (guardReason != null) {
                global.edit().putBoolean(BootReceiver.PREF_CRASH_FLAG, true).apply();
                result = "Stopped to protect your phone";
                problem = "The server saved and stopped because " + guardReason + ".";
            }

            if (p.getBoolean("autoBackup", false)) {
                status = "Auto-backing up...";
                updateNotification("Auto-backing up world...");
                String saved = Worlds.backup(dir);
                if (saved != null) {
                    addLog("[backup] Auto-backup saved: " + saved);
                    Worlds.pruneBackups(dir, p.getInt("backupKeep", 5));
                }
            }
        } catch (Exception e) {
            addLog("ERROR: " + e);
            result = "Something went wrong. Check the console.";
            problem = CrashHelp.explain(recent(), 1);
        } finally {
            finish(result);
        }
    }

    private void runJob(String action, String value) {
        String result = "Stopped";
        try {
            File dir = Profiles.activeDir(this);
            SharedPreferences p = Profiles.activePrefs(this);
            if (action.equals(UPDATE)) {
                status = "Updating Pumpkin...";
                updateNotification("Updating Pumpkin...");
                if (Worlds.backup(dir) != null) addLog("[backup] World backed up before updating.");
                File bin = Profiles.binaryFile(this);
                File prev = new File(bin.getParentFile(), "pumpkin.prev");
                if (bin.exists()) {
                    try (InputStream in = Files.newInputStream(bin.toPath());
                         OutputStream out = new FileOutputStream(prev)) {
                        Worlds.copy(in, out);
                    }
                    prev.setExecutable(true);
                }
                download(bin);
                result = stopRequested ? "Stopped" : "Pumpkin updated";
            } else if (action.equals(ROLLBACK)) {
                status = "Rolling back Pumpkin...";
                updateNotification("Rolling back Pumpkin...");
                File bin = Profiles.binaryFile(this);
                File prev = new File(bin.getParentFile(), "pumpkin.prev");
                if (!prev.exists()) throw new IOException("No previous Pumpkin version saved.");
                if (Worlds.backup(dir) != null) addLog("[backup] World backed up before rollback.");
                File tmp = new File(bin.getPath() + ".swap");
                if (bin.exists() && !bin.renameTo(tmp)) throw new IOException("Could not move current binary");
                if (!prev.renameTo(bin)) {
                    if (tmp.exists()) tmp.renameTo(bin);
                    throw new IOException("Could not restore previous binary");
                }
                if (tmp.exists()) tmp.renameTo(prev);
                bin.setExecutable(true);
                addLog("[update] Rolled back to previous Pumpkin binary.");
                result = "Rolled back Pumpkin";
            } else if (action.equals(BACKUP)) {
                status = "Backing up...";
                updateNotification("Backing up world...");
                String saved = Worlds.backup(dir);
                if (saved != null) {
                    addLog("[backup] Saved: " + saved);
                    Worlds.pruneBackups(dir, p.getInt("backupKeep", 5));
                }
                result = saved == null ? "No world to back up yet" : "Backup saved";
            } else if (action.equals(RESTORE)) {
                status = "Restoring...";
                updateNotification("Restoring world...");
                Worlds.backup(dir);
                Worlds.restore(dir, value);
                addLog("[backup] Restored: " + value);
                result = "World restored";
            } else if (action.equals(NEW_WORLD)) {
                status = "Preparing a new world...";
                updateNotification("Preparing a new world...");
                Worlds.backup(dir);
                Worlds.reset(dir);
                File file = new File(dir, "pumpkin.toml");
                String seed = value == null || value.isEmpty()
                    ? String.valueOf(new Random().nextLong()) : value;
                write(file, Config.set(read(file), "", "seed", Config.quote(seed)));
                result = "New world will be made at next start";
            }
        } catch (Exception e) {
            addLog("ERROR: " + e);
            result = "That didn't work. Check the console.";
        } finally {
            finish(result);
        }
    }

    /** Runs playit beside the server (shared global playit settings). */
    private void startTunnel() {
        SharedPreferences p = getSharedPreferences("settings", MODE_PRIVATE);
        String key = p.getString("playitKey", "");
        if (!p.getBoolean("tunnel", false) || key.isEmpty()) return;
        File helper = new File(getApplicationInfo().nativeLibraryDir, "libplayitd.so");
        if (!helper.exists()) {
            addLog("[playit] Helper is missing from this build. Check the Build playit step on GitHub.");
            return;
        }
        try {
            File dir = new File(getFilesDir(), "playit");
            File certs = new File(dir, "certs");
            certs.mkdirs();
            File secret = new File(dir, "secret");
            write(secret, key);
            File socket = new File(dir, "d.sock");
            socket.delete();
            ProcessBuilder builder = new ProcessBuilder(helper.getAbsolutePath(),
                "--secret-path", secret.getAbsolutePath(),
                "--socket-path", socket.getAbsolutePath(),
                "--cert-dir", certs.getAbsolutePath());
            builder.directory(dir);
            builder.redirectErrorStream(true);
            builder.environment().put("HOME", dir.getAbsolutePath());
            builder.environment().put("TMPDIR", getCacheDir().getAbsolutePath());
            builder.environment().put("SSL_CERT_DIR", "/system/etc/security/cacerts");
            Process started = builder.start();
            tunnel = started;
            addLog("[playit] Started");
            new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                        started.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        addLog("[playit] " + line.replace(key, "(secret)"));
                    }
                    addLog("[playit] Stopped (code " + started.waitFor() + ")");
                } catch (IOException | InterruptedException e) {
                    addLog("[playit] Stopped");
                }
            }).start();
        } catch (IOException e) {
            addLog("[playit] Could not start: " + e.getMessage());
        }
    }

    private static void stopTunnel() {
        Process running = tunnel;
        tunnel = null;
        if (running != null) running.destroy();
    }

    private void finish(String result) {
        stopTunnel();
        process = null;
        serverPid = -1;
        startedAtMs = -1;
        clearPlayers();
        status = result;
        job = false;
        busy = false;
        refreshExternalControls();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        stopForeground(true);
        stopSelf();
    }

    private String pumpkinDownloadUrl() {
        String tag = getSharedPreferences("settings", MODE_PRIVATE).getString("pumpkinTag", "latest").trim();
        if (tag.isEmpty() || tag.equalsIgnoreCase("latest")) return URL_PUMPKIN_LATEST;
        if (!tag.matches("[A-Za-z0-9._-]+")) return URL_PUMPKIN_LATEST;
        return "https://github.com/Pumpkin-MC/Pumpkin/releases/download/" + tag + "/pumpkin-aarch64-android";
    }

    private void download(File target) throws IOException {
        status = "Downloading server...";
        updateNotification("Downloading Pumpkin...");
        File part = new File(target.getPath() + ".part");
        HttpURLConnection c = (HttpURLConnection) new URL(pumpkinDownloadUrl()).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        try {
            if (c.getResponseCode() != 200) {
                throw new IOException("Download failed: HTTP " + c.getResponseCode());
            }
            long total = c.getContentLengthLong(), done = 0;
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(part)) {
                byte[] buffer = new byte[65536];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    if (stopRequested) { part.delete(); return; }
                    out.write(buffer, 0, n);
                    done += n;
                    if (total > 0) status = "Downloading server... " + (done * 100 / total) + "%";
                }
            }
            if (total > 0 && done != total) throw new IOException("Download was cut off. Try again.");
            if (!part.setExecutable(true) || !part.renameTo(target)) {
                throw new IOException("Could not save the server file");
            }
        } finally {
            c.disconnect();
        }
    }

    private static String read(File file) throws IOException {
        return file.exists()
            ? new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8) : "";
    }

    private static void write(File file, String text) throws IOException {
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    static int activeBedrockPort(SharedPreferences globalPrefs) {
        if (!globalPrefs.getBoolean("tunnel", false)) return 19132;
        int port = globalPrefs.getInt("bedrockPort", 19132);
        return (port >= 1024 && port <= 65535) ? port : 19132;
    }

    private void writeSettings(File file, SharedPreferences p) throws IOException {
        SharedPreferences global = getSharedPreferences("settings", MODE_PRIVATE);
        String toml = read(file);
        String motd = Config.quote(MotdEditor.effectiveMotd(p));
        String max = String.valueOf(p.getInt("players", 8));
        String only = String.valueOf(p.getBoolean("friendsOnly", false));
        String viewDist = String.valueOf(Math.max(4, Math.min(16, p.getInt("viewDistance", 8))));
        String simDist = String.valueOf(Math.max(4, Math.min(16, p.getInt("simDistance", 6))));
        String onlineMode = String.valueOf(p.getBoolean("onlineMode", true));
        String chunkCaching = String.valueOf(p.getBoolean("chunkCaching", true));
        String allowNether = String.valueOf(p.getBoolean("allowNether", true));
        String allowEnd = String.valueOf(p.getBoolean("allowEnd", true));
        String spawnProt = String.valueOf(Math.max(0, Math.min(64, p.getInt("spawnProtection", 16))));

        toml = Config.set(toml, "", "default_difficulty", Config.quote(p.getString("difficulty", "Normal")));
        toml = Config.set(toml, "", "default_gamemode", Config.quote(p.getString("gamemode", "Survival")));
        toml = Config.set(toml, "", "hardcore", String.valueOf(p.getBoolean("hardcore", false)));
        toml = Config.set(toml, "", "allow_nether", allowNether);
        toml = Config.set(toml, "", "allow_end", allowEnd);
        toml = Config.set(toml, "", "spawn_protection", spawnProt);
        toml = Config.set(toml, "", "white_list", only);
        toml = Config.set(toml, "", "enforce_whitelist", only);
        for (String s : new String[] {"networking.java", "networking.bedrock"}) {
            toml = Config.set(toml, s, "enabled", "true");
            toml = Config.set(toml, s, "max_players", max);
            toml = Config.set(toml, s, "motd", motd);
            toml = Config.set(toml, s, "view_distance", viewDist);
            toml = Config.set(toml, s, "simulation_distance", simDist);
            toml = Config.set(toml, s, "online_mode", onlineMode);
        }
        toml = Config.set(toml, "networking.java", "address", "\"0.0.0.0:25565\"");
        toml = Config.set(toml, "networking.bedrock", "replace_username_spaces", "true");
        toml = Config.set(toml, "networking.bedrock", "chunk_caching", chunkCaching);

        int bedrockPort = activeBedrockPort(global);
        toml = Config.set(toml, "networking.bedrock.nethernet", "enabled", "true");
        toml = Config.set(toml, "networking.bedrock.nethernet", "address",
            Config.quote("0.0.0.0:" + bedrockPort));
        String extIp = global.getBoolean("tunnel", false)
            ? global.getString("bedrockExternalIp", "").trim() : "";
        toml = Config.set(toml, "networking.bedrock.nethernet", "external_ip", Config.quote(extIp));

        toml = Config.set(toml, "pvp", "enabled", String.valueOf(p.getBoolean("pvp", true)));
        toml = Config.set(toml, "telemetry", "enabled", String.valueOf(p.getBoolean("telemetry", false)));
        write(file, toml);
    }

    private void stopServer() {
        stopRequested = true;
        scheduledRestarting = false;
        Process running = process;
        if (running == null) {
            if (!busy) stopSelf();
            return;
        }
        status = "Stopping (saving world)...";
        updateNotification("Stopping (saving world)...");
        new Thread(() -> {
            try {
                OutputStream in = running.getOutputStream();
                in.write("stop\n".getBytes(StandardCharsets.UTF_8));
                in.flush();
                if (!running.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) running.destroy();
            } catch (IOException | InterruptedException e) {
                running.destroy();
            }
        }).start();
    }

    private Notification buildNotification(String text) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
            "server", "Server status", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0,
            new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stopIntent = PendingIntent.getService(this, 1,
            new Intent(this, ServerService.class).setAction(STOP),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, "server")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Pocket Pumpkin")
            .setContentText(text)
            .setContentIntent(open)
            .addAction(new Notification.Action.Builder(
                android.R.drawable.ic_media_pause, "Stop server", stopIntent).build())
            .setOngoing(true)
            .build();
    }

    @Override public void onDestroy() {
        Process running = process;
        if (running != null) running.destroy();
        stopTunnel();
        super.onDestroy();
    }
}
