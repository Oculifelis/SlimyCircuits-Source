package com.slimycircuits.core;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The settings groups: all on by default, every part in one, and a switched-off part dropped from saved circuits. */
class GroupTest {
    @AfterEach
    void allOn() {
        for (Group g : Group.ALL) g.set(true);
    }

    @Test
    void everyGroupStartsOn() {
        assertTrue(FundLink.DEF_GROUP);
        assertTrue(FundLink.DEF_AUTO_CONNECT);
        for (Group g : Group.ALL) assertTrue(g.on(), g.key + " should start on");
        for (Part p : Part.ALL) assertTrue(Group.enabled(p), p.id + " should start on");
    }

    @Test
    void familiesMatchTheGuide() {
        Map<Group, Integer> n = new EnumMap<>(Group.class);
        for (Part p : Part.ALL) n.merge(Group.of(p), 1, Integer::sum);
        assertEquals(24, n.get(Group.LOGIC_PARTS));
        assertEquals(13, n.get(Group.LIVING_PARTS));
        assertEquals(11, n.get(Group.ANALOG_PARTS));
        assertEquals(3, n.get(Group.WAVE_PARTS));
        assertEquals(8, n.get(Group.SENSOR_PARTS));
        assertEquals(6, n.get(Group.TIMING_PARTS));
        assertNull(n.get(Group.FULL_BLOCKS), "full blocks are not surface parts");
    }

    @Test
    void switchedOffPartIsDroppedOnLoad() {
        Face f = new Face();
        f.kind = Face.PART;
        f.part = Part.SLOW_OOZE.ordinal();
        int[] saved = f.save();
        assertEquals(Face.PART, Face.load(saved, 0).kind);
        Group.LIVING_PARTS.set(false);
        assertEquals(Face.NONE, Face.load(saved, 0).kind, "a part whose family is off should not load");
        assertFalse(Group.enabled(Part.SLOW_OOZE.ordinal()));
        assertTrue(Group.enabled(Part.AND.ordinal()), "other families stay on");
        assertFalse(Group.enabled(-1));
        assertFalse(Group.enabled(Part.ALL.length));
    }

    @Test
    void everySwitchHasAName() throws Exception {
        String lang = Files.readString(Path.of("common/src/main/resources/assets/slimycircuits/lang/en_us.json"));
        for (Group g : Group.ALL) {
            assertTrue(lang.contains("\"config.slimycircuits.settings." + g.key + ".name\""), g.key + " has no name");
            assertTrue(lang.contains("\"config.slimycircuits.settings." + g.key + "\""), g.key + " has no description");
        }
        assertTrue(lang.contains("\"config.slimycircuits.settings.auto_connect.name\""));
    }
}
