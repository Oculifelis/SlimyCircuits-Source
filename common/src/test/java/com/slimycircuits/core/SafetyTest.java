package com.slimycircuits.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Saved data that must hold up against edited worlds. */
class SafetyTest {
    @Test
    void packSettingsKeepRoomForLongerLists() {
        int[] a = new int[Face.LEN];
        a[0] = Face.PART;
        a[7] = Part.SLOW_OOZE.ordinal();
        a[8] = 40;
        assertEquals(40, Face.load(a, 0).setting);
        a[8] = 500;
        assertEquals(Face.PACK_SETTING_MAX, Face.load(a, 0).setting);
        a[7] = Part.TIMER.ordinal();
        assertEquals(Face.PACK_SETTING_MAX, Face.load(a, 0).setting);
        a[7] = Part.COUNTER.ordinal();
        a[8] = 40;
        assertEquals(Part.COUNTER.settingCount() - 1, Face.load(a, 0).setting);
        a[7] = Part.AND.ordinal();
        assertEquals(0, Face.load(a, 0).setting);
    }

    @Test
    void longPackSettingsSurviveSaving() {
        Face face = new Face();
        face.kind = Face.PART;
        for (Part part : new Part[]{Part.GRAPH_PANEL, Part.JELLY_JAR, Part.STATE_CELL, Part.SEQUENCER}) {
            face.part = part.ordinal();
            face.setting = 86;
            assertEquals(86, Face.load(face.save(), 0).setting);
        }
        for (int index = 0; index < 87; index++) {
            for (boolean clocked : new boolean[]{false, true}) {
                int setting = Living.sequencerSetting(index, clocked);
                assertEquals(index, Living.sequencerIndex(setting, 87));
                assertEquals(clocked, Living.sequencerClocked(setting));
                if (index < 5) assertEquals(index + (clocked ? 5 : 0), setting);
            }
        }
    }

    @Test
    void hugeStrideNeverWrapsRound() {
        Face[] faces = new Face[6];
        for (int i = 0; i < 6; i++) {
            faces[i] = new Face();
            faces[i].kind = Face.PART;
            faces[i].part = Part.FADE_GEL.ordinal();
        }
        int[] a = new int[40];
        a[0] = Integer.MAX_VALUE;
        assertDoesNotThrow(() -> Face.unpackExtra(faces, a));
        a[0] = 1 << 30;
        assertDoesNotThrow(() -> Face.unpackExtra(faces, a));
    }

    @Test
    void brokenDoublesResetToZero() {
        Face f = new Face();
        f.kind = Face.PART;
        f.part = Part.RIPPLE_SKIN.ordinal();
        f.setD(0, Double.NaN);
        f.setD(2, Double.POSITIVE_INFINITY);
        Face[] faces = {f, null, null, null, null, null};
        int[] packed = Face.packExtra(faces);
        Face g = new Face();
        g.kind = Face.PART;
        g.part = Part.RIPPLE_SKIN.ordinal();
        Face.unpackExtra(new Face[] {g, null, null, null, null, null}, packed);
        assertEquals(0.0, g.getD(0));
        assertEquals(0.0, g.getD(2));
    }

    @Test
    void coverNamesAreChecked() {
        assertEquals("minecraft:oak_slab", Face.cleanCover("minecraft:oak_slab"));
        assertEquals("oak_slab", Face.cleanCover("oak_slab"));
        assertNull(Face.cleanCover("Not A Block!"));
        assertNull(Face.cleanCover("minecraft:oak slab"));
        assertNull(Face.cleanCover(""));
        assertNull(Face.cleanCover(null));
    }
}
