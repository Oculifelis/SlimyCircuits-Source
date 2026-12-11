package com.slimycircuits.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class WildTest {
    @Test
    void rateCountsSwingsAndForgets() {
        double acc = 0;
        acc = Living.rate(acc, 15, 20);
        assertEquals(1, Living.rateLevel(acc));
        for (int i = 0; i < 10; i++) acc = Living.rate(acc, i % 2 == 0 ? -15 : 15, 20);
        assertTrue(Living.rateLevel(acc) >= 8, "ten fast swings read high, got " + acc);
        for (int i = 0; i < 400; i++) acc = Living.rate(acc, 0, 20);
        assertEquals(0, Living.rateLevel(acc));
        assertEquals(1.0, Living.rate(Double.NaN, 15, 20), 1e-9);
        assertEquals(15, Living.rateLevel(99));
    }

    @Test
    void dripSpeedsUpWithLevel() {
        assertEquals(80, Living.dripPeriod(0, 80, 4), 1e-9);
        assertEquals(4, Living.dripPeriod(15, 80, 4), 1e-9);
        double last = 1e9;
        for (int l = 0; l <= 15; l++) {
            double p = Living.dripPeriod(l, 80, 4);
            assertTrue(p < last);
            last = p;
        }
        assertEquals(0, Living.dripRamp(0));
        assertEquals(15, Living.dripRamp(0.999));
        assertEquals(8, Living.dripRamp(0.5));
    }

    @Test
    void bouncesShrinkAndEndWithPulse() {
        // 4 bounces: strengths fall, gaps shrink, then one end pulse
        int[] strengths = new int[4];
        long[] starts = new long[4];
        int seen = 0;
        int prev = 0;
        long endAt = -1;
        for (long e = 0; e < 200; e++) {
            int[] o = Living.bounceAt(e, 4, 72, 16, false);
            if (o[0] > 0 && prev == 0) {
                strengths[seen] = o[0];
                starts[seen++] = e;
            }
            prev = o[0];
            if (o[1] == 15 && endAt < 0) endAt = e;
            if (o[2] == 0) {
                assertTrue(endAt > 0);
                break;
            }
        }
        assertEquals(4, seen);
        assertEquals(15, strengths[0]);
        for (int k = 1; k < 4; k++) assertTrue(strengths[k] < strengths[k - 1]);
        assertTrue(starts[2] - starts[1] < starts[1] - starts[0]);
        assertTrue(endAt > starts[3]);
        // reverse: weak first, strong last
        assertTrue(Living.bounceStrength(0, 4, 72, true) < Living.bounceStrength(3, 4, 72, true));
        assertEquals(15, Living.bounceStrength(3, 4, 72, true));
        assertEquals(Living.BOUNCE_MIN_GAP, Living.bounceGap(20, 50, 16));
    }

    /**
     * Runs two fireflies as the game does (a flash is seen one tick later) and returns the tick of the last flash that
     * had no partner within a tick, ignoring the final two cycles; 0 when they were in step from the start.
     */
    static int fireflyLastLoneFlash(double a, double b, int period, int coupling, int ticks) {
        long lastA = -100, lastB = -100;
        java.util.List<Integer> fa = new java.util.ArrayList<>(), fb = new java.util.ArrayList<>();
        for (int t = 0; t < ticks; t++) {
            boolean seeA = lastA == t - 1, seeB = lastB == t - 1;
            a += 1.0 / period;
            b += 1.0 / period;
            if (seeB) a = Living.fireflyNudge(a, coupling);
            if (seeA) b = Living.fireflyNudge(b, coupling);
            if (a >= 1) { a = 0; lastA = t; fa.add(t); }
            if (b >= 1) { b = 0; lastB = t; fb.add(t); }
        }
        int last = 0;
        for (int t : fa) {
            if (t > ticks - 2 * period) break;
            boolean paired = false;
            for (int u : fb) paired |= Math.abs(u - t) <= 1;
            if (!paired) last = t;
        }
        return last;
    }

    @Test
    void firefliesHalfACycleApartStillSync() {
        // this pair settled half a cycle apart under a nudge that only ever pushed forward
        int at = fireflyLastLoneFlash(0.9956, 0.4703, 80, 15, 4000);
        assertTrue(at < 1000, "last lone flash at " + at);
        java.util.Random r = new java.util.Random(1);
        for (int i = 0; i < 300; i++) {
            int s = fireflyLastLoneFlash(r.nextDouble(), r.nextDouble(), 80, 15, 4000);
            assertTrue(s < 1200, "pair " + i + " last lone flash at " + s);
        }
        assertEquals(0, Living.fireflyNudge(0.01, 100));
        assertTrue(Living.fireflyNudge(0.2, 15) < 0.2 && Living.fireflyNudge(0.8, 15) > 0.8);
    }

    @Test
    void firefliesPullIntoStep() {
        // Two fireflies with different start phases. A flash is seen one tick later, and a nudge past full flashes at
        // once, as in the game. They should end up flashing within one tick of each other.
        double a = 0.1, b = 0.6, step = 1.0 / 80;
        long lastA = -100, lastB = -100;
        int close = 0;
        for (int t = 0; t < 4000; t++) {
            boolean seeA = lastA == t - 1, seeB = lastB == t - 1;
            a += step;
            b += step;
            if (seeB) a = Living.fireflyNudge(a, 15);
            if (seeA) b = Living.fireflyNudge(b, 15);
            if (a >= 1) { a = 0; lastA = t; }
            if (b >= 1) { b = 0; lastB = t; }
            if (t > 3000 && (lastA == t || lastB == t) && Math.abs(lastA - lastB) <= 1) close++;
        }
        // about 12 flash pairs fit in the last 1000 ticks; nearly all must land within a tick of each other
        assertTrue(close >= 11, "fireflies sync, close flashes " + close);
        double s = Living.fireflySeed(12345);
        assertTrue(s >= 0 && s < 1);
        assertNotEquals(Living.fireflySeed(1), Living.fireflySeed(2));
    }

    @Test
    void gloopCyclesAndStaysPositive() {
        double[] v = {Living.GLOOP_PREY0, Living.GLOOP_PRED0};
        double dt = Living.gloopDt(20);
        int preyLo = 15, preyHi = 0, predLo = 15, predHi = 0;
        for (int t = 0; t < 20 * 20 * 3; t++) {
            Living.gloopStep(v, dt);
            assertTrue(v[0] > 0 && v[1] > 0 && Double.isFinite(v[0]) && Double.isFinite(v[1]));
            int x = Living.gloopLevel(v[0], Living.GLOOP_PREY_FULL), y = Living.gloopLevel(v[1], Living.GLOOP_PRED_FULL);
            preyLo = Math.min(preyLo, x);
            preyHi = Math.max(preyHi, x);
            predLo = Math.min(predLo, y);
            predHi = Math.max(predHi, y);
        }
        assertTrue(preyHi - preyLo >= 6, "prey swings " + preyLo + ".." + preyHi);
        assertTrue(predHi - predLo >= 6, "predators swing " + predLo + ".." + predHi);
        // the model's conserved quantity stays put, so loops neither die out nor blow up
        assertEquals(gloopInvariant(Living.GLOOP_PREY0, Living.GLOOP_PRED0), gloopInvariant(v[0], v[1]), 0.01);
    }

    private static double gloopInvariant(double x, double y) {
        return Living.GLOOP_D * x - Living.GLOOP_G * Math.log(x) + Living.GLOOP_B * y - Living.GLOOP_A * Math.log(y);
    }

    @Test
    void benjoRegisterAndPeriods() {
        assertEquals(7, Living.rungler(0xE0));
        assertEquals(0, Living.rungler(0x1F));
        assertTrue(Living.benjoPeriod(6, 7, 100, 1) > 6);
        assertTrue(Living.benjoPeriod(6, 0, 100, 1) < 6);
        assertTrue(Living.benjoPeriod(6, 7, 100, -1) < 6);
        assertEquals(6, Living.benjoPeriod(6, 7, 0, 1), 1e-9);
        assertTrue(Living.benjoPeriod(2, 0, 100, 1) >= 2);
        // lock keeps the register cycling with period 8
        int reg = 0b10110010, r = reg;
        for (int i = 0; i < 8; i++) r = Living.benjoShift(r, false, 3);
        assertEquals(reg, r & 0xFF);
        // loop mode feeds A in: different A gives a different register
        assertNotEquals(Living.benjoShift(reg, true, 0) & 0xFF, Living.benjoShift(reg, false, 0) & 0xFF);
    }

    @Test
    void snapPicksNearestTiesUp() {
        int[] major = {0, 2, 4, 5, 7, 9, 11, 12, 14};
        assertEquals(0, Living.snap(0, major));
        assertEquals(4, Living.snap(3, major));
        assertEquals(14, Living.snap(15, major));
        assertEquals(7, Living.snap(6, major));
        assertArrayEquals(new int[] {0, 5, 10, 15}, Living.crushSet(4));
        assertArrayEquals(new int[] {0, 15}, Living.crushSet(2));
        assertEquals(15, Living.snap(9, Living.crushSet(2)));
        assertEquals(7, Living.snap(7, new int[0]));
    }

    @Test
    void segmentShapes() {
        assertEquals(0, Living.segmentLevel(0, 0, 15, 0, 20));
        assertEquals(8, Living.segmentLevel(0, 0, 15, 10, 20));
        assertEquals(15, Living.segmentLevel(0, 0, 15, 20, 20));
        assertEquals(5, Living.segmentLevel(0, 15, 5, 99, 20));
        assertEquals(9, Living.segmentLevel(1, 9, 0, 10, 20));
        assertEquals(10, Living.segmentLevel(2, 0, 10, 0, 20));
    }

    @Test
    void rippleSpreadsAndDies() {
        // a line of 9 tiles, poke the middle
        double[] u = new double[9], prev = new double[9];
        u[4] = 1;
        boolean reachedEdge = false;
        for (int step = 0; step < 400; step++) {
            double[] next = new double[9];
            for (int i = 0; i < 9; i++) {
                double sum = 0;
                int n = 0;
                if (i > 0) { sum += u[i - 1]; n++; }
                if (i < 8) { sum += u[i + 1]; n++; }
                next[i] = Living.ripple(u[i], prev[i], sum, n, 50, 96);
                assertTrue(Math.abs(next[i]) <= 1);
            }
            prev = u;
            u = next;
            if (Living.rippleLevel(u[0]) > 0) reachedEdge = true;
        }
        assertTrue(reachedEdge);
        for (double x : u) assertEquals(0, Living.rippleLevel(x));
        assertEquals(0, Living.ripple(Double.NaN, 0, 0, 0, 50, 96));
    }

    @Test
    void galtonSpreadsLikeABellAndRepeats() {
        assertEquals(0, Living.galtonBin(2, 4));
        assertEquals(-2, Living.galtonBin(0, 4));
        assertEquals(2, Living.galtonBin(4, 4));
        assertEquals(-1, Living.galtonBin(0, 2));
        assertEquals(Living.galtonBin(0, 3), -Living.galtonBin(3, 3));
        assertNotEquals(0, Living.xorshift(0));
        GaltonBoard g = new GaltonBoard();
        g.seed = 7;
        int[] bins = new int[5];
        for (int i = 0; i < 4000; i++) bins[g.drop(4) + 2]++;
        // binomial(4, 1/2): 1/16, 4/16, 6/16, 4/16, 1/16
        assertTrue(bins[2] > bins[1] && bins[2] > bins[3], java.util.Arrays.toString(bins));
        assertTrue(bins[1] > bins[0] && bins[3] > bins[4], java.util.Arrays.toString(bins));
        assertEquals(1500, bins[2], 200);
        assertEquals(250, bins[0], 100);
        // same seed, same balls
        GaltonBoard a = new GaltonBoard(), b = new GaltonBoard();
        a.seed = b.seed = 99;
        for (int i = 0; i < 50; i++) assertEquals(a.drop(6), b.drop(6));
    }

    @Test
    void galtonPulsesOnRisingEdgeAndSaves() {
        GaltonBoard g = new GaltonBoard();
        assertFalse(g.tick(false, 0, 4, 4, 123));
        assertTrue(g.tick(true, 1, 4, 4, 123));
        int bin = g.bin;
        assertTrue(bin >= -2 && bin <= 2);
        assertEquals(15, g.level(bin));
        assertEquals(0, g.level(GaltonBoard.NO_BIN));
        assertFalse(g.tick(true, 2, 4, 4, 123));
        assertEquals(bin, g.bin);
        GaltonBoard copy = new GaltonBoard();
        copy.load(g.save());
        assertEquals(g.seed, copy.seed);
        assertEquals(g.until, copy.until);
        assertEquals(g.bin, copy.bin);
        assertTrue(g.tick(true, 5, 4, 4, 123));
        assertEquals(GaltonBoard.NO_BIN, g.bin);
        // holding the input high never drops a second ball
        for (int t = 6; t < 50; t++) g.tick(true, t, 4, 4, 123);
        assertEquals(GaltonBoard.NO_BIN, g.bin);
    }

    @Test
    void settingCountsMatchModes() {
        assertEquals(6, Part.BOUNCE_BLOB.settingCount());
        assertEquals(7, Part.SNAP_GEL.settingCount());
        assertEquals(9, Part.SEGMENT_DRIP.settingCount());
        assertEquals(4, Part.FIREFLY_GEL.settingCount());
        assertEquals(4, Part.BENJO_BLOB.settingCount());
        assertEquals(3, Part.RATE_GEL.settingCount());
        assertEquals("segment_drip_hold", Part.SEGMENT_DRIP.art(4));
        assertEquals("snap_gel_crush", Part.SNAP_GEL.art(5));
        assertEquals("bounce_blob_reverse", Part.BOUNCE_BLOB.art(3));
    }
}
