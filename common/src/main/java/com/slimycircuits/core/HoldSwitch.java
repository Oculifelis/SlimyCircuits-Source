package com.slimycircuits.core;

/**
 * Hold Switch state: one input signal, one step clock and four outputs. The active output follows the input live;
 * the others keep the last level they had. Each rising clock edge moves to the next output.
 */
public final class HoldSwitch {
    public static final int OUTPUTS = 4;

    public int active;
    public final int[] held = new int[OUTPUTS];
    public boolean clockWas;

    /** One update. Returns true when any output or the active index changed. */
    public boolean update(int input, boolean clock) {
        boolean changed = false;
        if (clock && !clockWas) {
            active = (active + 1) % OUTPUTS;
            changed = true;
        }
        if (clock != clockWas) {
            clockWas = clock;
            changed = true;
        }
        int v = Math.max(0, Math.min(15, input));
        if (held[active] != v) {
            held[active] = v;
            changed = true;
        }
        return changed;
    }

    public int level(int output) {
        return output < 0 || output >= OUTPUTS ? 0 : held[output];
    }

    public int[] save() {
        return new int[] {active, clockWas ? 1 : 0, held[0], held[1], held[2], held[3]};
    }

    public void load(int[] a) {
        if (a == null || a.length < 2 + OUTPUTS) return;
        active = Math.floorMod(a[0], OUTPUTS);
        clockWas = a[1] != 0;
        for (int i = 0; i < OUTPUTS; i++) held[i] = Math.max(0, Math.min(15, a[2 + i]));
    }
}
