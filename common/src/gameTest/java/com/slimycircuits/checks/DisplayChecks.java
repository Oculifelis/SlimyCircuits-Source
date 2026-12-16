package com.slimycircuits.checks;

import static com.slimycircuits.checks.NlcChecks.BACK;
import static com.slimycircuits.checks.NlcChecks.FRONT;
import static com.slimycircuits.checks.NlcChecks.LEFT;
import static com.slimycircuits.checks.NlcChecks.RIGHT;
import static com.slimycircuits.checks.NlcChecks.bit;
import static com.slimycircuits.checks.NlcChecks.centre;
import static com.slimycircuits.checks.NlcChecks.face;
import static com.slimycircuits.checks.NlcChecks.part;
import static com.slimycircuits.checks.NlcChecks.power;
import static com.slimycircuits.checks.NlcChecks.sent;
import static com.slimycircuits.checks.NlcChecks.steps;

import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.CircuitTimings;
import com.slimycircuits.core.Circuits;
import com.slimycircuits.core.Face;
import com.slimycircuits.core.Interact;
import com.slimycircuits.core.Mesh;
import com.slimycircuits.core.Part;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;

/** Checks of the display parts and paste variants: what they show, the light they give and what they leave alone. */
public final class DisplayChecks {
    private DisplayChecks() {}

    static int light(GameTestHelper h, BlockPos pos) {
        return h.getLevel().getBlockState(pos).getValue(CircuitBE.LIGHT);
    }

    static boolean drawn(BlockPos pos, GameTestHelper h, String sprite) {
        return Mesh.build(Circuits.at(h.getLevel(), pos).faces).stream().anyMatch(q -> q.sprite.endsWith(sprite));
    }

    static boolean silent(GameTestHelper h, BlockPos pos) {
        for (Direction d : new Direction[] {FRONT, BACK, LEFT, RIGHT, Direction.DOWN}) if (sent(h, pos, d) != 0) return false;
        return true;
    }

    public static void numberDisplay(GameTestHelper h) {
        BlockPos c = centre(h);
        Face f = part(h, c, Part.NUMBER_DISPLAY, FRONT);
        steps(h, 4,
                () -> power(h, c.relative(BACK), true),
                () -> {
                    h.assertTrue(f.count == 15, "the display reads 15 from the back, got " + f.count);
                    h.assertTrue(silent(h, c), "the display gives no signal of its own");
                    h.assertTrue(drawn(c, h, "number_display_dec_15"), "the display draws 15 in numbers");
                    f.setting = 1;
                    h.assertTrue(drawn(c, h, "number_display_hex_15"), "the hex setting draws F");
                    f.setting = 2;
                    h.assertTrue(drawn(c, h, "number_display_bar_15"), "the bar setting draws a full bar");
                    f.setting = 0;
                    power(h, c.relative(BACK), false);
                },
                () -> {
                    h.assertTrue(f.count == 0, "the display falls to 0 with no input");
                    power(h, c.relative(LEFT), true);
                },
                () -> {
                    h.assertTrue(f.count == 15, "the display reads a side input too");
                    power(h, c.relative(LEFT), false);
                    power(h, c.relative(FRONT), true);
                },
                () -> h.assertTrue(f.count == 0, "the display ignores its front"));
    }

    public static void tinyLamp(GameTestHelper h) {
        BlockPos c = centre(h);
        Face f = part(h, c, Part.TINY_LAMP, FRONT);
        int want = CircuitTimings.of(h.getLevel()).lampLight;
        int gap = CircuitTimings.of(h.getLevel()).lightChangeTicks;
        h.runAfterDelay(2, () -> power(h, c.relative(RIGHT), true));
        h.runAfterDelay(6, () -> {
            h.assertTrue(f.count == 15, "the lamp lights from a side");
            h.assertTrue(light(h, c) == want, "the lit lamp gives block light " + want + ", got " + light(h, c));
            h.assertTrue(silent(h, c), "the lamp gives no signal of its own");
            h.assertTrue(drawn(c, h, "tiny_lamp_on"), "the lit lamp draws its lit nub");
            power(h, c.relative(RIGHT), false);
            power(h, c.relative(RIGHT), true);
            power(h, c.relative(RIGHT), false);
        });
        h.runAfterDelay(8, () -> h.assertTrue(light(h, c) == want, "the light holds until the debounce ends"));
        h.runAfterDelay(8 + gap + 2, () -> {
            h.assertTrue(f.count == 0, "the lamp goes dark with no input");
            h.assertTrue(light(h, c) == 0, "the block light goes out after the debounce, got " + light(h, c));
            h.assertTrue(drawn(c, h, "tiny_lamp_off"), "the dark lamp draws its dark nub");
            h.succeed();
        });
    }

