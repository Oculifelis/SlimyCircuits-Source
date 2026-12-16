package com.slimycircuits.core;

/** Pure maths of the living parts, kept free of the world so it can be checked on its own. */
public final class Living {
    private Living() {}

    // Keep the original five loop settings (0..4) and five clocked settings (5..9).
    // Further groups of five speeds follow the same saved layout and texture order.
    public static boolean sequencerClocked(int setting) {
        return setting % 10 >= 5;
    }

    public static int sequencerIndex(int setting, int lengths) {
        return (setting / 10 * 5 + setting % 5) % lengths;
    }

    public static int sequencerSetting(int index, boolean clocked) {
        return index / 5 * 10 + index % 5 + (clocked ? 5 : 0);
    }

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

    // ---- Beat Mixer ----

    /**
     * Level from two four-bit beat counters. Bit i of a counter is its clock divided by 2^(i+1); each bit where the
     * two counters differ adds its weight.
     */
    public static int beatMix(int countA, int countB, int[] weights) {
        int x = (countA ^ countB) & 15, sum = 0;
        for (int i = 0; i < 4; i++) if ((x >> i & 1) != 0) sum += weights[Math.min(i, weights.length - 1)];
        return Math.max(0, Math.min(15, sum));
    }

    // ---- Beat Follower: a lagging phase-locked loop ----

    /**
     * Phase and period after a beat arrives {@code interval} ticks after the one before. The period moves part of the
     * way toward the interval and the phase part of the way back toward the start of a cycle, so the loop lags behind
     * and overshoots when the beat jumps.
     */
    public static double[] follow(double phase, double period, long interval, int lockPercent, int phasePercent, int maxTicks) {
        if (interval > 0 && interval <= maxTicks) period += (interval - period) * lockPercent / 100.0;
        period = Math.max(2, Math.min(maxTicks, period));
        if (!Double.isFinite(phase)) phase = 0;
        double err = phase > period / 2 ? phase - period : phase;
        phase -= err * phasePercent / 100.0;
        phase = ((phase % period) + period) % period;
        return new double[] {phase, period};
    }

    /** Outputs as bits: 1 the beat, 2 double time, 4 half time. {@code odd} is true on every second cycle. */
    public static int followerBits(double phase, double period, boolean odd) {
        int bits = 0;
        if (phase < period / 2) bits |= 1;
        if (phase % (period / 2) < period / 4) bits |= 2;
        if (!odd) bits |= 4;
        return bits;
    }

    // ---- Boing Gel: a struck, damped ring around the middle level ----

    /** Below this the ring has died out and the output rests at 0. */
    public static final double BOING_QUIET = 1 / 15.0;

    public static int boingLevel(double amp, double phaseDegrees) {
        if (!(amp >= BOING_QUIET)) return 0;
        double v = 7.5 + 7.5 * Math.min(1, amp) * Math.cos(Math.toRadians(phaseDegrees));
        return Math.max(0, Math.min(15, (int) Math.round(v)));
    }

    /** Pitch of the strike sound: a weak strike sounds low, a full one high. */
    public static float boingPitch(int strength, int lowPercent, int highPercent) {
        int s = Math.max(0, Math.min(15, strength));
        return (lowPercent + (highPercent - lowPercent) * s / 15f) / 100f;
    }

    // ---- Switchable Gate ----

    /** Operation names a pack may list, in their built-in order. */
    public static final String[] GATE_OPS = {"and", "or", "xor", "nand", "nor", "xnor", "a_greater", "a_equal"};

    public static int gateOpIndex(String name) {
        for (int i = 0; i < GATE_OPS.length; i++) if (GATE_OPS[i].equals(name)) return i;
        return -1;
    }

    /** Which of {@code count} operations a selector strength picks: the 0-15 range split into equal bands. */
    public static int gateBand(int selector, int count) {
        int s = Math.max(0, Math.min(15, selector));
        return Math.min(count - 1, s * count / 16);
    }

