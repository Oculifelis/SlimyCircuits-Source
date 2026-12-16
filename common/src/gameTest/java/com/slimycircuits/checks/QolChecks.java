package com.slimycircuits.checks;

import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.CircuitInfo;
import com.slimycircuits.core.Circuits;
import com.slimycircuits.core.Face;
import com.slimycircuits.core.Interact;
import com.slimycircuits.core.Logic;
import com.slimycircuits.core.Mesh;
import com.slimycircuits.core.Part;
import com.slimycircuits.core.RefundPile;
import com.slimycircuits.mod.SlimyCircuits;
import java.io.StringReader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class QolChecks {
    private QolChecks() {}

    public static void autoConnect(GameTestHelper h, Player player) {
        var level = h.getLevel();
        BlockPos left = h.absolutePos(new BlockPos(2, 2, 2));
        BlockPos right = left.east();
        level.setBlock(left.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(right.below(), Blocks.STONE.defaultBlockState(), 3);
        Vec3 centre = new Vec3(right.getX() + 0.5, right.getY(), right.getZ() + 0.5);
        Vec3 edge = new Vec3(left.getX() + 0.88, left.getY(), left.getZ() + 0.5);
        h.assertTrue(Interact.placePaste(level, player, right.below(), Direction.UP, centre, 1) == 1, "place a single paid centre");
        Face neighbour = Circuits.at(level, right).face(Direction.DOWN.ordinal());
        var single = Interact.preview(level, player, left.below(), Direction.UP, edge, Face.PASTE, 0, 1);
        h.assertTrue(single != null && single.quads().stream().noneMatch(q -> q.p[0] > 1 || q.p[3] > 1 || q.p[6] > 1 || q.p[9] > 1),
                "one paste previews only its own arm");
        h.assertTrue(level.getBlockState(left).isAir() && neighbour.arms == 0, "a preview changes nothing");
        var preview = Interact.preview(level, player, left.below(), Direction.UP, edge, Face.PASTE, 0, 2);
        h.assertTrue(preview != null && preview.quads().stream().anyMatch(q -> q.p[0] > 1 || q.p[3] > 1 || q.p[6] > 1 || q.p[9] > 1), "preview extends into the neighbour");
        h.assertTrue(Interact.placePaste(level, player, left.below(), Direction.UP, edge, 2) == 2, "both new arms paid together");
        Face source = Circuits.at(level, left).face(Direction.DOWN.ordinal());
        h.assertTrue(source.hasArm(Direction.EAST) && neighbour.hasArm(Direction.WEST), "reciprocal arms point at each other");
        h.assertTrue(source.pasteAmount() == 1 && Face.load(neighbour.save(), 0).pasteAmount() == 2, "paid centre and arms survive saving");
        h.assertTrue(Interact.placePaste(level, player, left.below(), Direction.UP, edge, 2) == 0, "repeating the join spends nothing");
        for (int variant : new int[]{Face.GLOW, Face.GHOST}) {
            level.removeBlock(left, false);
            neighbour.arms = 0;
            neighbour.aux = variant;
            h.assertTrue(Interact.placePaste(level, player, left.below(), Direction.UP, edge, 2) == 1, "plain paste pays for its own arm only");
            h.assertTrue(neighbour.arms == 0 && neighbour.pasteAmount() == 1, "plain paste cannot add a refundable variant arm");
            level.removeBlock(left, false);
            h.assertTrue(Interact.placePaste(level, player, left.below(), Direction.UP, edge, 2, variant) == 2, "matching paste buys both arms");
        }
        h.succeed();
    }

    /** With one paste the new arm is laid alone, and the neighbour joins once it is clicked in turn. */
    public static void autoConnectOnePaste(GameTestHelper h, Player player) {
        var level = h.getLevel();
        BlockPos left = h.absolutePos(new BlockPos(2, 2, 2));
        BlockPos right = left.east();
        level.setBlock(left.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(right.below(), Blocks.STONE.defaultBlockState(), 3);
        Vec3 centre = new Vec3(right.getX() + 0.5, right.getY(), right.getZ() + 0.5);
        h.assertTrue(Interact.placePaste(level, player, right.below(), Direction.UP, centre, 1) == 1, "place a single paid centre");
        Face neighbour = Circuits.at(level, right).face(Direction.DOWN.ordinal());
        Vec3 edge = new Vec3(left.getX() + 0.88, left.getY(), left.getZ() + 0.5);
        h.assertTrue(Interact.placePaste(level, player, left.below(), Direction.UP, edge, 1) == 1, "one paste lays the single arm");
        Face source = Circuits.at(level, left).face(Direction.DOWN.ordinal());
        h.assertTrue(source.hasArm(Direction.EAST) && neighbour.arms == 0, "the arm is laid and the neighbour is left alone");
        Vec3 back = new Vec3(right.getX() + 0.12, right.getY(), right.getZ() + 0.5);
        h.assertTrue(Interact.placePaste(level, player, right.below(), Direction.UP, back, 1) == 1, "the neighbour's arm costs one more paste");
        h.assertTrue(source.hasArm(Direction.EAST) && neighbour.hasArm(Direction.WEST), "the two arms now meet");
        h.succeed();
    }

    private static CircuitBE circuit(GameTestHelper h, BlockPos pos) {
        h.getLevel().setBlock(pos, Circuits.BLOCK.defaultBlockState(), 2);
        return Circuits.at(h.getLevel(), pos);
    }

    private static TranslatableContents translation(Component component) {
        return (TranslatableContents) component.getContents();
    }

    public static void overlay(GameTestHelper h) {
        CircuitBE be = circuit(h, h.absolutePos(new BlockPos(3, 2, 3)));
        Face floor = new Face();
        floor.kind = Face.REPEATER;
        floor.delay = 3;
        floor.power = 15;
        floor.locked = true;
        be.faces[Direction.DOWN.ordinal()] = floor;
        Face wall = new Face();
        wall.kind = Face.PART;
        wall.part = Part.TX.ordinal();
        wall.setting = 11;
        wall.power = 6;
        be.faces[Direction.WEST.ordinal()] = wall;
        var lines = CircuitInfo.lines(be);
        h.assertTrue(lines.size() == 2, "each occupied surface has one line");
        var first = translation(lines.get(0));
        h.assertTrue(first.getKey().equals("slimycircuits.hud.face") && first.getArgs()[2].equals(15), "read the repeater output");
        h.assertTrue(translation((Component) first.getArgs()[0]).getKey().equals("slimycircuits.side.down"), "identify the floor");
        var delay = lines.get(0).getSiblings().get(1);
        h.assertTrue(translation(delay).getKey().endsWith(".delay") && translation(delay).getArgs()[0].equals(3 * Logic.REPEATER_STEP), "show the actual delay");
        h.assertTrue(translation(delay.getSiblings().get(1)).getKey().endsWith(".locked"), "show the repeater lock");
        var second = translation(lines.get(1));
        h.assertTrue(second.getArgs()[2].equals(6) && translation((Component) second.getArgs()[0]).getKey().endsWith(".west"), "separate wall strength and direction");
        var frequency = translation(lines.get(1).getSiblings().get(1));
        h.assertTrue(frequency.getKey().endsWith(".frequency") && frequency.getArgs()[0].equals(11), "show the wireless setting");
        wall.setting = 12;
        h.assertTrue(translation(CircuitInfo.lines(be).get(1).getSiblings().get(1)).getArgs()[0].equals(12), "read the current setting after a change");
        h.succeed();
    }

    private static long dots(Face[] faces) {
        return Mesh.build(faces).stream().filter(q -> "minecraft:block/white_concrete".equals(q.sprite)).count();
    }

    public static void highContrast(GameTestHelper h) {
        Face[] faces = new Face[6];
        Face paste = Face.paste();
        faces[Direction.DOWN.ordinal()] = paste;
        try {
            paste.power = 15;
            Mesh.resetPasteTints();
            h.assertTrue(dots(faces) == 0, "default pack has no strength marks");
            Mesh.loadPasteTints(new StringReader("{\"high_contrast\":true}"));
            for (int power = 0; power <= 15; power++) {
                paste.power = power;
                h.assertTrue(dots(faces) == power, "one visible mark per signal level " + power);
            }
            Mesh.loadPasteTints(new StringReader("{\"colors\":[\"#0000FF\"]}"), true);
            h.assertTrue(dots(faces) == 15 && Mesh.pasteTint(0)[2] == 1f && Mesh.pasteTint(0)[0] == 0f, "vanilla High Contrast works with an overridden palette");
            Mesh.loadPasteTints(new StringReader("{}"), false);
            h.assertTrue(dots(faces) == 0, "turning off the pack clears the marks");
        } finally {
            Mesh.resetPasteTints();
        }
        h.succeed();
    }

    public static void fullRefund(GameTestHelper h, Player player) {
        var level = h.getLevel();
        BlockPos support = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(support.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(support, Blocks.STONE.defaultBlockState(), 3);
        CircuitBE top = circuit(h, support.above());
        Face paste = Face.paste();
        paste.aux = 1;
        paste.arms = (1 << Direction.NORTH.ordinal()) | (1 << Direction.SOUTH.ordinal());
        top.faces[Direction.DOWN.ordinal()] = paste;
        top.cover = "minecraft:oak_slab";
        CircuitBE wall = circuit(h, support.east());
        Face repeater = new Face();
        repeater.kind = Face.REPEATER;
        wall.faces[Direction.WEST.ordinal()] = repeater;
        level.destroyBlock(support, false);
        AABB area = new AABB(support).inflate(0.75);
        var piles = level.getEntitiesOfClass(RefundPile.class, area);
        h.assertTrue(piles.size() == 1 && level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(), "one pickup for both sides of the broken support");
        var pile = piles.get(0);
        var pasteItem = SlimyCircuits.PASTE.get();
        var repeaterItem = SlimyCircuits.REPEATER.get();
        h.assertTrue(pile.countItem(pasteItem) == 3 && pile.countItem(repeaterItem) == 1 && pile.countItem(Items.OAK_SLAB) == 1, "all arms, paid centre, component and cover returned");
        var inventory = player.getInventory();
        player.getAbilities().instabuild = false;
        for (int slot = 0; slot < 36; slot++) inventory.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        inventory.setItem(0, new ItemStack(pasteItem, 63));
        h.runAfterDelay(12, () -> {
            pile.playerTouch(player);
            h.assertTrue(pile.isAlive() && inventory.countItem(pasteItem) == 64 && pile.countItem(pasteItem) == 2, "full inventory takes only its free paste slot");
            h.assertTrue(pile.countItem(repeaterItem) == 1 && pile.countItem(Items.OAK_SLAB) == 1, "other stacks stay in the pickup");
            inventory.setItem(1, ItemStack.EMPTY);
            inventory.setItem(2, ItemStack.EMPTY);
            inventory.setItem(3, ItemStack.EMPTY);
            pile.playerTouch(player);
            h.assertTrue(pile.isRemoved() && inventory.countItem(pasteItem) == 66 && inventory.countItem(repeaterItem) == 1 && inventory.countItem(Items.OAK_SLAB) == 1, "one touch collects every remaining item");
            h.succeed();
        });
    }

    /** Clicks a floor face at pos with the given sneak state. */
    private static boolean click(GameTestHelper h, Player player, BlockPos pos, boolean sneak) {
        player.setShiftKeyDown(sneak);
        Vec3 from = new Vec3(pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5);
        Vec3 to = new Vec3(pos.getX() + 0.5, pos.getY() - 0.1, pos.getZ() + 0.5);
        boolean changed = Interact.use(h.getLevel(), player, pos, from, to);
        player.setShiftKeyDown(false);
        return changed;
    }

    /** Sneak-use steps settings back, picks Analog Math's operation and turns Split Gel's dial; every change shows a readout. */
    public static void settingUse(GameTestHelper h, Player player) {
        var level = h.getLevel();
        var t = com.slimycircuits.core.CircuitTimings.of(level);
        java.util.List<Component> shown = new java.util.ArrayList<>();
        var before = Interact.NOTIFY;
        Interact.NOTIFY = (pl, msg) -> {
            if (pl == player) shown.add(msg);
            else if (before != null) before.accept(pl, msg);
        };
        BlockPos clockPos = h.absolutePos(new BlockPos(1, 2, 1)), repPos = h.absolutePos(new BlockPos(5, 2, 1));
        BlockPos mathPos = h.absolutePos(new BlockPos(1, 2, 4)), splitPos = h.absolutePos(new BlockPos(5, 2, 4));
        Face clock, rep, math, split;
        try {
            clock = NlcChecks.part(h, clockPos, Part.CLOCK, NlcChecks.FRONT);
            int choices = t.settingCount(Part.CLOCK);
            h.assertTrue(choices > 2, "the clock has several settings");
            h.assertTrue(click(h, player, clockPos, false) && clock.setting == 1, "a plain click steps the setting up");
            h.assertTrue(click(h, player, clockPos, true) && clock.setting == 0, "a sneak click steps it back");
            h.assertTrue(click(h, player, clockPos, true) && clock.setting == choices - 1, "stepping back from the first wraps to the last");
            rep = NlcChecks.face(h, repPos, Face.REPEATER, 0, NlcChecks.FRONT, 0);
            rep.delay = 1;
            h.assertTrue(click(h, player, repPos, true) && rep.delay == 4, "a sneak click on a repeater steps its delay back, got " + rep.delay);
            h.assertTrue(click(h, player, repPos, false) && rep.delay == 1, "a plain click steps it forward");
            math = NlcChecks.part(h, mathPos, Part.ANALOG_MATH, NlcChecks.FRONT);
            NlcChecks.power(h, mathPos.relative(NlcChecks.BACK), true);
            h.assertTrue(Logic.analogOp(math, t) == t.analogMathOp, "a new Analog Math uses the pack operation");
            h.assertTrue(click(h, player, mathPos, true) && Logic.analogOp(math, t) == (t.analogMathOp + 1) % 5 && math.setting == 0, "sneak picks the next operation and leaves the mode");
            h.assertTrue(click(h, player, mathPos, true) && Logic.analogOp(math, t) == (t.analogMathOp + 2) % 5, "and the one after");
            split = NlcChecks.part(h, splitPos, Part.SPLIT_GEL, NlcChecks.FRONT);
            NlcChecks.power(h, splitPos.relative(NlcChecks.BACK), true);
            int idx = java.util.Arrays.stream(t.splitDial).boxed().toList().indexOf(t.splitPercent);
            int want = t.splitDial[(idx + 1) % t.splitDial.length];
            h.assertTrue(click(h, player, splitPos, true) && Logic.splitPercent(split, t) == want && split.setting == 0, "sneak turns the dial to " + want + "% and leaves invert off");
            h.assertTrue(shown.size() == 8, "each change shows a readout, saw " + shown.size());
            h.assertTrue(shown.get(shown.size() - 1).getString().length() > 0, "the readout has text");
        } finally {
            Interact.NOTIFY = before;
        }
        int op = Logic.analogOp(math, t);
        h.runAfterDelay(6, () -> {
            h.assertTrue(NlcChecks.sent(h, mathPos, NlcChecks.FRONT) == com.slimycircuits.core.Living.analogOp(op, 15, 0), "Analog Math runs the picked operation");
            h.assertTrue(NlcChecks.sent(h, splitPos, NlcChecks.FRONT) == com.slimycircuits.core.Living.split(15, Logic.splitPercent(split, t), false), "Split Gel sends the dialled share");
            player.setShiftKeyDown(false);
            h.assertTrue(click(h, player, mathPos, false) && math.setting == 1, "a plain click on Analog Math picks the mode");
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(NlcChecks.sent(h, mathPos, NlcChecks.FRONT) == 15 - com.slimycircuits.core.Living.analogOp(op, 15, 0), "invert mode flips the picked operation");
            h.succeed();
        });
    }
}
