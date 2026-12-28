package com.pocketpumpkin.app;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.nio.charset.StandardCharsets;

/** Minimal pure-Java QR Code encoder (ISO/IEC 18004, Versions 1–6, Byte mode, ECC M/L). */
final class QrCode {
    private static final int[] EXP = new int[512];
    private static final int[] LOG = new int[256];

    // [version-1] -> {dataCodewords, ecPerBlock, numBlocks} for ECC M (0) and L (1)
    private static final int[][] ECC_M = {
        {16, 10, 1},   // V1 (max 14 bytes)
        {28, 16, 1},   // V2 (max 26 bytes)
        {44, 26, 1},   // V3 (max 42 bytes)
        {64, 18, 2},   // V4 (max 62 bytes)
        {86, 24, 2},   // V5 (max 84 bytes)
        {108, 16, 4}   // V6 (max 106 bytes)
    };
    private static final int[][] ECC_L = {
        {19, 7, 1},    // V1 (max 17 bytes)
        {34, 10, 1},   // V2 (max 32 bytes)
        {55, 15, 1},   // V3 (max 53 bytes)
        {80, 20, 1},   // V4 (max 78 bytes)
        {108, 26, 1},  // V5 (max 106 bytes)
        {136, 18, 2}   // V6 (max 134 bytes)
    };
    private static final int[][] ALIGN = {
        {},
        {6, 18},
        {6, 22},
        {6, 26},
        {6, 30},
        {6, 34}
    };

    static {
        int x = 1;
        for (int i = 0; i < 255; i++) {
            EXP[i] = x;
            LOG[x] = i;
            x <<= 1;
            if ((x & 0x100) != 0) x ^= 0x11D;
        }
        for (int i = 255; i < 512; i++) EXP[i] = EXP[i - 255];
    }

    private QrCode() {}

