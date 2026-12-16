package com.slimycircuits.mod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimycircuits.core.Interact;
import com.slimycircuits.core.Mesh;
import com.slimycircuits.mod.CircuitItem;
import com.slimycircuits.mod.SlimyCircuits;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A see-through green hologram of the piece a right click would place, drawn while paste or a circuit part is held. */
@Mod.EventBusSubscriber(modid = SlimyCircuits.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PlacePreview {
    private static final float LIFT = 0.004f;
    private static final int LIGHT = 0xF000F0;

    private PlacePreview() {}

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) Mesh.setReveal(com.slimycircuits.core.FundLink.ghostReveal() && Interact.reveals(mc.player));
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        drawOverlay(e, mc);
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof CircuitItem)) stack = mc.player.getItemInHand(InteractionHand.OFF_HAND);
        if (!(stack.getItem() instanceof CircuitItem item)) return;
        if (!com.slimycircuits.core.FundLink.hologram()) return;
        int avail = mc.player.isCreative() ? 64 : stack.getCount();
        Interact.Preview p = Interact.preview(mc.level, mc.player, hit.getBlockPos(), hit.getDirection(), hit.getLocation(), item.kind(), item.part(), avail);
        if (p == null) return;
        List<Mesh.Quad> quads = p.quads();
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(p.pos.getX() - cam.x, p.pos.getY() - cam.y, p.pos.getZ() - cam.z);
        PoseStack.Pose m = pose.last();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer vc = buffers.getBuffer(type);
        var atlas = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        float a = com.slimycircuits.core.FundLink.hologramOpacity();
        for (Mesh.Quad q : quads) {
            TextureAtlasSprite sp = atlas.apply(new ResourceLocation(q.sprite));
            for (int pass = 0; pass < 2; pass++) {
                float sg = pass == 0 ? 1 : -1;
                for (int k = 0; k < 4; k++) {
                    int i = pass == 0 ? k : 3 - k;
                    float u = sp.getU0() + (sp.getU1() - sp.getU0()) * q.uv[i * 2];
                    float v = sp.getV0() + (sp.getV1() - sp.getV0()) * q.uv[i * 2 + 1];
                    vc.vertex(m.pose(), q.p[i * 3] + q.nx * LIFT, q.p[i * 3 + 1] + q.ny * LIFT, q.p[i * 3 + 2] + q.nz * LIFT)
                            .color(q.r, q.g, q.b, a)
                            .uv(u, v)
                            .overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(LIGHT)
                            .normal(m.normal(), q.nx * sg, q.ny * sg, q.nz * sg)
                            .endVertex();
                }
            }
        }
        pose.popPose();
        buffers.endBatch(type);
    }

    /** The Paste Probe's traced network and the Signal Goggles' labels. */
    private static void drawOverlay(RenderLevelStageEvent e, Minecraft mc) {
        Vec3 cam = e.getCamera().getPosition();
        List<com.slimycircuits.core.Overlay.Piece> pieces = com.slimycircuits.core.Overlay.collect(mc.level, mc.player, cam.x, cam.y, cam.z);
        if (pieces.isEmpty()) return;
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer vc = buffers.getBuffer(type);
        var atlas = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        for (com.slimycircuits.core.Overlay.Piece pc : pieces) {
            pose.pushPose();
            pose.translate(pc.pos().getX() - cam.x, pc.pos().getY() - cam.y, pc.pos().getZ() - cam.z);
            PoseStack.Pose m = pose.last();
            for (Mesh.Quad q : pc.quads()) {
                TextureAtlasSprite sp = atlas.apply(new ResourceLocation(q.sprite));
                for (int pass = 0; pass < 2; pass++) {
                    float sg = pass == 0 ? 1 : -1;
                    for (int k = 0; k < 4; k++) {
                        int i = pass == 0 ? k : 3 - k;
                        float u = sp.getU0() + (sp.getU1() - sp.getU0()) * q.uv[i * 2];
                        float v = sp.getV0() + (sp.getV1() - sp.getV0()) * q.uv[i * 2 + 1];
                        vc.vertex(m.pose(), q.p[i * 3], q.p[i * 3 + 1], q.p[i * 3 + 2])
                                .color(q.r, q.g, q.b, 1f)
                                .uv(u, v)
                                .overlayCoords(OverlayTexture.NO_OVERLAY)
                                .uv2(LIGHT)
                                .normal(m.normal(), q.nx * sg, q.ny * sg, q.nz * sg)
                                .endVertex();
                    }
                }
            }
            pose.popPose();
        }
        buffers.endBatch(type);
    }
}
