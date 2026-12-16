package com.slimycircuits.core;

/** Readings of the sensor parts that need no world, so checks can run them directly. */
public final class Sensors {
    private Sensors() {}

    /** Moon light level by phase, full moon first. */
    public static final int[] MOON_LIGHT = {15, 11, 8, 4, 0, 4, 8, 11};

    /** Calendar output: time of day, day count, moon light or moon phase. */
    public static int calendar(int mode, long dayTime, int moonPhase) {
        int phase = Math.floorMod(moonPhase, 8);
        return switch (Math.floorMod(mode, 4)) {
            case 0 -> (int) (Math.floorMod(dayTime, 24000L) / 1500);
            case 1 -> (int) Math.floorMod(Math.floorDiv(dayTime, 24000L), 16L);
            case 2 -> MOON_LIGHT[phase];
            default -> phase + 1;
        };
    }

    /** Fill Sensor level at which it turns on. */
    public static int fillOn(Face f, CircuitTimings t) {
        return fillOn(f.setting, t.fillDefaultOn);
    }

    public static int fillOn(int setting, int defaultOn) {
        return setting == 0 ? defaultOn : Math.max(1, setting >> 4 & 15);
    }

    /** Fill Sensor level at or below which it turns off; always under the on level. */
    public static int fillOff(Face f, CircuitTimings t) {
        return fillOff(f.setting, t.fillDefaultOn, t.fillDefaultOff);
    }

    public static int fillOff(int setting, int defaultOn, int defaultOff) {
        int on = fillOn(setting, defaultOn);
        int off = setting == 0 ? defaultOff : setting & 15;
        return Math.max(0, Math.min(off, on - 1));
    }

    /** Next Fill Sensor setting: plain use steps the on level, sneak steps the off level. */
    public static int fillStep(int on, int off, boolean sneak) {
        if (sneak) off = (off + 1) % on;
        else {
            on = on % 15 + 1;
            off = Math.min(off, on - 1);
        }
        return on << 4 | off;
    }

    /** Fill Sensor output: on from the on level up, off at the off level or lower, unchanged between. */
    public static boolean fillOutput(boolean wasOn, int value, int on, int off) {
        if (value >= on) return true;
        if (value <= off) return false;
        return wasOn;
    }

    /** Proximity strength: 15 right at the part, at least 1 anywhere inside range, 0 out of range. */
    public static int strength(double d, int range) {
        if (d >= range) return 0;
        return Math.max(1, (int) Math.round(15 * (1 - d / range)));
    }
}