    public static void glowPaste(GameTestHelper h) {
        BlockPos c = centre(h);
        Face f = face(h, c, Face.PASTE, 0, FRONT, bit(BACK) | bit(FRONT));
        f.aux = Face.GLOW;
        Circuits.at(h.getLevel(), c).sync();
        int want = CircuitTimings.of(h.getLevel()).glowPasteLight;
        int gap = CircuitTimings.of(h.getLevel()).lightChangeTicks;
        h.runAfterDelay(2, () -> {
            h.assertTrue(light(h, c) == 0, "unpowered glow paste gives no light");
            h.assertTrue(drawn(c, h, "glow_paste_flecks_off_arm"), "unpowered glow paste draws dark flecks");
            power(h, c.relative(BACK), true);
        });
        h.runAfterDelay(6, () -> {
            h.assertTrue(f.power > 0 && sent(h, c, FRONT) > 0, "glow paste carries a signal like plain paste");
            h.assertTrue(light(h, c) == want, "powered glow paste gives block light " + want + ", got " + light(h, c));
            h.assertTrue(drawn(c, h, "glow_paste_flecks_arm"), "powered glow paste draws lit flecks");
            power(h, c.relative(BACK), false);
        });
        h.runAfterDelay(8 + gap, () -> {
            h.assertTrue(f.power == 0 && light(h, c) == 0, "glow paste goes dark with its signal");
            h.assertTrue(Interact.DROP.apply(f).getItem().toString().contains("glow_paste"), "broken glow paste drops glow paste");
            h.succeed();
        });
    }

    public static void ghostPaste(GameTestHelper h) {
        BlockPos c = centre(h);
        Face f = face(h, c, Face.PASTE, 0, FRONT, bit(BACK) | bit(FRONT));
        f.aux = Face.GHOST;
        CircuitBE be = Circuits.at(h.getLevel(), c);
        be.sync();
        boolean before = Mesh.reveal();
        steps(h, 4,
                () -> power(h, c.relative(BACK), true),
                () -> {
                    h.assertTrue(f.power > 0 && sent(h, c, FRONT) > 0, "ghost paste carries a signal like plain paste");
                    h.assertTrue(Interact.shape(be, false).isEmpty(), "hidden ghost paste has no outline");
                    h.assertTrue(!Interact.shape(be, true).isEmpty(), "revealed ghost paste has its outline");
                    h.assertTrue(light(h, c) == 0, "ghost paste gives no light");
                    Mesh.setReveal(false);
                    h.assertTrue(Mesh.build(be.faces).isEmpty(), "hidden ghost paste draws nothing");
                    Mesh.setReveal(true);
                    var quads = Mesh.build(be.faces);
                    h.assertTrue(quads.stream().anyMatch(q -> q.ghost), "revealed ghost paste draws see-through");
                    Mesh.setReveal(before);
                    h.assertTrue(Interact.DROP.apply(f).getItem().toString().contains("ghost_paste"), "broken ghost paste drops ghost paste");
                    power(h, c.relative(BACK), false);
                });
    }

    static boolean has(java.util.List<Mesh.Quad> quads, String sprite) {
        return quads.stream().anyMatch(q -> q.sprite.endsWith(sprite));
    }

