package com.slimycircuits.mod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimycircuits.core.Interact;
import com.slimycircuits.core.Mesh;
import com.slimycircuits.mod.CircuitItem;
import com.slimycircuits.mod.SlimyCircuits;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/** A see-through green hologram of the piece a right click would place, drawn while paste or a circuit part is held. */
@EventBusSubscriber(modid = SlimyCircuits.MOD_ID, value = Dist.CLIENT)
public final class PlacePreview {
    private static final float LIFT = 0.004f;
    private static final int LIGHT = 0xF000F0;

    private PlacePreview() {}

    @SubscribeEvent
    public static void submit(SubmitCustomGeometryEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) Mesh.setReveal(com.slimycircuits.core.FundLink.ghostReveal() && Interact.reveals(mc.player));
        if (mc.player == null || mc.level == null || mc.gui.hud.isHidden()) return;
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
        Vec3 cam = e.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(p.pos.getX() - cam.x, p.pos.getY() - cam.y, p.pos.getZ() - cam.z);
        float a = com.slimycircuits.core.FundLink.hologramOpacity();
        for (Mesh.Quad q : quads) {
            Identifier id = Identifier.parse(q.sprite);
            Identifier tex = Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/" + id.getPath() + ".png");
            e.getSubmitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucent(tex), (PoseStack.Pose m, VertexConsumer vc) -> {
                for (int pass = 0; pass < 2; pass++) {
                    float sg = pass == 0 ? 1 : -1;
                    for (int k = 0; k < 4; k++) {
                        int i = pass == 0 ? k : 3 - k;
                        vc.addVertex(m, q.p[i * 3] + q.nx * LIFT, q.p[i * 3 + 1] + q.ny * LIFT, q.p[i * 3 + 2] + q.nz * LIFT)
                                .setColor(q.r, q.g, q.b, a)
                                .setUv(q.uv[i * 2], q.uv[i * 2 + 1])
                                .setOverlay(OverlayTexture.NO_OVERLAY)
                                .setLight(LIGHT)
                                .setNormal(m, q.nx * sg, q.ny * sg, q.nz * sg);
                    }
                }
            });
        }
        pose.popPose();
    }

    /** The Paste Probe's traced network and the Signal Goggles' labels. Every quad of a piece shares one sprite. */
    private static void drawOverlay(SubmitCustomGeometryEvent e, Minecraft mc) {
        Vec3 cam = e.getLevelRenderState().cameraRenderState.pos;
        List<com.slimycircuits.core.Overlay.Piece> pieces = com.slimycircuits.core.Overlay.collect(mc.level, mc.player, cam.x, cam.y, cam.z);
        if (pieces.isEmpty()) return;
        PoseStack pose = e.getPoseStack();
        for (com.slimycircuits.core.Overlay.Piece pc : pieces) {
            if (pc.quads().isEmpty()) continue;
            List<Mesh.Quad> quads = pc.quads();
            pose.pushPose();
            pose.translate(pc.pos().getX() - cam.x, pc.pos().getY() - cam.y, pc.pos().getZ() - cam.z);
            Identifier id = Identifier.parse(quads.get(0).sprite);
            Identifier tex = Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/" + id.getPath() + ".png");
            e.getSubmitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucent(tex), (PoseStack.Pose m, VertexConsumer vc) -> {
                for (Mesh.Quad q : quads) {
                    for (int pass = 0; pass < 2; pass++) {
                        float sg = pass == 0 ? 1 : -1;
                        for (int k = 0; k < 4; k++) {
                            int i = pass == 0 ? k : 3 - k;
                            vc.addVertex(m, q.p[i * 3], q.p[i * 3 + 1], q.p[i * 3 + 2])
                                    .setColor(q.r, q.g, q.b, 1f)
                                    .setUv(q.uv[i * 2], q.uv[i * 2 + 1])
                                    .setOverlay(OverlayTexture.NO_OVERLAY)
                                    .setLight(LIGHT)
                                    .setNormal(m, q.nx * sg, q.ny * sg, q.nz * sg);
                        }
                    }
                }
            });
            pose.popPose();
        }
    }
}