    /** One operation on strengths A and B. The logic operations count any signal as on; the two comparisons use the levels. */
    public static boolean gateOp(int op, int a, int b) {
        boolean x = a > 0, y = b > 0;
        return switch (op) {
            case 0 -> x && y;
            case 1 -> x || y;
            case 2 -> x ^ y;
            case 3 -> !(x && y);
            case 4 -> !(x || y);
            case 5 -> x == y;
            case 6 -> a > b;
            default -> a == b;
        };
    }

    // ---- Host parts: Encoder, Analog Math Part, Echo Blob, Split Gel, Light Sensor Part ----

    /** Three on/off inputs as a 0-7 level: left counts 1, back 2, right 4. */
    public static int encode(int left, int back, int right) {
        return (left > 0 ? 1 : 0) | (back > 0 ? 2 : 0) | (right > 0 ? 4 : 0);
    }

    /**
     * Decoder outputs for a back level: bit 1 left, bit 2 front, bit 4 right. Bits mode is the exact reverse of
     * {@link #encode}; bands mode lights left for 1-5, front for 6-10 and right for 11-15.
     */
    public static int decode(int level, int mode) {
        if (mode == 1) return level <= 0 ? 0 : level <= 5 ? 1 : level <= 10 ? 2 : 4;
        return level & 7;
    }

    /** Sequencer side for a loop step: 0 front, 1 right, 2 back, 3 left (clockwise). */
    public static int loopSide(long now, long start, int step) {
        return (int) Math.floorMod(Math.floorDiv(now - start, (long) Math.max(1, step)), 4L);
    }

    /** Jelly Jar picture for a fill level: 0 empty, 1 low, 2 half, 3 full. */
    public static int jarStage(int level) {
        return level <= 0 ? 0 : level <= 5 ? 1 : level <= 10 ? 2 : 3;
    }

    /** Combination Pad socket centres across and down the face, in sixteenths. */
    public static final int[] PAD_X = {4, 8, 12}, PAD_Y = {5, 9, 13};

    /** Combination Pad button under a spot on the face (0-1 across, 0-1 down from the front), or -1 for none. */
    public static int padButton(double x, double y) {
        if (x < 1.5 / 16 || x > 14.5 / 16 || y < 3.0 / 16 || y > 15.0 / 16) return -1;
        int col = x < 6.0 / 16 ? 0 : x < 10.0 / 16 ? 1 : 2;
        int row = y < 7.0 / 16 ? 0 : y < 11.0 / 16 ? 1 : 2;
        return row * 3 + col;
    }

    /** One glide step: move a level one step toward the target. */
    public static int glide(int current, int target) {
        return current < target ? current + 1 : current > target ? current - 1 : current;
    }

    /** Operation names the Analog Math Part may use, by pack name. */
    public static final String[] ANALOG_OPS = {"add", "subtract", "multiply", "max", "min"};

    public static int analogOpIndex(String name) {
        for (int i = 0; i < ANALOG_OPS.length; i++) if (ANALOG_OPS[i].equals(name)) return i;
        return -1;
    }

    /** One operation on strengths A and B, kept within 0-15. Multiply treats 15 as one whole. */
    public static int analogOp(int op, int a, int b) {
        int v = switch (op) {
            case 0 -> a + b;
            case 1 -> a - b;
            case 2 -> (a * b + 7) / 15;
            case 3 -> Math.max(a, b);
            default -> Math.min(a, b);
        };
        return Math.max(0, Math.min(15, v));
    }

    /** Analog Math Part output by mode: 0 the operation, 1 fifteen minus the operation, 2 A cut to 0 while B is at or above {@code cut}. */
    public static int analogMath(int mode, int op, int a, int b, int cut) {
        return switch (mode) {
            case 1 -> 15 - analogOp(op, a, b);
            case 2 -> b >= cut ? 0 : Math.max(0, Math.min(15, a));
            default -> analogOp(op, a, b);
        };
    }

