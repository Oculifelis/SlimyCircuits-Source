package com.slimycircuits.core;

/**
 * Mix Block state: three inputs (left, back, right as seen facing the front) mixed into three outputs (top, front,
 * bottom). Each crosspoint holds a weight in percent; an output is the weighted sum of the inputs, kept to 0-15.
 * Weights start as a straight patch: left to top, back to front, right to bottom.
 */
public final class MixMatrix {
    public static final int SIZE = 3;

    /** Weight in percent from input {@code i} to output {@code o}, at {@code o * SIZE + i}. */
    public final int[] weight = new int[SIZE * SIZE];
    public final int[] out = new int[SIZE];

    public MixMatrix() {
        for (int k = 0; k < SIZE; k++) weight[k * SIZE + k] = 100;
    }

    public int get(int output, int input) {
        return weight[output * SIZE + input];
    }

    public void set(int output, int input, int percent) {
        weight[output * SIZE + input] = Math.max(-100, Math.min(100, percent));
    }

    /** One update. Returns a bit per output whose level changed. */
    public int update(int[] in) {
        int changed = 0;
        for (int o = 0; o < SIZE; o++) {
            int sum = 0;
            for (int i = 0; i < SIZE; i++) sum += get(o, i) * Math.max(0, Math.min(15, in[i]));
            int v = Math.max(0, Math.min(15, Math.round(sum / 100f)));
            if (out[o] != v) {
                out[o] = v;
                changed |= 1 << o;
            }
        }
        return changed;
    }

    public int level(int output) {
        return output < 0 || output >= SIZE ? 0 : out[output];
    }

    public int[] save() {
        int[] a = new int[SIZE * SIZE + SIZE];
        System.arraycopy(weight, 0, a, 0, weight.length);
        System.arraycopy(out, 0, a, weight.length, SIZE);
        return a;
    }

    public void load(int[] a) {
        if (a == null || a.length < SIZE * SIZE) return;
        for (int k = 0; k < SIZE * SIZE; k++) weight[k] = Math.max(-100, Math.min(100, a[k]));
        for (int o = 0; o < SIZE; o++) out[o] = a.length > SIZE * SIZE + o ? Math.max(0, Math.min(15, a[SIZE * SIZE + o])) : 0;
    }
}
