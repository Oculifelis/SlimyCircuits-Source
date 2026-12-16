package com.slimycircuits.mod.client;

import com.mojang.serialization.MapCodec;
import com.slimycircuits.core.Pager;
import com.slimycircuits.mod.PagerItem;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Item model condition slimycircuits:lit, true on the bright frames of a lit Pager. */
public record PagerLit() implements ConditionalItemModelProperty {
    public static final MapCodec<PagerLit> CODEC = MapCodec.unit(new PagerLit());

    @Override
    public boolean get(ItemStack stack, ClientLevel level, LivingEntity entity, int seed, ItemDisplayContext context) {
        if (!PagerItem.lit(stack)) return false;
        ClientLevel l = level != null ? level : net.minecraft.client.Minecraft.getInstance().level;
        return l == null || Pager.blinkOn(l.getGameTime());
    }

    @Override
    public MapCodec<PagerLit> type() {
        return CODEC;
    }
}