    /** Slots in the Echo Blob's rolling buffer, so the longest delay is one less. */
    public static final int ECHO_SLOTS = 64;

    /** Delay in ticks: the pack base plus {@code stretch} ticks per level at the side input, within 1..63. */
    public static int echoDelay(int base, int stretch, int side) {
        return Math.max(1, Math.min(ECHO_SLOTS - 1, base + stretch * Math.max(0, Math.min(15, side))));
    }

    /** Level stored in the rolling buffer, eight 4-bit levels packed in each int. */
    public static int echoGet(int[] buf, int slot) {
        int i = Math.floorMod(slot, ECHO_SLOTS);
        return buf[i >> 3] >>> ((i & 7) * 4) & 15;
    }

    public static void echoPut(int[] buf, int slot, int v) {
        int i = Math.floorMod(slot, ECHO_SLOTS), sh = (i & 7) * 4;
        buf[i >> 3] = (buf[i >> 3] & ~(15 << sh)) | (Math.max(0, Math.min(15, v)) << sh);
    }

    /**
     * Level written into the buffer this tick. Mode 0 stores the input only, so it comes back once. Mode 1 adds the echo
     * back at {@code feedbackPercent}, rounded down, so repeats fade out. Mode 2 boosts the echo by {@code gainPercent} and
     * folds anything above {@code clip} back down, so the loop rings on in a rough, changing pattern.
     */
    public static int echoWrite(int mode, int in, int delayed, int feedbackPercent, int gainPercent, int clip) {
        int back = switch (mode) {
            case 1 -> delayed * feedbackPercent / 100;
            case 2 -> {
                int v = (delayed * gainPercent + 50) / 100;
                yield v <= clip ? v : Math.max(0, 2 * clip - v);
            }
            default -> 0;
        };
        return Math.max(0, Math.min(15, Math.max(in, back)));
    }

    /** Split Gel output: the input, or fifteen minus it when inverted, scaled by {@code percent} and rounded. */
    public static int split(int in, int percent, boolean invert) {
        int v = Math.max(0, Math.min(15, in));
        if (invert) v = 15 - v;
        return (v * percent + 50) / 100;
    }

    /** Vactrol smoothing: rise one level per {@code riseTicks}, sink one level per {@code fallTicks}. */
    public static double vactrol(double v, int target, int riseTicks, int fallTicks) {
        if (target > v) return Math.min(target, v + 1.0 / Math.max(1, riseTicks));
        if (target < v) return Math.max(target, v - 1.0 / Math.max(1, fallTicks));
        return v;
    }

    // ---- Wild parts ----

    /** Rate Gel: leaky count of how far the input moved, one unit per full swing, forgetting over {@code window} ticks. */
    public static double rate(double acc, int delta, int window) {
        double a = Double.isFinite(acc) ? acc : 0;
        return a * (1 - 1.0 / Math.max(1, window)) + Math.abs(delta) / 15.0;
    }

    public static int rateLevel(double acc) {
        return (int) Math.max(0, Math.min(15, Math.round(acc)));
    }

    /** Drip Oscillator period in ticks: {@code slow} at level 0, {@code fast} at 15, the same ratio for every step between. */
    public static double dripPeriod(int level, int slow, int fast) {
        int l = Math.max(0, Math.min(15, level));
        return slow * Math.pow((double) fast / slow, l / 15.0);
    }

    /** Drip ramp level 0-15 for a phase in [0, 1). */
    public static int dripRamp(double phase) {
        return Math.max(0, Math.min(15, (int) Math.floor(phase * 16)));
    }

    /** Ticks a Bounce Blob pulse lasts. */
    public static final int BOUNCE_PULSE = 2;
    public static final int BOUNCE_MIN_GAP = 4;

    /** Gap after bounce {@code k}: the first gap shrunk by the bounce ratio each time, never under four ticks. */
    public static int bounceGap(int k, int percent, int firstGap) {
        return Math.max(BOUNCE_MIN_GAP, (int) Math.round(firstGap * Math.pow(percent / 100.0, k)));
    }

