package com.slimycircuits.core;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/** Creative tab order, recipe yields and the Snap Gel slow-clock hold. */
class TuningTest {
    @Test
    void creativeOrderListsEveryPartOnce() {
        EnumSet<Part> seen = EnumSet.noneOf(Part.class);
        for (Part p : Part.CREATIVE_ORDER) assertTrue(seen.add(p), p + " is listed twice");
        assertEquals(EnumSet.allOf(Part.class), seen, "every part is in the creative tab");
    }

    @Test
    void cheapPartsCraftSeveral() throws Exception {
        Path base = Path.of("src/main/resources/data/slimycircuits");
        Path dir = Files.isDirectory(base.resolve("recipe")) ? base.resolve("recipe") : base.resolve("recipes");
        Pattern count = Pattern.compile("\"count\"\\s*:\\s*(\\d+)");
        for (var e : Map.of("lichen_tile", 4, "firefly_gel", 4, "axon_strip", 4, "ripple_skin", 8).entrySet()) {
            String s = Files.readString(dir.resolve(e.getKey() + ".json"));
            Matcher m = count.matcher(s.substring(s.indexOf("\"result\"")));
            assertTrue(m.find(), e.getKey() + " recipe has a count");
            assertEquals(e.getValue().intValue(), Integer.parseInt(m.group(1)), e.getKey() + " yield");
        }
    }

    @Test
    void snapHoldsUntilTheNextEdgeOnSlowClocks() {
        assertEquals(40, Living.snapHold(40, 0), "no clock gap yet keeps the free time");
        assertEquals(40, Living.snapHold(40, 10), "a fast clock keeps the free time");
        assertEquals(102, Living.snapHold(40, 100), "a slow clock holds past its next edge");
        assertEquals(40, Living.snapHold(40, Living.SNAP_MAX_GAP + 1), "a stopped clock lets go after the free time");
    }

    @Test
    void analogMathOpsCoverTheNames() {
        assertEquals(5, Living.ANALOG_OPS.length);
        assertEquals(15, Living.analogOp(0, 15, 0));
        assertEquals(5, Living.analogOp(1, 15, 10));
        assertEquals(8, Living.analogOp(2, 15, 8));
        assertEquals(10, Living.analogOp(3, 3, 10));
        assertEquals(3, Living.analogOp(4, 3, 10));
    }

    @Test
    void splitDialShares() {
        assertEquals(4, Living.split(15, 25, false));
        assertEquals(8, Living.split(15, 50, false));
        assertEquals(11, Living.split(15, 75, false));
        assertEquals(0, Living.split(15, 75, true));
    }
}
