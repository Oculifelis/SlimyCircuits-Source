package com.slimycircuits.mod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.Mesh;
import com.slimycircuits.mod.CircuitEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public class CircuitRenderer implements BlockEntityRenderer<CircuitEntity, CircuitRenderer.State> {
    private static final int FULL_BRIGHT = 0xF000F0;

    public static final class State extends BlockEntityRenderState {
        public List<Mesh.Quad> quads = new ArrayList<>();
        public String cover;
        public int coverSide;
    }

    /** Renderers are rebuilt on every resource reload, so the paste tint table is read here. */
    public CircuitRenderer(BlockEntityRendererProvider.Context ctx) {
        com.slimycircuits.core.FundLink.applyClient();
        boolean contrast = Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains("high_contrast");
        var res = Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("slimycircuits", Mesh.TINT_FILE));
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

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CircuitEntity be, State state, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, camera, crumbling);
        state.quads = be.quads();
        state.cover = be.cover != null && be.count() == 1 ? be.cover : null;
        state.coverSide = be.firstIndex();
    }

    /** The quad's block atlas sprite, looked up once and kept on the quad until the mesh is rebuilt. */
    private static TextureAtlasSprite sprite(Mesh.Quad q) {
        if (q.tex instanceof TextureAtlasSprite sp) return sp;
        TextureAtlasSprite sp = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(Identifier.parse(q.sprite));
        q.tex = sp;
        return sp;
    }

    /** Both windings of each quad, so a face reads from either side of a thin layer. */
    private static void put(PoseStack.Pose m, VertexConsumer vc, List<Mesh.Quad> quads, boolean glow, boolean glowing, int light) {
        for (Mesh.Quad q : quads) {
            if (glow && q.glow != glowing) continue;
            TextureAtlasSprite sp = sprite(q);
            for (int pass = 0; pass < 2; pass++) {
                for (int k = 0; k < 4; k++) {
                    int i = pass == 0 ? k : 3 - k;
                    vc.addVertex(m, q.p[i * 3], q.p[i * 3 + 1], q.p[i * 3 + 2])
                            .setColor(q.r, q.g, q.b, 1f)
                            .setUv(sp.getU(q.uv[i * 2]), sp.getV(q.uv[i * 2 + 1]))
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light)
                            .setNormal(m, q.nx * (1 - 2 * pass), q.ny * (1 - 2 * pass), q.nz * (1 - 2 * pass));
                }
            }
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        List<Mesh.Quad> quads = state.quads;
        if (!quads.isEmpty()) {
            // Every sprite is on the block atlas, so the whole block goes out as one draw (two with the glow setting on).
            boolean glow = com.slimycircuits.core.FundLink.glow() && quads.stream().anyMatch(q -> q.glow);
            int light = state.lightCoords;
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS),
                    (PoseStack.Pose m, VertexConsumer vc) -> put(m, vc, quads, glow, false, light));
            if (glow) {
                collector.submitCustomGeometry(pose, com.fundamentum.client.Emissive.solid(TextureAtlas.LOCATION_BLOCKS),
                        (PoseStack.Pose m, VertexConsumer vc) -> put(m, vc, quads, true, true, FULL_BRIGHT));
            }
        }
        if (state.cover != null) submitCover(state, pose, collector);
    }

    /** The slab cover: the slab's own block model as a bottom slab, turned to lie on the supported side. */
    private void submitCover(State state, PoseStack pose, SubmitNodeCollector collector) {
        Identifier id = Identifier.tryParse(state.cover);
        if (id == null) return;
        Block b = BuiltInRegistries.BLOCK.getValue(id);
        BlockState st = b instanceof SlabBlock ? b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM)
                : Blocks.STONE_SLAB.defaultBlockState();
        Direction s = Direction.values()[state.coverSide];
        List<BlockStateModelPart> parts = new ArrayList<>();
        Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(st).collectParts(RandomSource.create(42L), parts);
        if (parts.isEmpty()) return;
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
        collector.submitBlockModel(pose, Sheets.cutoutBlockItemSheet(), parts, new int[0], state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
