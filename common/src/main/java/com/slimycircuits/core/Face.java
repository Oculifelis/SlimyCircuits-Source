package com.slimycircuits.core;

import net.minecraft.core.Direction;

/** One surface inside a Surface Circuit space. Mutable; the owning block entity saves it as an int array. */
public final class Face {
    public static final int NONE = 0, PASTE = 1, REPEATER = 2, COMPARATOR = 3, PART = 4;
    public static final int LEN = 16;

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

    public static Face paste() {
        Face f = new Face();
        f.kind = PASTE;
        return f;
    }

    public boolean isPaste() {
        return kind == PASTE;
    }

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
