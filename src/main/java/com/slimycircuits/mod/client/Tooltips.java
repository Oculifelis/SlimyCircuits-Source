package com.slimycircuits.mod.client;

import com.slimycircuits.mod.SlimyCircuits;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Adds each item's one or two help lines (tooltip.slimycircuits.<id>.0 and .1) right under its name. */
@Mod.EventBusSubscriber(modid = SlimyCircuits.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Tooltips {
    private Tooltips() {
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent e) {
        var key = BuiltInRegistries.ITEM.getKey(e.getItemStack().getItem());
        if (key == null || !SlimyCircuits.MOD_ID.equals(key.getNamespace())) return;
        List<Component> lines = e.getToolTip();
        int at = Math.min(1, lines.size());
        Language lang = Language.getInstance();
        for (int i = 0; i < 2; i++) {
            String k = "tooltip." + SlimyCircuits.MOD_ID + "." + key.getPath() + "." + i;
            if (!lang.has(k)) break;
            lines.add(at++, Component.translatable(k).withStyle(ChatFormatting.GRAY));
        }
    }
}
