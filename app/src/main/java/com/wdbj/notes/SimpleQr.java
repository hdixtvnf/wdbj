package com.wdbj.notes;

import android.graphics.Bitmap;
import android.graphics.Color;

import java.nio.charset.StandardCharsets;

/**
 * Minimal pure-Java QR Code generator (Version 1-3, Byte mode, EC Level L).
 * Zero external dependencies.
 */
public class SimpleQr {
    private static final int[] DATA_CAP = {0, 17, 32, 53};
    private static final int[] EC_COUNT = {0, 7, 10, 15};
    private static final int[] ALIGN_POS = {0, 0, 18, 22};

    private static final int[] GF_EXP = new int[512];
    private static final int[] GF_LOG = new int[256];

    static {
        int x = 1;
        for (int i = 0; i < 255; i++) {
            GF_EXP[i] = x;
            GF_LOG[x] = i;
            x <<= 1;
            if ((x & 0x100) != 0) x ^= 0x11D;
        }
        for (int i = 255; i < 512; i++) GF_EXP[i] = GF_EXP[i - 255];
    }

    private static int gfMul(int a, int b) {
        if (a == 0 || b == 0) return 0;
        return GF_EXP[GF_LOG[a] + GF_LOG[b]];
    }

    private static int[] rsRemainder(int[] data, int ecLen) {
        int[] gen = {1};
        for (int i = 0; i < ecLen; i++) {
            int[] next = new int[gen.length + 1];
            int factor = GF_EXP[i];
            for (int j = 0; j < gen.length; j++) {
                next[j] ^= gen[j];
                next[j + 1] ^= gfMul(gen[j], factor);
            }
            gen = next;
        }
        int[] res = new int[data.length + ecLen];
        System.arraycopy(data, 0, res, 0, data.length);
        for (int i = 0; i < data.length; i++) {
            int coef = res[i];
            if (coef != 0) {
                for (int j = 0; j < gen.length; j++) {
                    res[i + j] ^= gfMul(gen[j], coef);
                }
            }
        }
        int[] ec = new int[ecLen];
        System.arraycopy(res, data.length, ec, 0, ecLen);
        return ec;
    }

    public static Bitmap encode(String text, int sizePx) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        int ver = 1;
        while (ver <= 3 && bytes.length > DATA_CAP[ver]) ver++;
        if (ver > 3) return null;

        int dataCap = DATA_CAP[ver];
        int ecLen = EC_COUNT[ver];
        int[] data = new int[dataCap];
        int bitPos = 0;

        // Mode 0100 (Byte), 8-bit length
        bitPos = putBits(data, bitPos, 0b0100, 4);
        bitPos = putBits(data, bitPos, bytes.length, 8);
        for (byte b : bytes) {
            bitPos = putBits(data, bitPos, b & 0xFF, 8);
        }
        int maxBits = dataCap * 8;
        int term = Math.min(4, maxBits - bitPos);
        bitPos = putBits(data, bitPos, 0, term);
        while (bitPos % 8 != 0) bitPos = putBits(data, bitPos, 0, 1);
        int padIdx = 0;
        while (bitPos < maxBits) {
            bitPos = putBits(data, bitPos, (padIdx++ % 2 == 0) ? 0xEC : 0x11, 8);
        }

        int[] ec = rsRemainder(data, ecLen);
        int[] all = new int[dataCap + ecLen];
        System.arraycopy(data, 0, all, 0, dataCap);
        System.arraycopy(ec, 0, all, dataCap, ecLen);

        int n = ver * 4 + 17;
        boolean[][] modules = new boolean[n][n];
        boolean[][] reserved = new boolean[n][n];

        drawFinder(modules, reserved, 0, 0);
        drawFinder(modules, reserved, n - 7, 0);
        drawFinder(modules, reserved, 0, n - 7);
        if (ver >= 2) drawAlign(modules, reserved, ALIGN_POS[ver], ALIGN_POS[ver]);

