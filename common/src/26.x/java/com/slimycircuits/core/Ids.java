package com.slimycircuits.core;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Registry names, block state text and world time, for the 26 game versions. */
public final class Ids {
    private Ids() {}

    /** A block state written as text, such as {@code minecraft:wheat[age=7]}; null when it does not parse. */
    public static BlockState state(String text) {
        if (text == null || text.isEmpty()) return null;
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState();
        } catch (Exception ex) {
            return null;
        }
    }

    public static String text(BlockState state) {
        return BlockStateParser.serialize(state);
    }

    /** The item with this registry name, or null when there is none. */
    public static Item item(String id) {
        Identifier rl = id == null ? null : Identifier.tryParse(id);
        if (rl == null) return null;
        Item it = BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
        return it == Items.AIR ? null : it;
    }

    /** The entity type with this registry name, for checks; null when there is none. */
    @SuppressWarnings("unchecked")
    public static <T extends net.minecraft.world.entity.Entity> EntityType<T> entity(String id) {
        Identifier rl = Identifier.tryParse(id);
        return rl == null ? null : (EntityType<T>) BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
    }

    public static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    public static TagKey<EntityType<?>> entityTag(String id) {
        return TagKey.create(Registries.ENTITY_TYPE, Identifier.tryParse(id));
    }

    /** Ticks on this dimension's day clock, 0 at sunrise. */
    public static long dayTime(Level level) {
        return level.getDefaultClockTime();
    }

    /** Moon phase, 0 full to 7. */
    public static int moonPhase(Level level, BlockPos pos) {
        return level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, pos).index();
    }

    /** Set the day clock, for checks. */
    public static void setDayTime(ServerLevel level, long ticks) {
        level.dimensionType().defaultClock().ifPresent(c -> level.getServer().clockManager().setTotalTicks(c, ticks));
    }

    public static boolean entityIs(net.minecraft.world.entity.Entity e, TagKey<EntityType<?>> tag) {
        return e.is(tag);
    }

    public static TagKey<Item> itemTag(String id) {
        return TagKey.create(Registries.ITEM, Identifier.tryParse(id));
    }

    /** Operators at level 2 and up, who may change any sealed face. */
    public static boolean isOp(net.minecraft.world.entity.player.Player pl) {
        return pl.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }
}
