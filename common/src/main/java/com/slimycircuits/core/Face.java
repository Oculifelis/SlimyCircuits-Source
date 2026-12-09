package com.slimycircuits.core;

import net.minecraft.core.Direction;

/**
 * One surface inside a Surface Circuit space. Mutable; the owning block entity saves it as an int array.
 * The fixed sixteen-int record never changes size, so older worlds keep loading; per-side outputs and the
 * state of the living parts are saved beside it in a separate array (see {@link #packExtra}).
 */
public final class Face {
    public static final int NONE = 0, PASTE = 1, REPEATER = 2, COMPARATOR = 3, PART = 4;
    public static final int LEN = 16;
    /** Ints of part state kept beside the fixed record. */
    public static final int EXTRA = 8;
    /** Stored record size in the side array: the packed outputs, then the part state. */
    private static final int EXTRA_STRIDE = 1 + EXTRA;

    public int kind;
    /** Bit per Direction ordinal: arms of a paste trail. */
    public int arms;
    /** Paste strength, or output level of a component. */
    public int power;
    /** Direction ordinal the component output points at. */
    public int facing;
    /** Repeater delay setting 1..4. */
    public int delay = 1;
    /** Comparator mode: 0 compare, 1 subtract. */
    public int mode;
    public boolean locked;
    /** Part ordinal for kind PART. */
    public int part;
    /** Part setting (clock period, slow wait, rotary output, frequency). */
    public int setting;
    /** Target level waiting to be applied, or -1. */
    public int pending = -1;
    public long due;
    public long start;
    /** Counter value. */
    public int count;
    /** Previous input levels, one bit each, for edge detection. */
    public int aux;
    /** Output level toward each Direction ordinal, four bits each, for parts that drive several sides. */
    public int outs;
    /** Extra state of the living parts (chaos position, charge, held values). */
    public final int[] extra = new int[EXTRA];

    public int out(Direction d) { return outs >> (d.ordinal() * 4) & 15; }

    public static int withOut(int outs, Direction d, int v) {
        int sh = d.ordinal() * 4;
        return outs & ~(15 << sh) | Math.max(0, Math.min(15, v)) << sh;
    }

    public double getD(int i) { return Double.longBitsToDouble(getL(i)); }

    public void setD(int i, double v) { setL(i, Double.doubleToRawLongBits(v)); }

    public long getL(int i) { return (extra[i] & 0xFFFFFFFFL) | ((long) extra[i + 1] << 32); }

    public void setL(int i, long v) {
        extra[i] = (int) v;
        extra[i + 1] = (int) (v >>> 32);
    }

    public static Face paste() {
        Face f = new Face();
        f.kind = PASTE;
        return f;
    }

    public boolean isPaste() {
        return kind == PASTE;
    }

    /** Paid centre dots use the spare paste-only aux bit. A saved bare dot always counts as one paste. */
    public boolean paidCentre() { return arms == 0 || (aux & 1) != 0; }

    public int pasteAmount() { return Integer.bitCount(arms) + (paidCentre() ? 1 : 0); }

    public boolean isComponent() {
        return kind >= REPEATER;
    }

    public Part partType() {
        return Part.ALL[part];
    }

    public boolean hasArm(Direction d) {
        return (arms & (1 << d.ordinal())) != 0;
    }

    public int[] save() {
        long due = this.due, start = this.start;
        return new int[] {kind, arms, power, facing, delay, mode, locked ? 1 : 0, part, setting, pending,
                (int) due, (int) (due >>> 32), (int) start, (int) (start >>> 32), count, aux};
    }

    public static Face load(int[] a, int off) {
        Face f = new Face();
        f.kind = a[off];
        f.arms = a[off + 1];
        f.power = a[off + 2];
        f.facing = a[off + 3];
        f.delay = a[off + 4];
        f.mode = a[off + 5];
        f.locked = a[off + 6] != 0;
        f.part = a[off + 7];
        f.setting = a[off + 8];
        f.pending = a[off + 9];
        f.due = (a[off + 10] & 0xFFFFFFFFL) | ((long) a[off + 11] << 32);
        f.start = (a[off + 12] & 0xFFFFFFFFL) | ((long) a[off + 13] << 32);
        f.count = a[off + 14];
        f.aux = a[off + 15];
        return f.sanitize();
    }

    /** Side array for the six faces: a stride header, then outputs and part state per face. Empty faces save zeros. */
    public static int[] packExtra(Face[] faces) {
        int[] out = new int[1 + 6 * EXTRA_STRIDE];
        out[0] = EXTRA_STRIDE;
        for (int i = 0; i < 6; i++) {
            Face f = faces[i];
            if (f == null) continue;
            int o = 1 + i * EXTRA_STRIDE;
            out[o] = f.outs;
            System.arraycopy(f.extra, 0, out, o + 1, EXTRA);
        }
        return out;
    }

    /** Load the side array saved by {@link #packExtra}. Missing or short data (older worlds) leaves the defaults. */
    public static void unpackExtra(Face[] faces, int[] a) {
        if (a == null || a.length < 1 || a[0] < 1) return;
        int stride = a[0];
        for (int i = 0; i < 6; i++) {
            Face f = faces[i];
            int o = 1 + i * stride;
            if (f == null || a.length < o + 1) continue;
            f.outs = a[o] & 0xFFFFFF;
            int n = Math.min(Math.min(EXTRA, stride - 1), a.length - o - 1);
            if (n > 0) System.arraycopy(a, o + 1, f.extra, 0, n);
        }
    }

    /** Block data can be edited by commands, structures and other mods: pull every field back into range. */
    private Face sanitize() {
        if (kind < NONE || kind > PART || (kind == PART && (part < 0 || part >= Part.ALL.length))) {
            kind = NONE;
            return this;
        }
        arms &= 63;
        power = Math.max(0, Math.min(15, power));
        facing = Math.floorMod(facing, 6);
        delay = Math.max(1, Math.min(4, delay));
        mode = mode == 1 ? 1 : 0;
        setting = kind == PART ? Math.max(0, Math.min(Part.ALL[part].settingCount() - 1, setting)) : 0;
        if (pending < -1 || pending > 15) pending = -1;
        count = Math.max(0, count);
        return this;
    }
}
