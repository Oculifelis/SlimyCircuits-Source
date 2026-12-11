package com.slimycircuits.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class NlcTest {
    @Test
    void oozeStaysInRange() {
        int[] seconds = {20, 180, 1200, 2};
        double[] damping = {Living.OOZE_A_DEFAULT, Living.oozeA(0), Living.oozeA(15), Living.oozeA(7)};
        for (int sec : seconds) {
            for (double a : damping) {
                double[] v = new double[3];
                Living.oozeSeed(v, sec);
                int lo = 15, hi = 0;
                // a long run: the fast setting loops every 2 s, so this is well over a thousand loops
                for (int tick = 0; tick < 60_000; tick++) {
                    Living.oozeStep(v, a, Living.oozeDt(sec));
                    for (int lv : new int[] {Living.oozeLevelX(v[0]), Living.oozeLevelYZ(v[1]), Living.oozeLevelYZ(v[2])}) {
                        assertTrue(lv >= 0 && lv <= 15, "level " + lv);
                    }
                    lo = Math.min(lo, Living.oozeLevelX(v[0]));
                    hi = Math.max(hi, Living.oozeLevelX(v[0]));
                    assertTrue(Math.abs(v[0]) < 10 && Math.abs(v[1]) < 10 && Math.abs(v[2]) < 10);
                }
                if (sec == 2) assertTrue(hi - lo >= 8, "fast ooze swings widely, got " + lo + ".." + hi + " at a=" + a);
            }
        }
        assertEquals(5, Part.SLOW_OOZE.settingCount());
    }

    @Test
    void oozeRecoversFromBadState() {
        double[] v = {Double.NaN, 50, -50};
        Living.oozeStep(v, Living.OOZE_A_DEFAULT, 0.1);
        assertTrue(Double.isFinite(v[0]) && Math.abs(v[1]) < 10);
    }

    @Test
    void gapGel() {
        assertArrayEquals(new int[] {5, 0}, Living.gap(12, 7));
        assertArrayEquals(new int[] {0, 7}, Living.gap(3, 10));
        assertArrayEquals(new int[] {0, 0}, Living.gap(9, 9));
        assertArrayEquals(new int[] {15, 0}, Living.gap(15, 0));
        for (int a = 0; a <= 15; a++) {
            for (int b = 0; b <= 15; b++) {
                int[] g = Living.gap(a, b);
                assertEquals(a - b, g[0] - g[1]);
                assertTrue(g[0] == 0 || g[1] == 0);
            }
        }
    }

    @Test
    void shiftRegister() {
        int reg = 0;
        for (boolean bit : new boolean[] {true, false, true, true}) reg = Living.shift(reg, bit, false, false);
        assertEquals(0b1011, reg);
        for (int i = 0; i < 4; i++) reg = Living.shift(reg, false, false, false);
        assertEquals(0b10110000, reg);
        assertEquals(0b1011, Living.shiftLevel(reg));
        // lock loops the pattern: eight steps bring it back whatever the data input says
        int locked = reg;
        for (int i = 0; i < 8; i++) locked = Living.shift(locked, true, false, true);
        assertEquals(reg, locked);
        // mutate never sticks at zero and stays in eight bits
        int m = 0;
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int i = 0; i < 300; i++) {
            m = Living.shift(m, false, true, false);
            assertTrue(m >= 0 && m <= 255);
            seen.add(m);
        }
        assertTrue(seen.size() > 16, "mutate wanders, saw " + seen.size());
    }

    @Test
    void lichenStep() {
        // a single live cell in Rule 90 spreads to its four neighbours and dies
        boolean[][] g = new boolean[5][5];
        g[2][2] = true;
        boolean[][] n = Living.stepGrid(g, false);
        assertFalse(n[2][2]);
        assertTrue(n[1][2] && n[3][2] && n[2][1] && n[2][3]);
        assertFalse(n[1][1]);
        // Rule 150 keeps the centre too
        boolean[][] k = Living.stepGrid(g, true);
        assertTrue(k[2][2] && k[1][2]);
        // a one-row strip runs the classic Rule 90 triangle
        boolean[][] row = new boolean[1][9];
        row[0][4] = true;
        row = Living.stepGrid(row, false);
        assertArrayEquals(new boolean[] {false, false, false, true, false, true, false, false, false}, row[0]);
        row = Living.stepGrid(row, false);
        assertArrayEquals(new boolean[] {false, false, true, false, false, false, true, false, false}, row[0]);
        assertTrue(Living.lichen(false, 1, false) && !Living.lichen(false, 2, false) && Living.lichen(true, 2, true));
    }

    @Test
    void fadeSparkVein() {
        assertEquals(12, Living.fade(3, 12, 20), 1e-9);
        double v = 15;
        int ticks = 0;
        while (v > 0 && ticks < 10_000) {
            v = Living.fade(v, 0, 4 * 20 / 3.0);
            ticks++;
        }
        assertTrue(ticks > 40 && ticks < 200, "4 s fade took " + ticks + " ticks");
        double c = 0;
        int fired = -1;
        for (int i = 0; i < 100 && fired < 0; i++) {
            c = Living.spark(c, 10, 0, 5, 60);
            if (c >= 60) fired = i;
        }
        assertTrue(fired > 4 && fired < 20);
        assertTrue(Living.spark(0, 0, 15, 5, 60) < 0);
        double g = 0.3;
        for (int i = 0; i < 600; i++) g = Living.vein(g, 15, 0, 30, 30);
        assertEquals(1.0, g, 1e-9);
        for (int i = 0; i < 300; i++) g = Living.vein(g, 0, 15, 30, 30);
        assertEquals(0.5, g, 1e-6);
        assertEquals(8, Living.veinLevel(15, 0.5));
    }

    @Test
    void holdSwitch() {
        HoldSwitch h = new HoldSwitch();
        h.update(9, false);
        assertEquals(9, h.level(0));
        h.update(9, true);
        assertEquals(1, h.active);
        h.update(4, true);
        assertEquals(9, h.level(0));
        assertEquals(4, h.level(1));
        h.update(4, false);
        h.update(0, true);
        assertEquals(2, h.active);
        HoldSwitch copy = new HoldSwitch();
        copy.load(h.save());
        assertArrayEquals(h.save(), copy.save());
    }

    // Direction ordinals, kept as plain numbers: these checks run without the game on the class path.
    private static final int DOWN = 0, UP = 1, NORTH = 2, EAST = 5;

    private static int out(Face f, int dir) {
        return f.outs >> (dir * 4) & 15;
    }

    @Test
    void sideOutputsSaveBeside() {
        Face[] faces = new Face[6];
        Face f = new Face();
        f.kind = Face.PART;
        f.part = Part.TRIPLE_OOZE.ordinal();
        f.outs = 11 << (NORTH * 4) | 3 << (EAST * 4);
        f.setD(0, -1.25);
        f.setL(2, 0x1234_5678_9ABCL);
        faces[2] = f;
        int[] extra = Face.packExtra(faces);
        Face[] back = new Face[6];
        back[2] = Face.load(f.save(), 0);
        Face.unpackExtra(back, extra);
        assertEquals(11, out(back[2], NORTH));
        assertEquals(3, out(back[2], EAST));
        assertEquals(0, out(back[2], UP));
        assertEquals(-1.25, back[2].getD(0));
        assertEquals(0x1234_5678_9ABCL, back[2].getL(2));
        assertArrayEquals(f.extra, back[2].extra);
    }

    @Test
    void oldSaveWithoutSideData() {
        // A world saved before the side array existed: six sixteen-int records and nothing else.
        int[] old = new int[6 * Face.LEN];
        int o = DOWN * Face.LEN;
        old[o] = Face.PART;
        old[o + 2] = 15;
        old[o + 3] = NORTH;
        old[o + 4] = 1;
        old[o + 7] = Part.TIMER.ordinal();
        old[o + 8] = 3;
        o = UP * Face.LEN;
        old[o] = Face.PASTE;
        old[o + 1] = 0b111100;
        old[o + 2] = 7;
        old[o + 4] = 1;
        Face[] faces = new Face[6];
        for (int i = 0; i < 6; i++) {
            Face f = Face.load(old, i * Face.LEN);
            faces[i] = f.kind == Face.NONE ? null : f;
        }
        Face.unpackExtra(faces, null);
        Face.unpackExtra(faces, new int[0]);
        Face timer = faces[DOWN];
        assertEquals(Part.TIMER, timer.partType());
        assertEquals(15, timer.power);
        assertEquals(3, timer.setting);
        assertEquals(7, faces[UP].power);
        for (int i = 0; i < old.length; i += Face.LEN) {
            Face f = faces[i / Face.LEN];
            if (f != null) assertArrayEquals(java.util.Arrays.copyOfRange(old, i, i + Face.LEN), f.save());
        }
        assertEquals(0, timer.outs);
        for (int v : timer.extra) assertEquals(0, v);
        // A cut-short side array fills what it has and leaves the rest alone.
        Face.unpackExtra(faces, new int[] {9, 1});
        assertEquals(1, timer.outs);
        assertEquals(0, faces[UP].outs);
    }

    @Test
    void beatMixerXorsDivisions() {
        int[] w = {1, 2, 4, 8};
        assertEquals(0, Living.beatMix(5, 5, w));
        assertEquals(15, Living.beatMix(0, 15, w));
        assertEquals(6, Living.beatMix(1, 7, w));
        assertEquals(15, Living.beatMix(0, 15, new int[] {8, 8, 8, 8}));
    }

    @Test
    void beatFollowerLocksOntoSteadyBeat() {
        double phase = 0, period = 20;
        for (int beat = 0; beat < 30; beat++) {
            double[] r = Living.follow(phase, period, 40, 35, 50, 400);
            phase = r[0];
            period = r[1];
        }
        assertEquals(40, period, 0.5);
        double[] r = Living.follow(5, 40, 1000, 35, 50, 400);
        assertEquals(40, r[1], 1e-9, "a gap longer than the limit leaves the period alone");
        assertEquals(1, Living.followerBits(0, 40, false) & 1);
        assertEquals(0, Living.followerBits(25, 40, false) & 1);
    }

    @Test
    void boingRingsAroundTheMiddleAndDies() {
        double amp = 1, phase = 0;
        int[] seen = new int[8];
        for (int t = 0; t < 8; t++) {
            seen[t] = Living.boingLevel(amp, phase);
            amp *= 0.8;
            phase += 180;
        }
        assertEquals(15, seen[0]);
        assertTrue(seen[1] < 4 && seen[2] > 10 && seen[3] < seen[5] && seen[4] > seen[6], java.util.Arrays.toString(seen));
        assertEquals(0, Living.boingLevel(0.01, 0));
        assertEquals(0.5f, Living.boingPitch(0, 50, 200), 1e-6);
        assertEquals(2.0f, Living.boingPitch(15, 50, 200), 1e-6);
    }

    @Test
    void switchableGateBandsAndOps() {
        assertEquals(0, Living.gateBand(0, 8));
        assertEquals(7, Living.gateBand(15, 8));
        assertEquals(1, Living.gateBand(2, 8));
        assertTrue(Living.gateOp(0, 3, 9) && !Living.gateOp(0, 0, 9));
        assertTrue(Living.gateOp(5, 0, 0) && !Living.gateOp(2, 4, 4));
        assertTrue(Living.gateOp(6, 9, 3) && !Living.gateOp(6, 3, 9));
        assertTrue(Living.gateOp(7, 6, 6) && !Living.gateOp(7, 6, 7));
        assertEquals(6, Living.gateOpIndex("a_greater"));
        assertEquals(-1, Living.gateOpIndex("maybe"));
    }

    @Test
    void mixMatrixWeighsAndSaves() {
        MixMatrix m = new MixMatrix();
        assertEquals(0b111, m.update(new int[] {15, 8, 3}));
        assertArrayEquals(new int[] {15, 8, 3}, m.out);
        m.set(1, 0, 50);
        m.set(2, 2, -100);
        m.update(new int[] {10, 8, 3});
        assertEquals(10, m.level(0));
        assertEquals(13, m.level(1));
        assertEquals(0, m.level(2));
        MixMatrix copy = new MixMatrix();
        copy.load(m.save());
        assertArrayEquals(m.weight, copy.weight);
        assertArrayEquals(m.out, copy.out);
    }

    @Test
    void wavePartsHaveSettingsWhereExpected() {
        assertTrue(Part.BOING_GEL.hasSetting() && Part.BOING_GEL.analog());
        assertTrue(Part.BEAT_FOLLOWER.multiOut() && !Part.BEAT_FOLLOWER.analog());
        assertTrue(Part.BEAT_MIXER.analog() && !Part.SWITCHABLE_GATE.analog());
    }

    @Test
    void hostPartsPickTexturesByMode() {
        assertEquals("encoder", Part.ENCODER.art(0));
        assertEquals("encoder_clocked", Part.ENCODER.art(1));
        assertEquals("encoder_glide", Part.ENCODER.art(2));
        assertEquals("analog_math_cut", Part.ANALOG_MATH.art(2));
        assertEquals("echo_blob_distort", Part.ECHO_BLOB.art(2));
        assertEquals("split_gel_invert", Part.SPLIT_GEL.art(1));
        assertEquals("light_sensor_vactrol", Part.LIGHT_SENSOR.art(1));
        assertEquals("and", Part.AND.art(0));
        assertTrue(Part.SPLIT_GEL.multiOut());
        for (Part p : new Part[] {Part.ENCODER, Part.ANALOG_MATH, Part.ECHO_BLOB, Part.SPLIT_GEL, Part.LIGHT_SENSOR}) {
            assertTrue(p.analog() && p.hasSetting());
        }
    }

    @Test
    void encoderAddsBitsAndGlides() {
        assertEquals(0, Living.encode(0, 0, 0));
        assertEquals(1, Living.encode(15, 0, 0));
        assertEquals(2, Living.encode(0, 3, 0));
        assertEquals(4, Living.encode(0, 0, 1));
        assertEquals(7, Living.encode(1, 1, 1));
        assertEquals(1, Living.glide(0, 7));
        assertEquals(6, Living.glide(7, 0));
        assertEquals(5, Living.glide(5, 5));
    }

    @Test
    void analogMathModes() {
        assertEquals(12, Living.analogMath(0, 0, 9, 3, 8));
        assertEquals(15, Living.analogMath(0, 0, 9, 9, 8));
        assertEquals(6, Living.analogMath(0, 1, 9, 3, 8));
        assertEquals(0, Living.analogMath(0, 1, 3, 9, 8));
        assertEquals(15, Living.analogMath(0, 2, 15, 15, 8));
        assertEquals(8, Living.analogMath(0, 2, 15, 8, 8));
        assertEquals(9, Living.analogMath(0, 3, 9, 3, 8));
        assertEquals(3, Living.analogMath(0, 4, 9, 3, 8));
        assertEquals(6, Living.analogMath(1, 0, 9, 0, 8));
        assertEquals(15, Living.analogMath(1, 0, 0, 0, 8));
        assertEquals(9, Living.analogMath(2, 0, 9, 7, 8));
        assertEquals(0, Living.analogMath(2, 0, 9, 8, 8));
    }

    @Test
    void echoBufferDelaysAndRings() {
        int[] buf = new int[8];
        Living.echoPut(buf, 5, 11);
        Living.echoPut(buf, 63, 15);
        Living.echoPut(buf, 64, 3);
        assertEquals(11, Living.echoGet(buf, 5));
        assertEquals(15, Living.echoGet(buf, -1));
        assertEquals(3, Living.echoGet(buf, 0));
        assertEquals(10, Living.echoDelay(10, 2, 0));
        assertEquals(40, Living.echoDelay(10, 2, 15));
        assertEquals(63, Living.echoDelay(60, 5, 15));
        assertEquals(1, Living.echoDelay(0, 0, 0));
        // Plain echo stores only the input.
        assertEquals(0, Living.echoWrite(0, 0, 15, 60, 150, 12));
        // Feedback fades: 15, 9, 5, 3, 1, 0.
        int v = 15;
        int[] fade = {9, 5, 3, 1, 0};
        for (int want : fade) assertEquals(want, v = Living.echoWrite(1, 0, v, 60, 150, 12));
        // Distort boosts and folds back above the clip, so it keeps going.
        assertEquals(12, Living.echoWrite(2, 0, 8, 60, 150, 12));
        assertEquals(6, Living.echoWrite(2, 0, 12, 60, 150, 12));
        assertEquals(15, Living.echoWrite(2, 15, 2, 60, 150, 12));
    }

    @Test
    void splitAndVactrol() {
        assertEquals(8, Living.split(15, 50, false));
        assertEquals(5, Living.split(10, 50, false));
        assertEquals(0, Living.split(0, 50, false));
        assertEquals(8, Living.split(0, 50, true));
        assertEquals(0, Living.split(15, 50, true));
        assertEquals(15, Living.split(15, 100, false));
        assertEquals(0.5, Living.vactrol(0, 15, 2, 20), 1e-9);
        assertEquals(14.95, Living.vactrol(15, 0, 2, 20), 1e-9);
        assertEquals(4, Living.vactrol(3.9, 4, 1, 20), 1e-9);
        assertEquals(7, Living.vactrol(7, 7, 2, 20), 1e-9);
    }
}
