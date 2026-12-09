package com.slimycircuits.core;

/** Pure maths of the living parts, kept free of the world so it can be checked on its own. */
public final class Living {
    private Living() {}

    // ---- Slow Ooze: Sprott's jerk system x' = y, y' = z, z' = -a z - y + |x| - 1 ----

    /** Damping in the dark (calm, near-periodic) and in full light (wild). */
    public static final double OOZE_A_CALM = 0.75, OOZE_A_WILD = 0.57, OOZE_A_DEFAULT = 0.6;
    /** Model time of one loop of the attractor, used to turn seconds per loop into a step size. */
    public static final double OOZE_LOOP = 6.4;
    private static final double MAX_SUB = 0.05;
    /** How far a sneak-use pushes the orbit along x. */
    public static final double OOZE_NUDGE = 0.3;

    public static double oozeA(int light) {
        int l = Math.max(0, Math.min(15, light));
        return OOZE_A_CALM + (OOZE_A_WILD - OOZE_A_CALM) * l / 15.0;
    }

    /** Model time advanced per game tick for a loop of {@code seconds}. */
    public static double oozeDt(int seconds) {
        return OOZE_LOOP / (Math.max(1, seconds) * 20.0);
    }

    /** Start point of a new ooze; {@code salt} spreads neighbours apart. */
    public static void oozeSeed(double[] v, int salt) {
        v[0] = (Math.floorMod(salt, 997) / 997.0 - 0.5) * 0.4;
        v[1] = -0.8;
        v[2] = 0;
    }

    /** Advance the state by dt with RK4 substeps. Restarts from the seed if the orbit ever leaves the attractor. */
    public static void oozeStep(double[] v, double a, double dt) {
        int n = Math.max(1, (int) Math.ceil(dt / MAX_SUB));
        double h = dt / n;
        for (int i = 0; i < n; i++) rk4(v, a, h);
        if (!Double.isFinite(v[0]) || !Double.isFinite(v[1]) || !Double.isFinite(v[2])
                || Math.abs(v[0]) > 10 || Math.abs(v[1]) > 10 || Math.abs(v[2]) > 10) oozeSeed(v, 0);
    }

    private static void rk4(double[] v, double a, double h) {
        double x = v[0], y = v[1], z = v[2];
        double k1x = y, k1y = z, k1z = jerk(x, y, z, a);
        double x2 = x + h / 2 * k1x, y2 = y + h / 2 * k1y, z2 = z + h / 2 * k1z;
        double k2x = y2, k2y = z2, k2z = jerk(x2, y2, z2, a);
        double x3 = x + h / 2 * k2x, y3 = y + h / 2 * k2y, z3 = z + h / 2 * k2z;
        double k3x = y3, k3y = z3, k3z = jerk(x3, y3, z3, a);
        double x4 = x + h * k3x, y4 = y + h * k3y, z4 = z + h * k3z;
        double k4x = y4, k4y = z4, k4z = jerk(x4, y4, z4, a);
        v[0] = x + h / 6 * (k1x + 2 * k2x + 2 * k3x + k4x);
        v[1] = y + h / 6 * (k1y + 2 * k2y + 2 * k3y + k4y);
        v[2] = z + h / 6 * (k1z + 2 * k2z + 2 * k3z + k4z);
    }

    private static double jerk(double x, double y, double z, double a) {
        return -a * z - y + Math.abs(x) - 1;
    }

    public static int oozeLevelX(double x) { return level((x + 2.6) / 4.3); }

    public static int oozeLevelYZ(double v) { return level((v + 1.6) / 3.8); }

    private static int level(double t) {
        if (!Double.isFinite(t)) return 0;
        return (int) Math.round(Math.max(0, Math.min(1, t)) * 15);
    }

    // ---- Gap Gel ----

    /** Outputs {max(A-B,0), max(B-A,0)}. */
    public static int[] gap(int a, int b) {
        return new int[] {Math.max(a - b, 0), Math.max(b - a, 0)};
    }

    // ---- Fade Gel ----

    /** Rises to the input at once, sinks toward it with time constant tauTicks. */
    public static double fade(double v, int in, double tauTicks) {
        if (in >= v) return in;
        double n = in + (v - in) * Math.exp(-1.0 / Math.max(1e-6, tauTicks));
        return n - in < 0.5 ? in : n;
    }

    // ---- Spark Blob ----

    /** One tick of a leaky charge: leak then add excitation minus inhibition. Never sinks below minus the threshold. */
    public static double spark(double charge, int excite, int inhibit, int leakPercent, int threshold) {
        double v = charge * (1 - leakPercent / 100.0) + excite - inhibit;
        return Math.max(-threshold, v);
    }

    // ---- Bit Strip: eight-bit shift register ----

    /**
     * One clock step. Lock loops the top bit back in unchanged; otherwise the data bit enters, or in mutate mode
     * the data bit mixed with taps 7, 5, 4 and 3 (an empty register is seeded so it can never stick at zero).
     */
    public static int shift(int reg, boolean data, boolean mutate, boolean lock) {
        reg &= 255;
        int top = reg >> 7 & 1;
        int in;
        if (lock) in = top;
        else if (mutate) {
            in = (data ? 1 : 0) ^ top ^ (reg >> 5 & 1) ^ (reg >> 4 & 1) ^ (reg >> 3 & 1);
            if (reg == 0 && in == 0) in = 1;
        } else in = data ? 1 : 0;
        return (reg << 1 | in) & 255;
    }

    public static int shiftLevel(int reg) {
        return reg >> 4 & 15;
    }

    // ---- Lichen Tile ----

    /** Next state of one cell: Rule 90 is the parity of its four neighbours, Rule 150 adds the cell itself. */
    public static boolean lichen(boolean self, int liveNeighbours, boolean rule150) {
        return ((liveNeighbours & 1) != 0) ^ (rule150 && self);
    }

    /** One synchronous step of a whole grid with dead edges, for checks and previews. */
    public static boolean[][] stepGrid(boolean[][] g, boolean rule150) {
        int h = g.length, w = h == 0 ? 0 : g[0].length;
        boolean[][] n = new boolean[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int live = 0;
                if (y > 0 && g[y - 1][x]) live++;
                if (y < h - 1 && g[y + 1][x]) live++;
                if (x > 0 && g[y][x - 1]) live++;
                if (x < w - 1 && g[y][x + 1]) live++;
                n[y][x] = lichen(g[y][x], live, rule150);
            }
        }
        return n;
    }

    // ---- Memory Vein ----

    /** New gain after one tick of forward signal {@code fwd} and backward signal {@code back}. */
    public static double vein(double gain, int fwd, int back, int growSeconds, int shrinkSeconds) {
        double g = gain + fwd / 15.0 / (Math.max(1, growSeconds) * 20.0) - back / 15.0 / (Math.max(1, shrinkSeconds) * 20.0);
        return Math.max(0, Math.min(1, g));
    }

    public static int veinLevel(int in, double gain) {
        return Math.max(0, Math.min(15, (int) Math.round(in * gain)));
    }
}
