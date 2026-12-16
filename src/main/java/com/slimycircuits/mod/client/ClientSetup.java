package com.slimycircuits.mod.client;

import com.slimycircuits.mod.SlimyCircuits;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = SlimyCircuits.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(SlimyCircuits.REFUND.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        e.registerBlockEntityRenderer(SlimyCircuits.CIRCUIT_BE.get(), CircuitRenderer::new);
        if (SlimyCircuits.CRAWLER != null) e.registerEntityRenderer(SlimyCircuits.CRAWLER.get(), CrawlerRenderer::new);
        if (SlimyCircuits.SIGNAL_METER_BE != null) e.registerBlockEntityRenderer(SlimyCircuits.SIGNAL_METER_BE.get(), CircuitRenderer::new);
    }

    @SubscribeEvent
    public static void itemProperties(net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent e) {
        e.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(SlimyCircuits.MOD_ID, "lit"), PagerLit.CODEC);
    }
}
