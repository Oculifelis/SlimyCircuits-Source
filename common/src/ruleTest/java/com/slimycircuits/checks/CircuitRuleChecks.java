package com.slimycircuits.checks;

import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.CircuitTimings;
import com.slimycircuits.core.Circuits;
import com.slimycircuits.core.Face;
import com.slimycircuits.core.Interact;
import com.slimycircuits.core.Logic;
import com.slimycircuits.core.Part;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

public final class CircuitRuleChecks {
    private CircuitRuleChecks() {}

    public static void run(MinecraftServer server) {
        String mode = System.getProperty("slimycircuits.ruleTest");
        boolean override = "override".equals(mode);
        try {
            if ("groups_off".equals(mode)) {
                groupsOff(server);
                Files.writeString(Path.of("circuit-rules.passed"), mode);
                return;
            }
            ServerLevel level = server.overworld();
            BlockPos pos = new BlockPos(8, 200, 8);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            for (Direction side : Direction.values()) level.setBlock(pos.relative(side), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(pos, Circuits.BLOCK.defaultBlockState(), 2);
            CircuitBE be = Circuits.at(level, pos);
            if (be == null) throw new AssertionError("Missing circuit block entity");
            long now = level.getGameTime();
            Face clock = tick(level, pos, be, Part.CLOCK, 0, 4);
            require((clock.power == 15) == !override, "clock half period");
            require(CircuitTimings.of(level).settingCount(Part.CLOCK) == (override ? 5 : 4), "selectable clock positions");
            require((tick(level, pos, be, Part.ACLOCK, 0, 5).power == 15) == override, "advanced clock period");
            level.setBlock(pos.south(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 2);
            Face slow = tick(level, pos, be, Part.SLOW, 0, 0);
            require(slow.pending == 15 && slow.due == now + (override ? 7 : 20), "slow repeater output deadline");
            level.setBlock(pos.south(), Blocks.AIR.defaultBlockState(), 2);
            require((tick(level, pos, be, Part.TIMER, 0, 20).power == 15) == !override, "timer period");
            require(Interact.setCover(level, pos, "minecraft:stone_slab") == !override, "stone cover placement");
            be.cover = null;
            require(Interact.setCover(level, pos, "minecraft:oak_slab"), "oak cover placement");
            Files.writeString(Path.of("circuit-rules.passed"), mode);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        } finally {
            server.halt(false);
        }
    }

    /** Every group switched off in the settings file: only the circuit block, paste and the sticky pair exist. */
    private static void groupsOff(MinecraftServer server) {
        for (com.slimycircuits.core.Group g : com.slimycircuits.core.Group.ALL) require(!g.on(), g.key + " is off");
        require(!Interact.AUTO_CONNECT.getAsBoolean(), "auto connect is off");
        java.util.Set<String> items = new java.util.TreeSet<>(), blocks = new java.util.TreeSet<>();
        for (var k : net.minecraft.core.registries.BuiltInRegistries.ITEM.keySet()) if (k.getNamespace().equals("slimycircuits")) items.add(k.getPath());
        for (var k : net.minecraft.core.registries.BuiltInRegistries.BLOCK.keySet()) if (k.getNamespace().equals("slimycircuits")) blocks.add(k.getPath());
        require(items.equals(new java.util.TreeSet<>(java.util.List.of("redstone_paste", "sticky_repeater", "sticky_comparator"))),
                "only the core items register, found " + items);
        require(blocks.equals(java.util.Set.of("surface_circuit")), "only the circuit block registers, found " + blocks);
        ServerLevel level = server.overworld();
        BlockPos pos = new BlockPos(8, 200, 8);
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(pos, Circuits.BLOCK.defaultBlockState(), 2);
        CircuitBE be = Circuits.at(level, pos);
        require(be != null, "the circuit block still works");
        Face f = new Face();
        f.kind = Face.PART;
        f.part = Part.AND.ordinal();
        require(Face.load(f.save(), 0).kind == Face.NONE, "a saved part of a switched-off family is dropped");
        for (Part p : new Part[] {Part.PROXIMITY_SENSOR, Part.SEQUENCER, Part.NUMBER_DISPLAY, Part.GRAPH_PANEL}) {
            f.part = p.ordinal();
            require(Face.load(f.save(), 0).kind == Face.NONE, "a saved " + p + " is dropped while its family is off");
        }
        Face glow = Face.paste();
        glow.aux |= Face.GLOW;
        Face back = Face.load(glow.save(), 0);
        require(back.kind == Face.PASTE && (back.aux & Face.VARIANTS) == 0, "saved Glow Paste loads as plain paste while the variants are off");
        be.faces[Direction.DOWN.ordinal()] = Face.paste();
        Logic.tick(level, pos, be);
    }

    private static Face tick(ServerLevel level, BlockPos pos, CircuitBE be, Part part, int setting, int elapsed) {
        Face face = new Face();
        face.kind = Face.PART;
        face.part = part.ordinal();
        face.facing = Direction.NORTH.ordinal();
        face.setting = setting;
        face.start = level.getGameTime() - elapsed;
        be.faces[Direction.DOWN.ordinal()] = face;
        Logic.tick(level, pos, be);
        return face;
    }

    private static void require(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }
}