    /** Strength of bounce {@code k} of {@code count}; reverse plays the strengths backwards so the strong hit comes last. */
    public static int bounceStrength(int k, int count, int percent, boolean reverse) {
        int i = reverse ? count - 1 - k : k;
        return Math.max(1, Math.min(15, (int) Math.round(15 * Math.pow(percent / 100.0, i))));
    }

    /**
     * Bounce Blob outputs {@code elapsed} ticks after a trigger: {front level, end pulse 0 or 15, 1 while still running}.
     * Gaps always shrink; reverse only turns the strengths around.
     */
    public static int[] bounceAt(long elapsed, int count, int percent, int firstGap, boolean reverse) {
        long t = 0;
        for (int k = 0; k < count; k++) {
            if (elapsed >= t && elapsed < t + BOUNCE_PULSE) return new int[] {bounceStrength(k, count, percent, reverse), 0, 1};
            if (k < count - 1) t += bounceGap(k, percent, firstGap);
        }
        long end = t + BOUNCE_PULSE;
        if (elapsed < end) return new int[] {0, 0, 1};
        if (elapsed < end + BOUNCE_PULSE) return new int[] {0, 15, 1};
        return new int[] {0, 0, 0};
    }

    /**
     * Firefly Gel nudge when a neighbour flashes. Past half way the phase jumps ahead by {@code couplingPercent} of
     * itself; before half way it falls back by the same share, toward the flash just seen. Pushing both ways keeps two
     * fireflies from settling half a cycle apart.
     */
    public static double fireflyNudge(double phase, int couplingPercent) {
        double k = phase * couplingPercent / 100.0;
        return Math.max(0, phase >= 0.5 ? phase + k : phase - k);
    }

    /** Start phase in [0, 1) from a position hash, so a fresh patch starts out of step. */
    public static double fireflySeed(int hash) {
        int h = hash * 0x9E3779B1;
        h ^= h >>> 15;
        return (h & 0xFFFF) / 65536.0;
    }

    /** Gloop Hunt model constants (prey birth, predation, predator growth, predator death). */
    public static final double GLOOP_A = 2 / 3.0, GLOOP_B = 4 / 3.0, GLOOP_D = 1, GLOOP_G = 1;
    /** Model time of one loop at the starting size. */
    public static final double GLOOP_LOOP = 7.85;
    public static final double GLOOP_PREY0 = 2, GLOOP_PRED0 = 0.5, GLOOP_FLOOR = 0.01;
    /** Populations shown as level 15. */
    public static final double GLOOP_PREY_FULL = 3, GLOOP_PRED_FULL = 1.5;

    public static double gloopDt(int cycleSeconds) {
        return GLOOP_LOOP / (Math.max(1, cycleSeconds) * 20.0);
    }

    /** One Lotka-Volterra step (fourth-order Runge-Kutta) of {prey, predator}. */
    public static void gloopStep(double[] v, double dt) {
        double x = v[0], y = v[1];
        double[] k1 = gloopRate(x, y);
        double[] k2 = gloopRate(x + dt / 2 * k1[0], y + dt / 2 * k1[1]);
        double[] k3 = gloopRate(x + dt / 2 * k2[0], y + dt / 2 * k2[1]);
        double[] k4 = gloopRate(x + dt * k3[0], y + dt * k3[1]);
        v[0] = Math.max(GLOOP_FLOOR, x + dt / 6 * (k1[0] + 2 * k2[0] + 2 * k3[0] + k4[0]));
        v[1] = Math.max(GLOOP_FLOOR, y + dt / 6 * (k1[1] + 2 * k2[1] + 2 * k3[1] + k4[1]));
    }

    private static double[] gloopRate(double x, double y) {
        return new double[] {GLOOP_A * x - GLOOP_B * x * y, GLOOP_D * x * y - GLOOP_G * y};
    }

