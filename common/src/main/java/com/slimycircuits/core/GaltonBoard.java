package com.slimycircuits.core;

/**
 * Galton Gel state: a pulse on the back drops a ball through a few peg rows and it leaves through one of five
 * outputs. Bin 0 is the front, -1 and 1 the left and right, -2 and 2 the bottom and top. Each peg's left or right
 * comes from a saved xorshift state, so the walk is chaotic but repeats exactly for the same state.
 */
public final class GaltonBoard {
    public static final int NO_BIN = 99;

    /** Xorshift state; zero means not seeded yet. */
    public int seed;
    /** Index into the pack's peg row list. */
    public int rowsSetting;
    /** Bin the current pulse leaves through, or {@link #NO_BIN}. */
    public int bin = NO_BIN;
    public long until;
    public boolean input;

    /** Drop one ball through {@code rows} pegs and return its bin. */
    public int drop(int rows) {
        int rights = 0;
        for (int r = 0; r < rows; r++) {
            seed = Living.xorshift(seed);
            if ((seed >>> 16 & 1) != 0) rights++;
        }
        return Living.galtonBin(rights, rows);
    }

    /**
     * One tick: a rising input drops a ball and starts a pulse of {@code pulseTicks}. Returns true when the lit output
     * or the input lamp changed.
     */
    public boolean tick(boolean in, long now, int rows, int pulseTicks, int salt) {
        boolean changed = false;
        if (seed == 0) seed = salt == 0 ? 1 : salt;
        if (in && !input) {
            bin = drop(rows);
            until = now + pulseTicks;
            changed = true;
        } else if (bin != NO_BIN && now >= until) {
            bin = NO_BIN;
            changed = true;
        }
        if (in != input) {
            input = in;
            changed = true;
        }
        return changed;
    }

    /** Level sent out of bin {@code b}. */
    public int level(int b) {
        return bin == b ? 15 : 0;
    }

    public int[] save() {
        return new int[] {seed, rowsSetting, bin, (int) until, (int) (until >>> 32), input ? 1 : 0};
    }

    public void load(int[] a) {
        if (a == null || a.length < 6) return;
        seed = a[0];
        rowsSetting = Math.max(0, a[1]);
        bin = a[2] >= -2 && a[2] <= 2 ? a[2] : NO_BIN;
        until = (a[3] & 0xFFFFFFFFL) | ((long) a[4] << 32);
        input = a[5] != 0;
    }
}
