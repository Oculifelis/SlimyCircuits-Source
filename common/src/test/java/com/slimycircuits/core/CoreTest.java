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
        assertEquals(68, Part.ALL.length);
        assertEquals(7, Part.TIMER.settingCount());
        assertEquals(15, Part.COUNTER.settingCount());
        for (Part p : Part.ALL) {
            assertTrue(p.id.length() > 0);
            assertEquals(p.hasSetting(), p.settingCount() > 1);
        }
    }

    @Test
    void decoderUndoesEncoder() {
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) for (int c = 0; c < 2; c++) {
            int d = Living.decode(Living.encode(a * 15, b * 15, c * 15), 0);
            assertEquals(a | b << 1 | c << 2, d);
        }
        assertEquals(1, Living.decode(3, 1));
        assertEquals(2, Living.decode(8, 1));
        assertEquals(4, Living.decode(13, 1));
        assertEquals(0, Living.decode(0, 1));
    }

    @Test
    void padButtonsFindTheirSockets() {
        for (int b = 0; b < 9; b++) assertEquals(b, Living.padButton(Living.PAD_X[b % 3] / 16.0, Living.PAD_Y[b / 3] / 16.0));
        assertEquals(-1, Living.padButton(0.5, 0.05));
        assertEquals(0, Living.jarStage(0));
        assertEquals(3, Living.jarStage(15));
    }

    @Test
    void sequencerWalksClockwise() {
        assertEquals(0, Living.loopSide(100, 100, 10));
        assertEquals(1, Living.loopSide(110, 100, 10));
        assertEquals(3, Living.loopSide(139, 100, 10));
        assertEquals(0, Living.loopSide(140, 100, 10));
    }

    @Test
    void sculkStrengthLikeVanilla() {
        assertEquals(15, Sculk.strength(0, 8));
        assertEquals(1, Sculk.strength(8, 8));
        assertTrue(Sculk.strength(2, 8) > Sculk.strength(6, 8));
    }

    @Test
    void beatSpreadsAndRepeats() {
        long pos = 123456789L;
        int hits = 0;
        for (long now = 0; now < 40; now++) if (Beat.dueKey(now, pos, 2, 10)) hits++;
        assertEquals(4, hits);
        assertTrue(Beat.dueKey(7, pos, 2, 1));
        boolean differs = false;
        for (int side = 1; side < 6; side++) differs |= Beat.offset(pos, side) % 10 != Beat.offset(pos, 0) % 10;
        assertTrue(differs, "sides should not all fire on the same tick");
    }

    @Test
    void calendarReadings() {
        assertEquals(0, Sensors.calendar(0, 0, 0));
        assertEquals(4, Sensors.calendar(0, 6000, 0));
        assertEquals(15, Sensors.calendar(0, 23999, 0));
        assertEquals(0, Sensors.calendar(0, 24000, 0));
        assertEquals(3, Sensors.calendar(1, 3 * 24000 + 100, 0));
        assertEquals(1, Sensors.calendar(1, 17 * 24000L, 0));
        assertEquals(15, Sensors.calendar(2, 0, 0));
        assertEquals(0, Sensors.calendar(2, 0, 4));
        assertEquals(8, Sensors.calendar(2, 0, 6));
        assertEquals(1, Sensors.calendar(3, 0, 0));
        assertEquals(8, Sensors.calendar(3, 0, 7));
    }

    @Test
    void fillSensorHolds() {
        assertTrue(Sensors.fillOutput(false, 12, 12, 4));
        assertTrue(Sensors.fillOutput(true, 8, 12, 4));
        assertFalse(Sensors.fillOutput(false, 8, 12, 4));
        assertFalse(Sensors.fillOutput(true, 4, 12, 4));
        int s = Sensors.fillStep(15, 9, false);
        assertEquals(1, s >> 4);
        assertEquals(0, s & 15, "off drops under the new on level");
        s = Sensors.fillStep(12, 11, true);
        assertEquals(12, s >> 4);
        assertEquals(0, s & 15, "off wraps back to zero");
        // Default levels come from timings (12 on, 4 off); a set level packs on << 4 | off.
        Face f = new Face();
        f.kind = Face.PART;
        f.part = Part.FILL_SENSOR.ordinal();
        assertEquals(12, Sensors.fillOn(f.setting, 12));
        assertEquals(4, Sensors.fillOff(f.setting, 12, 4));
        f.setting = 6 << 4 | 2;
        assertEquals(6, Sensors.fillOn(f.setting, 12));
        assertEquals(2, Sensors.fillOff(f.setting, 12, 4));
        assertEquals(5, Sensors.fillOff(6 << 4 | 9, 12, 4), "off stays under on");
        Face back = Face.load(f.save(), 0);
        assertEquals(f.setting, back.setting, "the packed levels survive a save");
    }
}