    public static int gloopLevel(double v, double full) {
        return (int) Math.max(0, Math.min(15, Math.round(15 * v / full)));
    }

    /** Benjo Blob rungler value 0-7: the top three bits of the register. */
    public static int rungler(int reg) {
        return reg >> 5 & 7;
    }

    /** Benjo oscillator period: the rungler pushes A slower and B faster (sign +1) or the other way (sign -1). */
    public static double benjoPeriod(int baseTicks, int rungler, int modPercent, int sign) {
        double u = (rungler - 3.5) / 3.5 * modPercent / 100.0;
        return Math.max(2, baseTicks * Math.pow(2, sign * u));
    }

    /** Benjo register step for tap setting 0 loop, 1 plain, 2 mutate, 3 lock; {@code a} is oscillator A's level. */
    public static int benjoShift(int reg, boolean a, int tap) {
        boolean top = (reg >> 7 & 1) != 0;
        return switch (tap) {
            case 0 -> shift(reg, a ^ top, false, false);
            case 2 -> shift(reg, a, true, false);
            case 3 -> shift(reg, a, false, true);
            default -> shift(reg, a, false, false);
        };
    }

    /** Snap Gel: the allowed level nearest the input; a tie goes up. */
    public static int snap(int in, int[] set) {
        int v = Math.max(0, Math.min(15, in)), best = -1;
        for (int l : set) {
            if (best < 0 || Math.abs(l - v) < Math.abs(best - v) || (Math.abs(l - v) == Math.abs(best - v) && l > best)) best = l;
        }
        return best < 0 ? v : best;
    }

    /** Longest gap between two clock edges that still counts as a clock for the Snap Gel hold. */
    public static final long SNAP_MAX_GAP = 600;

    /** Ticks a Snap Gel holds after a clock edge: the pack free time, or the last clock gap plus two ticks when that is longer. */
    public static long snapHold(int freeTicks, long lastGap) {
        return lastGap > 0 && lastGap <= SNAP_MAX_GAP ? Math.max(freeTicks, lastGap + 2) : freeTicks;
    }

    /** Crush set: {@code n} levels spread evenly from 0 to 15. */
    public static int[] crushSet(int n) {
        int k = Math.max(2, Math.min(16, n));
        int[] set = new int[k];
        for (int i = 0; i < k; i++) set[i] = (int) Math.round(i * 15.0 / (k - 1));
        return set;
    }

    /** Segment Drip level {@code t} ticks into a segment of {@code dur}: kind 0 ramp, 1 hold, 2 step. */
    public static int segmentLevel(int kind, int from, int target, long t, int dur) {
        return switch (kind) {
            case 0 -> (int) Math.round(from + (target - from) * Math.min(1.0, (double) t / Math.max(1, dur)));
            case 1 -> from;
            default -> target;
        };
    }

    /** Ripple Skin height after one step: wave pull from the neighbour sum, then damping. */
    public static double ripple(double u, double prev, double neighbourSum, int neighbours, int speedPercent, int dampPercent) {
        double lap = neighbourSum - neighbours * u;
        double next = (2 * u - prev + speedPercent / 100.0 * lap) * dampPercent / 100.0;
        if (!Double.isFinite(next)) return 0;
        return Math.max(-1, Math.min(1, next));
    }

    public static int rippleLevel(double u) {
        return (int) Math.max(0, Math.min(15, Math.round(Math.abs(u) * 15)));
    }

    /** Galton Gel random walk: the output bin -2..2 for {@code rights} right turns over {@code rows} peg rows. */
    public static int galtonBin(int rights, int rows) {
        double d = (2.0 * rights - rows) / 2.0;
        return (int) Math.max(-2, Math.min(2, Math.signum(d) * Math.round(Math.abs(d))));
    }

    /** One xorshift step; never returns zero for a non-zero state. */
    public static int xorshift(int x) {
        if (x == 0) x = 0x2545F491;
        x ^= x << 13;
        x ^= x >>> 17;
        x ^= x << 5;
        return x;
    }
}
