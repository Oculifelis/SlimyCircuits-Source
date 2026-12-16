package com.slimycircuits.mod;

import com.slimycircuits.core.Interact;
import com.slimycircuits.core.Pager;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;

/** Carried item that lights while a Wireless Transmitter on its channel is on. */
public class PagerItem extends Item {
    public PagerItem(Properties props) {
        super(props);
    }

    public static int channel(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(Pager.CHANNEL) & 15;
    }

    public static boolean lit(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(Pager.LIT) != 0;
    }

    public static void set(ItemStack stack, String key, int value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(key, value));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
        if (level.isClientSide()) return;
        int now = Pager.beat(level, owner, channel(stack));
        if (now >= 0 && now != (lit(stack) ? 1 : 0)) set(stack, Pager.LIT, now);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            int ch = Pager.step(channel(stack), player.isShiftKeyDown());
            set(stack, Pager.CHANNEL, ch);
            set(stack, Pager.LIT, 0);
            if (Interact.NOTIFY != null) Interact.NOTIFY.accept(player, Component.translatable("slimycircuits.hud.frequency", ch));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(oldStack.getItem());
    }
}
