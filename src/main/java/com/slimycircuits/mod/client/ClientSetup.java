package com.slimycircuits.mod.client;

import com.slimycircuits.mod.SlimyCircuits;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = SlimyCircuits.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(SlimyCircuits.REFUND.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        e.registerBlockEntityRenderer(SlimyCircuits.CIRCUIT_BE.get(), CircuitRenderer::new);
        if (SlimyCircuits.CRAWLER != null) e.registerEntityRenderer(SlimyCircuits.CRAWLER.get(), CrawlerRenderer::new);
        if (SlimyCircuits.SIGNAL_METER_BE != null) e.registerBlockEntityRenderer(SlimyCircuits.SIGNAL_METER_BE.get(), CircuitRenderer::new);
    }

    /** Lit frames of the Pager through the slimycircuits:lit model override. */
    @SubscribeEvent
    public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) {
        if (SlimyCircuits.PAGER == null) return;
        e.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(SlimyCircuits.PAGER.get(),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SlimyCircuits.MOD_ID, "lit"),
                (stack, level, entity, seed) -> {
                    if (!com.slimycircuits.mod.PagerItem.lit(stack)) return 0F;
                    var l = level != null ? level : net.minecraft.client.Minecraft.getInstance().level;
                    return l == null || com.slimycircuits.core.Pager.blinkOn(l.getGameTime()) ? 1F : 0F;
                }));
    }
}