    static Bitmap renderBitmap(String text, int scalePx) {
        boolean[][] matrix = encode(text);
        if (matrix == null) return null;
        int n = matrix.length;
        int quiet = 4;
        int totalModules = n + quiet * 2;
        int px = Math.max(4, scalePx);
        int size = totalModules * px;
        int[] pixels = new int[size * size];
        for (int i = 0; i < pixels.length; i++) pixels[i] = Color.WHITE;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                if (!matrix[r][c]) continue;
                int y0 = (r + quiet) * px;
                int x0 = (c + quiet) * px;
                for (int dy = 0; dy < px; dy++) {
                    int rowOffset = (y0 + dy) * size + x0;
                    for (int dx = 0; dx < px; dx++) {
                        pixels[rowOffset + dx] = Color.BLACK;
                    }
                }
            }
        }
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        bmp.setPixels(pixels, 0, size, 0, 0, size, size);
        return bmp;
    }

    static boolean[][] encode(String text) {
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        int version = -1;
        int ecFormatBits = 0; // M = 00
        int[] spec = null;
        for (int v = 1; v <= 6; v++) {
            int maxBytes = ECC_M[v - 1][0] - 2;
            if (data.length <= maxBytes) {
                version = v;
                spec = ECC_M[v - 1];
                ecFormatBits = 0; // M
                break;
            }
        }
        if (version < 0) {
            for (int v = 1; v <= 6; v++) {
                int maxBytes = ECC_L[v - 1][0] - 2;
                if (data.length <= maxBytes) {
                    version = v;
                    spec = ECC_L[v - 1];
                    ecFormatBits = 1; // L
                    break;
                }
            }
        }
        if (version < 0 || spec == null) return null;

        int totalDataCw = spec[0];
        int ecPerBlock = spec[1];
        int numBlocks = spec[2];
        int dataPerBlock = totalDataCw / numBlocks;

        // Build bit stream: Byte mode (0100) + 8-bit length + data + terminator + pad bytes
        byte[] dataCw = new byte[totalDataCw];
        BitWriter bw = new BitWriter(totalDataCw * 8);
        bw.write(0b0100, 4);
        bw.write(data.length, 8);
        for (byte b : data) bw.write(b & 0xFF, 8);
        bw.write(0, Math.min(4, totalDataCw * 8 - bw.bitLen));
        while ((bw.bitLen & 7) != 0) bw.write(0, 1);
        int padIdx = 0;
        while (bw.bitLen < totalDataCw * 8) {
            bw.write((padIdx++ & 1) == 0 ? 0xEC : 0x11, 8);
        }
        bw.toBytes(dataCw);

        // Split into blocks & compute Reed-Solomon EC codewords
        byte[][] dataBlocks = new byte[numBlocks][dataPerBlock];
        byte[][] ecBlocks = new byte[numBlocks][ecPerBlock];
        for (int b = 0; b < numBlocks; b++) {
            System.arraycopy(dataCw, b * dataPerBlock, dataBlocks[b], 0, dataPerBlock);
            ecBlocks[b] = rsEncode(dataBlocks[b], ecPerBlock);
        }

        // Interleave data then EC codewords
        int totalCw = totalDataCw + numBlocks * ecPerBlock;
        byte[] allCw = new byte[totalCw];
        int k = 0;
        for (int i = 0; i < dataPerBlock; i++) {
            for (int b = 0; b < numBlocks; b++) allCw[k++] = dataBlocks[b][i];
        }
        for (int i = 0; i < ecPerBlock; i++) {
            for (int b = 0; b < numBlocks; b++) allCw[k++] = ecBlocks[b][i];
        }

        int size = 17 + 4 * version;
        boolean[][] base = new boolean[size][size];
        boolean[][] reserved = new boolean[size][size];

        drawFinder(base, reserved, 0, 0);
        drawFinder(base, reserved, 0, size - 7);
        drawFinder(base, reserved, size - 7, 0);

        // Timing patterns
        for (int i = 8; i < size - 8; i++) {
            boolean dark = (i & 1) == 0;
            base[6][i] = dark;
            reserved[6][i] = true;
            base[i][6] = dark;
            reserved[i][6] = true;
        }

        // Alignment patterns
        int[] centers = ALIGN[version - 1];
        for (int cr : centers) {
            for (int cc : centers) {
                if (reserved[cr][cc]) continue;
                drawAlignment(base, reserved, cr, cc);
            }
        }

        // Dark module
        base[4 * version + 9][8] = true;
        reserved[4 * version + 9][8] = true;

        // Reserve format info strips
        for (int i = 0; i < 9; i++) {
            if (i != 6) {
                reserved[8][i] = true;
                reserved[i][8] = true;
            }
        }
        for (int i = 0; i < 8; i++) {
            reserved[8][size - 1 - i] = true;
            if (i < 7) reserved[size - 1 - i][8] = true;
        }

        // Place data bits in zig-zag order
        int bitIdx = 0;
        int totalBits = allCw.length * 8;
        boolean upward = true;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int step = 0; step < size; step++) {
                int r = upward ? (size - 1 - step) : step;
                for (int dx = 0; dx < 2; dx++) {
                    int c = right - dx;
                    if (reserved[r][c]) continue;
                    boolean dark = false;
                    if (bitIdx < totalBits) {
                        int b = allCw[bitIdx >> 3] & 0xFF;
                        dark = ((b >> (7 - (bitIdx & 7))) & 1) == 1;
                        bitIdx++;
                    }
                    base[r][c] = dark;
                }
            }
            upward = !upward;
        }

        // Choose mask (0..7) with lowest penalty score
        int bestMask = 0;
        int bestPenalty = Integer.MAX_VALUE;
        boolean[][] best = null;
        for (int mask = 0; mask < 8; mask++) {
            boolean[][] cand = applyMaskAndFormat(base, reserved, size, ecFormatBits, mask);
            int p = penaltyScore(cand, size);
            if (p < bestPenalty) {
                bestPenalty = p;
                bestMask = mask;
                best = cand;
            }
        }
        return best;
    }

    private static void drawFinder(boolean[][] m, boolean[][] res, int top, int left) {
        int size = m.length;
        for (int r = -1; r <= 7; r++) {
            for (int c = -1; c <= 7; c++) {
                int rr = top + r, cc = left + c;
                if (rr < 0 || rr >= size || cc < 0 || cc >= size) continue;
                boolean dark = r >= 0 && r <= 6 && c >= 0 && c <= 6 &&
                    (r == 0 || r == 6 || c == 0 || c == 6 || (r >= 2 && r <= 4 && c >= 2 && c <= 4));
                m[rr][cc] = dark;
                res[rr][cc] = true;
            }
        }
    }

    private static void drawAlignment(boolean[][] m, boolean[][] res, int cr, int cc) {
        for (int r = -2; r <= 2; r++) {
            for (int c = -2; c <= 2; c++) {
                boolean dark = Math.abs(r) == 2 || Math.abs(c) == 2 || (r == 0 && c == 0);
                m[cr + r][cc + c] = dark;
                res[cr + r][cc + c] = true;
            }
        }
    }

    private static boolean maskBit(int mask, int r, int c) {
        switch (mask) {
            case 0: return ((r + c) & 1) == 0;
            case 1: return (r & 1) == 0;
            case 2: return (c % 3) == 0;
            case 3: return ((r + c) % 3) == 0;
            case 4: return (((r / 2) + (c / 3)) & 1) == 0;
            case 5: return ((r * c) % 2 + (r * c) % 3) == 0;
            case 6: return ((((r * c) % 2) + ((r * c) % 3)) & 1) == 0;
            default: return ((((r + c) % 2) + ((r * c) % 3)) & 1) == 0;
        }
    }

    private static boolean[][] applyMaskAndFormat(boolean[][] base, boolean[][] res, int size, int ecBits, int mask) {
        boolean[][] m = new boolean[size][size];
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                boolean dark = base[r][c];
                if (!res[r][c] && maskBit(mask, r, c)) dark = !dark;
                m[r][c] = dark;
            }
        }
        int fmt = formatBits(ecBits, mask);
        // Place around top-left finder
        for (int i = 0; i <= 5; i++) m[8][i] = ((fmt >> (14 - i)) & 1) == 1;
        m[8][7] = ((fmt >> 8) & 1) == 1;
        m[8][8] = ((fmt >> 7) & 1) == 1;
        m[7][8] = ((fmt >> 6) & 1) == 1;
        for (int i = 0; i <= 5; i++) m[5 - i][8] = ((fmt >> (5 - i)) & 1) == 1;
        // Place in bottom-left and top-right strips
        for (int i = 0; i <= 6; i++) m[size - 1 - i][8] = ((fmt >> (14 - i)) & 1) == 1;
        for (int i = 0; i <= 7; i++) m[8][size - 8 + i] = ((fmt >> (7 - i)) & 1) == 1;
        return m;
    }

    private static int formatBits(int ecBits, int mask) {
        int data = (ecBits << 3) | mask;
        int rem = data << 10;
        for (int i = 14; i >= 10; i--) {
            if (((rem >> i) & 1) == 1) rem ^= (0x537 << (i - 10));
        }
        return ((data << 10) | rem) ^ 0x5412;
    }

    private static int penaltyScore(boolean[][] m, int size) {
        int penalty = 0;
        // Rule 1: runs of 5+ same color
        for (int r = 0; r < size; r++) {
            int run = 1;
            for (int c = 1; c < size; c++) {
                if (m[r][c] == m[r][c - 1]) {
                    run++;
                    if (run == 5) penalty += 3;
                    else if (run > 5) penalty += 1;
                } else run = 1;
            }
        }
        for (int c = 0; c < size; c++) {
            int run = 1;
            for (int r = 1; r < size; r++) {
                if (m[r][c] == m[r - 1][c]) {
                    run++;
                    if (run == 5) penalty += 3;
                    else if (run > 5) penalty += 1;
                } else run = 1;
            }
        }
        // Rule 2: 2x2 blocks
        for (int r = 0; r < size - 1; r++) {
            for (int c = 0; c < size - 1; c++) {
                boolean v = m[r][c];
                if (m[r][c + 1] == v && m[r + 1][c] == v && m[r + 1][c + 1] == v) penalty += 3;
            }
        }
        // Rule 4: dark ratio balance
        int dark = 0;
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) if (m[r][c]) dark++;
        }
        int total = size * size;
        int pct = dark * 100 / total;
        penalty += (Math.abs(pct - 50) / 5) * 10;
        return penalty;
    }

    private static byte[] rsEncode(byte[] data, int ecLen) {
        int[] gen = rsGenerator(ecLen);
        int[] msg = new int[data.length + ecLen];
        for (int i = 0; i < data.length; i++) msg[i] = data[i] & 0xFF;
        for (int i = 0; i < data.length; i++) {
            int coef = msg[i];
            if (coef != 0) {
                for (int j = 0; j < gen.length; j++) {
                    msg[i + j] ^= gfMul(gen[j], coef);
                }
            }
        }
        byte[] ec = new byte[ecLen];
        for (int i = 0; i < ecLen; i++) ec[i] = (byte) msg[data.length + i];
        return ec;
    }

    private static int[] rsGenerator(int degree) {
        int[] g = {1};
        for (int i = 0; i < degree; i++) {
            int[] next = new int[g.length + 1];
            for (int j = 0; j < g.length; j++) {
                next[j] ^= g[j];
                next[j + 1] ^= gfMul(g[j], EXP[i]);
            }
            g = next;
        }
        return g;
    }

    private static int gfMul(int a, int b) {
        if (a == 0 || b == 0) return 0;
        return EXP[LOG[a] + LOG[b]];
    }

    private static final class BitWriter {
        final byte[] buf;
        int bitLen = 0;

        BitWriter(int maxBits) {
            buf = new byte[(maxBits + 7) / 8];
        }

        void write(int value, int count) {
            for (int i = count - 1; i >= 0; i--) {
                if (((value >> i) & 1) == 1) {
                    buf[bitLen >> 3] |= (byte) (1 << (7 - (bitLen & 7)));
                }
                bitLen++;
            }
        }

        void toBytes(byte[] out) {
            System.arraycopy(buf, 0, out, 0, Math.min(buf.length, out.length));
        }
    }

    static void showJoinCardDialog(MainActivity ui) {
        String serverName = ui.prefs().getString("name", "My Pocket Server");
        boolean tunnelOn = ui.globalPrefs().getBoolean("tunnel", false);
        String javaPub = ui.globalPrefs().getString("publicAddress", "").trim();
        String bedPub = ui.globalPrefs().getString("bedrockAddress", "").trim();
        int bPort = ServerService.activeBedrockPort(ui.globalPrefs());
        String local = ui.ip != null ? ui.ip : "127.0.0.1";

        String bedHost = (tunnelOn && !bedPub.isEmpty()) ? bedPub : (local + ":" + bPort);
        String bedIpOnly = bedHost;
        int bedPortVal = bPort;
        int colon = bedHost.lastIndexOf(':');
        if (colon > 0) {
            bedIpOnly = bedHost.substring(0, colon);
            try { bedPortVal = Integer.parseInt(bedHost.substring(colon + 1)); } catch (NumberFormatException ignored) {}
        }
        final String bedrockPayload = "minecraft://?addExternalServer=" + serverName + "|" + bedIpOnly + ":" + bedPortVal;
        final String javaPayload = (tunnelOn && !javaPub.isEmpty()) ? javaPub : (local + ":25565");

        final boolean[] showBedrock = {true};

        LinearLayout root = new LinearLayout(ui);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(10));
        root.setBackgroundColor(MainActivity.CARD);

        ImageView img = new ImageView(ui);
        img.setBackgroundColor(Color.WHITE);
        img.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6));
        LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(ui.dp(240), ui.dp(240));
        imgLp.setMargins(0, 0, 0, ui.dp(10));
        root.addView(img, imgLp);

        TextView modeLabel = new TextView(ui);
        modeLabel.setTextSize(12);
        modeLabel.setTextColor(MainActivity.ACCENT);
        modeLabel.setTypeface(null, Typeface.BOLD);
        modeLabel.setGravity(Gravity.CENTER);
        root.addView(modeLabel);

        TextView addrLabel = new TextView(ui);
        addrLabel.setTextSize(12);
        addrLabel.setTextColor(MainActivity.TEXT_MUTED);
        addrLabel.setGravity(Gravity.CENTER);
        addrLabel.setPadding(0, ui.dp(4), 0, ui.dp(10));
        root.addView(addrLabel);

        Button toggleBtn = new Button(ui);
        toggleBtn.setAllCaps(false);
        toggleBtn.setTextSize(13);
        toggleBtn.setTextColor(MainActivity.TEXT_MAIN);
        toggleBtn.setBackground(ui.rounded(MainActivity.CARD_ALT, MainActivity.BORDER, 8));
        root.addView(toggleBtn, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        Runnable refresh = () -> {
            String payload = showBedrock[0] ? bedrockPayload : javaPayload;
            Bitmap bmp = renderBitmap(payload, 8);
            if (bmp != null) {
                img.setImageBitmap(bmp);
                modeLabel.setText(showBedrock[0]
                    ? "BEDROCK ONE-TAP LINK"
                    : "JAVA / PLAIN ADDRESS");
                addrLabel.setText(payload);
            } else {
                modeLabel.setText("Address too long for QR");
                addrLabel.setText(payload);
            }
            toggleBtn.setText(showBedrock[0]
                ? "Switch to Java / plain address"
                : "Switch to Bedrock one-tap link");
        };
        toggleBtn.setOnClickListener(v -> {
            showBedrock[0] = !showBedrock[0];
            refresh.run();
        });
        refresh.run();

        new AlertDialog.Builder(ui)
            .setTitle("QR Join Card — " + serverName)
            .setView(root)
            .setPositiveButton("Close", null)
            .show();
    }
}
