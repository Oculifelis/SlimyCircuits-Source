package com.slimycircuits.mod;

import com.slimycircuits.core.Probe;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/** Right click a block to read its signal and outline the paste network it belongs to. */
public class ProbeItem extends Item {
    public ProbeItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Player pl = ctx.getPlayer();
        if (pl == null) return InteractionResult.PASS;
        if (pl.getCooldowns().isOnCooldown(this)) return InteractionResult.FAIL;
        Probe.use(ctx.getLevel(), pl, ctx.getClickedPos());
        pl.getCooldowns().addCooldown(this, Probe.COOLDOWN);
        return InteractionResult.SUCCESS;
    }
}
