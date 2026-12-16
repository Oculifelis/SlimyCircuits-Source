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
    /** Text the part remembers, such as a Block Detector or Drop Sensor sample; empty for none. Saved by the block. */
    public String text = "";
    /** Player who sealed the face with wax, or null. Saved by the block. */
    public java.util.UUID owner;
    /** Parsed form of {@link #text}, kept while the text stays the same. Not saved. */
    public Object parsed;
    public String parsedFrom;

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

    private static final java.util.regex.Pattern BLOCK_ID = java.util.regex.Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_./-]+");

    /** A saved cover name, or null when edited data left something that is not a block id. */
    public static String cleanCover(String name) {
        return name != null && !name.isEmpty() && BLOCK_ID.matcher(name).matches() ? name : null;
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

    /** Paste variants, kept in the paste-only aux bits beside the paid centre bit. 0 is plain paste. */
    public static final int GLOW = 2, GHOST = 4, VARIANTS = GLOW | GHOST;

    /** The paste variant of this face: 0, {@link #GLOW} or {@link #GHOST}. */
    public int variant() { return kind == PASTE ? aux & VARIANTS : 0; }

    public boolean isGlow() { return variant() == GLOW; }

    public boolean isGhost() { return variant() == GHOST; }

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
            // Long arithmetic: a huge stride from edited data must not wrap round to a negative offset.
            long start = 1L + (long) i * stride;
            if (f == null || start + 1 > a.length) continue;
            int o = (int) start;
            f.outs = a[o] & 0xFFFFFF;
            int n = (int) Math.min(Math.min(EXTRA, stride - 1L), a.length - start - 1);
            if (n > 0) System.arraycopy(a, o + 1, f.extra, 0, n);
            f.cleanDoubles();
        }
    }

    /** Part state slots that hold a double, by part. Slot i covers extra[i] and extra[i + 1]. */
    static int[] doubleSlots(Part p) {
        return switch (p) {
            case SLOW_OOZE, TRIPLE_OOZE -> new int[] {0, 2, 4};
            case RIPPLE_SKIN, BEAT_FOLLOWER, BENJO_BLOB, BOING_GEL, GLOOP_HUNT -> new int[] {0, 2};
            case FADE_GEL, SPARK_BLOB, MEMORY_VEIN, DRIP_OSCILLATOR, FIREFLY_GEL, LIGHT_SENSOR, RATE_GEL -> new int[] {0};
            default -> new int[0];
        };
    }

    /** NaN or infinity in a saved double (edited data) would stick for ever: reset such values to zero. */
    void cleanDoubles() {
        if (kind != PART || part < 0 || part >= Part.ALL.length) return;
        for (int slot : doubleSlots(Part.ALL[part])) {
            if (!Double.isFinite(getD(slot))) setD(slot, 0);
        }
    }

    /**
     * Fit the record to the surface it lies on: a component cannot point into or away from its support,
     * and paste arms only run along the surface. Called with the support ordinal once it is known.
     */
    public Face fitSide(int side) {
        if (side < 0 || side > 5) return this;
        Direction sup = Direction.values()[side];
        int axisBits = 1 << sup.ordinal() | 1 << sup.getOpposite().ordinal();
        if (kind == PASTE) arms &= ~axisBits;
        else if (isComponent() && Direction.values()[facing].getAxis() == sup.getAxis()) facing = Dirs.plane(sup)[0].ordinal();
        return this;
    }

    /** Most settings kept for a part whose setting list a data pack can lengthen; the value read wraps round. */
    public static final int PACK_SETTING_MAX = 63;

    /** Block data can be edited by commands, structures and other mods: pull every field back into range. */
    private Face sanitize() {
        // a part whose family is switched off in the settings is dropped, like a block the game no longer knows
        if (kind < NONE || kind > PART || (kind == PART && !Group.enabled(part))) {
            kind = NONE;
            return this;
        }
        arms &= 63;
        power = Math.max(0, Math.min(15, power));
        facing = Math.floorMod(facing, 6);
        delay = Math.max(1, Math.min(4, delay));
        mode = mode == 1 ? 1 : 0;
        if (kind == PART) {
            Part p = Part.ALL[part];
            // Parts whose setting list comes from the pack keep any setting the pack may offer; the rest clamp to their own list.
            int top = switch (p) {
                case STATE_CELL, JELLY_JAR, GRAPH_PANEL, SEQUENCER -> Integer.MAX_VALUE;
                default -> p.packSettings() ? PACK_SETTING_MAX : p.settingCount() - 1;
            };
            setting = Math.max(0, Math.min(top, setting));
        } else setting = 0;
        if (kind == PASTE) {
            // one variant at most; with the variants switched off the face stays as plain paste
            aux &= 1 | VARIANTS;
            if ((aux & VARIANTS) == VARIANTS || !Group.PASTE_VARIANTS.on()) aux &= 1;
        }
        if (pending < -1 || pending > 15) pending = -1;
        count = Math.max(0, count);
        return this;
    }
}