    /** Signal Meter: shows the strongest input, gives it to a comparator, and keeps its block state. */
    public static void signalMeter(GameTestHelper h, net.minecraft.world.level.block.state.BlockState meter) {
        var level = h.getLevel();
        BlockPos c = centre(h);
        level.setBlock(c.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(c, meter, 3);
        BlockPos cmp = c.relative(LEFT);
        level.setBlock(cmp.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(cmp, net.minecraft.world.level.block.Blocks.COMPARATOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.ComparatorBlock.FACING, RIGHT), 3);
        var before = level.getBlockState(c);
        steps(h, 4,
                () -> power(h, c.relative(RIGHT), true),
                () -> {},
                () -> {
                    h.assertTrue(com.slimycircuits.core.Meter.read(level, c) == 15, "the meter reads 15 from its side");
                    h.assertTrue(sent(h, cmp, LEFT) == 15, "a comparator behind the meter reads 15, got " + sent(h, cmp, LEFT));
                    h.assertTrue(level.getBlockState(c) == before, "the meter keeps its block state while it reads");
                    h.assertTrue(com.slimycircuits.core.Meter.bar(15).size() == 4, "a full meter draws its bar on four sides");
                    h.assertTrue(com.slimycircuits.core.Meter.bar(0).isEmpty(), "an empty meter draws no bar");
                    power(h, c.relative(RIGHT), false);
                },
                () -> {},
                () -> h.assertTrue(sent(h, cmp, LEFT) == 0, "the comparator falls to 0 once the input is gone"));
    }

    /** Signal Graph Panel: reads its strongest input, draws a trace, and gives no signal. */
    public static void graphPanel(GameTestHelper h) {
        BlockPos c = centre(h);
        Face f = part(h, c, Part.GRAPH_PANEL, FRONT);
        steps(h, 4,
                () -> power(h, c.relative(BACK), true),
                () -> {
                    h.assertTrue(f.count == 15, "the graph reads 15, got " + f.count);
                    h.assertTrue(silent(h, c), "the graph gives no signal of its own");
                    var quads = com.slimycircuits.core.Graph.overlay(Circuits.at(h.getLevel(), c));
                    h.assertTrue(has(quads, "graph_panel_edge_top") && has(quads, "graph_panel_edge_bottom")
                            && has(quads, "graph_panel_edge_left") && has(quads, "graph_panel_edge_right"), "a lone panel has its whole frame");
                    h.assertTrue(has(quads, "white_concrete"), "the graph draws its trace");
                    h.assertTrue(drawn(c, h, "graph_panel_screen"), "the panel draws its screen");
                });
    }

    /** Six panels in a 3 by 2 block join into one graph with one frame round the outside. */
    public static void graphJoin(GameTestHelper h) {
        BlockPos c = centre(h);
        Face f0 = part(h, c, Part.GRAPH_PANEL, FRONT);
        Direction up = com.slimycircuits.core.Graph.up(Direction.DOWN, f0);
        Direction right = com.slimycircuits.core.Graph.right(Direction.DOWN, up);
        BlockPos origin = c.relative(right, -1);
        for (int i = 0; i < 3; i++) for (int j = 0; j < 2; j++) part(h, origin.relative(right, i).relative(up, j), Part.GRAPH_PANEL, FRONT);
        h.runAfterDelay(2, () -> {
            var mid = com.slimycircuits.core.Graph.overlay(Circuits.at(h.getLevel(), origin.relative(right, 1)));
            h.assertTrue(has(mid, "graph_panel_edge_bottom"), "the bottom middle panel has the bottom edge");
            h.assertTrue(!has(mid, "graph_panel_edge_top") && !has(mid, "graph_panel_edge_left") && !has(mid, "graph_panel_edge_right"),
                    "the bottom middle panel has no inner edges");
            var corner = com.slimycircuits.core.Graph.overlay(Circuits.at(h.getLevel(), origin.relative(up, 1)));
            h.assertTrue(has(corner, "graph_panel_corner_tl") && has(corner, "graph_panel_edge_left") && has(corner, "graph_panel_edge_top"),
                    "the top left panel has the top left corner");
            h.assertTrue(!has(corner, "graph_panel_edge_right") && !has(corner, "graph_panel_edge_bottom"), "the top left panel has no inner edges");
            for (int x = 1; x < 3; x++) h.getLevel().removeBlock(origin.relative(right, x).relative(up), false);
            BlockPos tip = origin.relative(up), end = origin.relative(right, 2);
            var top = com.slimycircuits.core.Graph.overlay(Circuits.at(h.getLevel(), tip));
            h.assertTrue(has(top, "graph_panel_edge_bottom") && has(top, "graph_panel_edge_right"), "the short row has its own graph");
            var p = TestPlayers.inLevel(h);
            var ray = NlcChecks.floorRay(end);
            Interact.use(h.getLevel(), p, end, ray[0], ray[1]);
            h.assertTrue(Circuits.at(h.getLevel(), origin).face(Direction.DOWN.ordinal()).setting == 1, "clicking the far panel changes the anchor rate");
            h.assertTrue(Circuits.at(h.getLevel(), tip).face(Direction.DOWN.ordinal()).setting == 0, "the adjacent short row keeps its rate");
            p.setPos(p.getX(), p.getY() + 200, p.getZ());
            h.runAfterDelay(4, () -> {
                com.slimycircuits.core.Graph.overlay(Circuits.at(h.getLevel(), origin));
                var trace = com.slimycircuits.core.Graph.overlay(Circuits.at(h.getLevel(), tip));
                h.assertTrue(trace.stream().filter(q -> q.sprite.endsWith("white_concrete")).count() > 1, "drawing both rows preserves earlier samples");
                h.succeed();
            });
        });
    }

    /** Paste Probe: traces a paste line up to the cap and reads plain blocks. */
    public static void pasteProbe(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos c = centre(h);
        for (int i = -1; i <= 1; i++) face(h, c.relative(BACK, i), Face.PASTE, 0, FRONT, bit(BACK) | bit(FRONT));
        BlockPos src = c.relative(BACK, 2);
        steps(h, 4,
                () -> power(h, src, true),
                () -> {
                    var spots = com.slimycircuits.core.Net.trace(level, c, 512);
                    h.assertTrue(spots.size() == 3, "the probe traces all three paste faces, got " + spots.size());
                    h.assertTrue(com.slimycircuits.core.Net.trace(level, c, 2).size() == 2, "the trace stops at its cap");
                    var read = com.slimycircuits.core.Probe.readout(level, c);
                    h.assertTrue(!read.getString().isEmpty(), "the probe reads the paste");
                    var plain = com.slimycircuits.core.Probe.readout(level, src);
                    var args = ((net.minecraft.network.chat.contents.TranslatableContents) plain.getContents()).getArgs();
                    h.assertTrue(Integer.valueOf(15).equals(args[1]), "the probe reads a redstone block as giving 15");
                });
    }

    /** Signal Goggles: go on the head, show Ghost Paste and turn on the strength labels. */
    public static void goggles(GameTestHelper h, net.minecraft.world.entity.player.Player pl, net.minecraft.world.item.ItemStack goggles, boolean headSlot) {
        h.assertTrue(headSlot, "the goggles are worn on the head");
        h.assertTrue(!com.slimycircuits.core.Overlay.wearsGoggles(pl), "no labels before the goggles go on");
        pl.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, goggles);
        h.assertTrue(com.slimycircuits.core.Overlay.wearsGoggles(pl), "worn goggles turn on the labels");
        h.assertTrue(Interact.reveals(pl), "worn goggles show Ghost Paste");
        BlockPos c = centre(h);
        face(h, c, Face.PASTE, 0, FRONT, bit(BACK) | bit(FRONT));
        h.runAfterDelay(2, () -> {
            var labels = com.slimycircuits.core.Overlay.scan(h.getLevel(), c, 16, false, c.getX(), c.getY(), c.getZ());
            h.assertTrue(labels.stream().anyMatch(l -> Math.abs(l.x() - (c.getX() + 0.5)) < 0.01 && Math.abs(l.z() - (c.getZ() + 0.5)) < 0.01),
                    "the goggles label the paste");
            BlockPos dust = c.east();
            h.getLevel().setBlock(dust.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            h.getLevel().setBlock(dust, net.minecraft.world.level.block.Blocks.REDSTONE_WIRE.defaultBlockState(), 3);
            var nearby = com.slimycircuits.core.Overlay.scan(h.getLevel(), c, 1, true, c.getX(), c.getY(), c.getZ());
            h.assertTrue(nearby.stream().anyMatch(l -> l.x() == dust.getX() + 0.5 && l.z() == dust.getZ() + 0.5), "the section scan includes wire on the radius");
            var outside = com.slimycircuits.core.Overlay.scan(h.getLevel(), c, 0, true, c.getX(), c.getY(), c.getZ());
            h.assertTrue(outside.stream().noneMatch(l -> l.x() == dust.getX() + 0.5), "wire outside the radius is excluded");
            h.succeed();
        });
    }
}
