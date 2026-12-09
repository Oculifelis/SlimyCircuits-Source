package com.slimycircuits.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CoreTest {
    @Test
    void faceRoundTrip() {
        Face f = new Face();
        f.kind = Face.PART;
        f.arms = 0b101010;
        f.power = 11;
        f.facing = 3;
        f.delay = 4;
        f.mode = 1;
        f.locked = true;
        f.part = Part.TIMER.ordinal();
        f.setting = 6;
        f.pending = 5;
        f.due = 0x1234_5678_9ABCL;
        f.start = -3L;
        f.count = 9;
        f.aux = 3;
        int[] a = f.save();
        assertEquals(Face.LEN, a.length);
        Face g = Face.load(a, 0);
        assertArrayEquals(a, g.save());
        assertEquals(f.due, g.due);
        assertEquals(f.start, g.start);
        assertTrue(g.locked);
        assertEquals(9, g.count);
        assertEquals(3, g.aux);
    }

    @Test
    void badBlockDataIsClamped() {
        int[] a = new int[Face.LEN];
        a[0] = Face.PART;
        a[7] = 99;
        assertEquals(Face.NONE, Face.load(a, 0).kind);
        a[7] = Part.TIMER.ordinal();
        a[2] = 40;
        a[3] = 40;
        a[4] = 0;
        a[8] = -5;
        a[9] = 99;
        Face g = Face.load(a, 0);
        assertEquals(Face.PART, g.kind);
        assertEquals(15, g.power);
        assertEquals(4, g.facing);
        assertEquals(1, g.delay);
        assertEquals(0, g.setting);
        assertEquals(-1, g.pending);
        a[0] = 7;
        assertEquals(Face.NONE, Face.load(a, 0).kind);
    }

    @Test
    void partsAreConsistent() {
        assertEquals(33, Part.ALL.length);
        assertEquals(7, Part.TIMER.settingCount());
        assertEquals(15, Part.COUNTER.settingCount());
        for (Part p : Part.ALL) {
            assertTrue(p.id.length() > 0);
            assertEquals(p.hasSetting(), p.settingCount() > 1);
        }
    }
}
