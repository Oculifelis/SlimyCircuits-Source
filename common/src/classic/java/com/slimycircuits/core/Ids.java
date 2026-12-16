package com.slimycircuits.core;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Registry names, block state text and world time, for the game versions before 26. */
public final class Ids {
    private Ids() {}

    /** A block state written as text, such as {@code minecraft:wheat[age=7]}; null when it does not parse. */
    public static BlockState state(String text) {
        if (text == null || text.isEmpty()) return null;
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), text, false).blockState();
        } catch (Exception ex) {
            return null;
        }
    }

    public static String text(BlockState state) {
        return BlockStateParser.serialize(state);
    }

    /** The item with this registry name, or null when there is none. */
    public static Item item(String id) {
        ResourceLocation rl = id == null ? null : ResourceLocation.tryParse(id);
        if (rl == null) return null;
        Item it = BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
        return it == Items.AIR ? null : it;
    }

    /** The entity type with this registry name, for checks; null when there is none. */
    @SuppressWarnings("unchecked")
    public static <T extends net.minecraft.world.entity.Entity> EntityType<T> entity(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : (EntityType<T>) BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
    }

    public static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    public static TagKey<EntityType<?>> entityTag(String id) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.tryParse(id));
    }

    /** Ticks into the current day, 0 at sunrise. */
    public static long dayTime(Level level) {
        return level.getDayTime();
    }

    /** Moon phase, 0 full to 7. */
    public static int moonPhase(Level level, BlockPos pos) {
        return level.getMoonPhase();
    }

    /** Set the day clock, for checks. */
    public static void setDayTime(ServerLevel level, long ticks) {
        level.setDayTime(ticks);
    }

    public static boolean entityIs(net.minecraft.world.entity.Entity e, TagKey<EntityType<?>> tag) {
        return e.getType().is(tag);
    }

    public static TagKey<Item> itemTag(String id) {
        return TagKey.create(Registries.ITEM, ResourceLocation.tryParse(id));
    }

    /** Operators at level 2 and up, who may change any sealed face. */
    public static boolean isOp(net.minecraft.world.entity.player.Player pl) {
        return pl.hasPermissions(2);
    }
}
