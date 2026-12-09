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
}
