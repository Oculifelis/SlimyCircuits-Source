package com.slimycircuits.mod.client;

import java.util.List;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.Mesh;
import com.slimycircuits.mod.CircuitEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Draws circuit faces and any other block entity whose look is a list of mesh quads (the Signal Meter bar). */
public class CircuitRenderer<T extends net.minecraft.world.level.block.entity.BlockEntity & com.slimycircuits.core.Drawn> implements BlockEntityRenderer<T> {
    /** Renderers are rebuilt on every resource reload, so the paste tint table is read here. */
    public CircuitRenderer(BlockEntityRendererProvider.Context ctx) {
        com.slimycircuits.core.FundLink.applyClient();
        boolean contrast = Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains("high_contrast");
        var res = Minecraft.getInstance().getResourceManager().getResource(new ResourceLocation("slimycircuits", Mesh.TINT_FILE));
        if (res.isEmpty()) {
            Mesh.resetPasteTints(contrast);
            return;
        }
        try (java.io.Reader in = res.get().openAsReader()) {
            Mesh.loadPasteTints(in, contrast);
        } catch (java.io.IOException e) {
            Mesh.resetPasteTints(contrast);
        }
    }

    /** The quad's block atlas sprite, looked up once and kept on the quad until the mesh is rebuilt. */
    private static TextureAtlasSprite sprite(Mesh.Quad q) {
        if (q.tex instanceof TextureAtlasSprite sp) return sp;
        TextureAtlasSprite sp = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(new ResourceLocation(q.sprite));
        q.tex = sp;
        return sp;
    }

    /** Both windings of each quad, so a face reads from either side of a thin layer. Ghost Paste goes out in its own see-through pass. */
    private static void put(PoseStack.Pose m, VertexConsumer vc, List<Mesh.Quad> quads, boolean glow, boolean glowing, int light, boolean ghosts) {
        float alpha = ghosts ? Mesh.GHOST[3] : 1f;
        for (Mesh.Quad q : quads) {
            if (q.ghost != ghosts) continue;
            if (!ghosts && glow && q.glow != glowing) continue;
            TextureAtlasSprite sp = sprite(q);
            for (int pass = 0; pass < 2; pass++) {
                for (int k = 0; k < 4; k++) {
                    int i = pass == 0 ? k : 3 - k;
                    float u = sp.getU0() + (sp.getU1() - sp.getU0()) * q.uv[i * 2];
                    float v = sp.getV0() + (sp.getV1() - sp.getV0()) * q.uv[i * 2 + 1];
                    vc.vertex(m.pose(), q.p[i * 3], q.p[i * 3 + 1], q.p[i * 3 + 2])
                            .color(q.r, q.g, q.b, alpha)
                            .uv(u, v)
                            .overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(light)
                            .normal(m.normal(), q.nx * (1 - 2 * pass), q.ny * (1 - 2 * pass), q.nz * (1 - 2 * pass))
                            .endVertex();
                }
            }
        }
    }

    @Override
    public void render(T be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        List<Mesh.Quad> quads = be.quads();
        if (!quads.isEmpty()) {
            boolean glow = com.slimycircuits.core.FundLink.glow() && quads.stream().anyMatch(q -> q.glow);
            put(pose.last(), buffers.getBuffer(RenderType.cutout()), quads, glow, false, light, false);
            if (glow) put(pose.last(), buffers.getBuffer(com.fundamentum.client.Emissive.solid(InventoryMenu.BLOCK_ATLAS)), quads, true, true, 0xF000F0, false);
            if (quads.stream().anyMatch(q -> q.ghost))
                put(pose.last(), buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS)), quads, false, false, light, true);
        }
        if (be instanceof CircuitEntity c && c.cover != null && c.count() == 1) renderCover(c, pose, buffers, light, overlay);
    }

    private void renderCover(CircuitBE be, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ResourceLocation id = ResourceLocation.tryParse(be.cover);
        if (id == null) return;
        Block b = BuiltInRegistries.BLOCK.get(id);
        BlockState st = b instanceof SlabBlock ? b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM)
                : net.minecraft.world.level.block.Blocks.STONE_SLAB.defaultBlockState();
        Direction s = Direction.values()[be.firstIndex()];
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        switch (s) {
            case UP -> pose.mulPose(Axis.XP.rotationDegrees(180));
            case NORTH -> pose.mulPose(Axis.XP.rotationDegrees(90));
            case SOUTH -> pose.mulPose(Axis.XP.rotationDegrees(-90));
            case WEST -> pose.mulPose(Axis.ZP.rotationDegrees(-90));
            case EAST -> pose.mulPose(Axis.ZP.rotationDegrees(90));
            default -> {}
        }
        pose.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(st, pose, buffers, light, overlay);
        pose.popPose();
    }
}