        for (int i = 8; i < n - 8; i++) {
            boolean dark = (i % 2 == 0);
            setMod(modules, reserved, 6, i, dark);
            setMod(modules, reserved, i, 6, dark);
        }
        setMod(modules, reserved, n - 8, 8, true);

        // Reserve format info
        for (int i = 0; i < 9; i++) {
            if (i != 6) {
                reserved[8][i] = true;
                reserved[i][8] = true;
            }
        }
        for (int i = n - 8; i < n; i++) {
            reserved[8][i] = true;
            reserved[i][8] = true;
        }

        // Place data bits
        int totalBits = all.length * 8;
        int idx = 0;
        for (int right = n - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int vert = 0; vert < n; vert++) {
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    boolean upward = ((right + 1) & 2) == 0;
                    int y = upward ? (n - 1 - vert) : vert;
                    if (!reserved[y][x] && idx < totalBits) {
                        int b = (all[idx / 8] >> (7 - (idx % 8))) & 1;
                        modules[y][x] = (b == 1);
                        idx++;
                    }
                }
            }
        }

        // Apply mask 0: (y + x) % 2 == 0
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (!reserved[y][x] && ((y + x) % 2 == 0)) {
                    modules[y][x] = !modules[y][x];
                }
            }
        }

        // Format info for EC Level L (01) + Mask 0 (000) -> 111011111000100
        int fmt = 0b111011111000100;
        for (int i = 0; i < 15; i++) {
            boolean dark = ((fmt >> (14 - i)) & 1) == 1;
            if (i < 6) modules[8][i] = dark;
            else if (i < 8) modules[8][i + 1] = dark;
            else modules[8][n - 15 + i] = dark;

            if (i < 8) modules[n - 1 - i][8] = dark;
            else if (i < 9) modules[7][8] = dark;
            else modules[14 - i][8] = dark;
        }

        int quiet = 2;
        int total = n + quiet * 2;
        int scale = Math.max(1, sizePx / total);
        int imgSize = total * scale;
        Bitmap bmp = Bitmap.createBitmap(imgSize, imgSize, Bitmap.Config.RGB_565);
        bmp.eraseColor(Color.WHITE);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (modules[y][x]) {
                    for (int dy = 0; dy < scale; dy++) {
                        for (int dx = 0; dx < scale; dx++) {
                            bmp.setPixel((x + quiet) * scale + dx, (y + quiet) * scale + dy, Color.BLACK);
                        }
                    }
                }
            }
        }
        return bmp;
    }

    private static int putBits(int[] data, int bitPos, int val, int len) {
        for (int i = len - 1; i >= 0; i--) {
            if (((val >> i) & 1) == 1) {
                data[bitPos / 8] |= (1 << (7 - (bitPos % 8)));
            }
            bitPos++;
        }
        return bitPos;
    }

    private static void setMod(boolean[][] m, boolean[][] r, int y, int x, boolean dark) {
        m[y][x] = dark;
        r[y][x] = true;
    }

    private static void drawFinder(boolean[][] m, boolean[][] r, int y0, int x0) {
        for (int y = -1; y <= 7; y++) {
            for (int x = -1; x <= 7; x++) {
                int yy = y0 + y, xx = x0 + x;
                if (yy < 0 || yy >= m.length || xx < 0 || xx >= m.length) continue;
                boolean dark = (y >= 0 && y <= 6 && x >= 0 && x <= 6) &&
                        (y == 0 || y == 6 || x == 0 || x == 6 || (y >= 2 && y <= 4 && x >= 2 && x <= 4));
                setMod(m, r, yy, xx, dark);
            }
        }
    }

    private static void drawAlign(boolean[][] m, boolean[][] r, int cy, int cx) {
        for (int y = -2; y <= 2; y++) {
            for (int x = -2; x <= 2; x++) {
                boolean dark = (Math.abs(y) == 2 || Math.abs(x) == 2 || (y == 0 && x == 0));
                setMod(m, r, cy + y, cx + x, dark);
            }
        }
    }
}
