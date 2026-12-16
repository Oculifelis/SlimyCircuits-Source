package com.slimycircuits.mod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimycircuits.core.CrawlerMoves;
import com.slimycircuits.core.CrawlerParts;
import com.slimycircuits.core.CrawlerRig;
import com.slimycircuits.mod.PasteCrawler;
import com.slimycircuits.mod.SlimyCircuits;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the Paste Crawler: the body cut out, the carried item at its core, then the see-through core and shell. */
public final class CrawlerRenderer extends MobRenderer<PasteCrawler, CrawlerRenderer.Model> {
    public static final ResourceLocation TEXTURE = SlimyCircuits.id("textures/entity/paste_crawler.png");

    public CrawlerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(load(ctx)), 0.25F);
        addLayer(new Inside(this));
    }

    private static CrawlerRig load(EntityRendererProvider.Context ctx) {
        try (Reader in = ctx.getResourceManager().openAsReader(SlimyCircuits.id("citadel/paste_crawler.json"))) {
            return CrawlerRig.read(in);
        } catch (IOException e) {
            throw new UncheckedIOException("paste crawler model", e);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(PasteCrawler e) { return TEXTURE; }

    public static final class Model extends EntityModel<PasteCrawler> {
        final CrawlerRig rig;
        final CrawlerParts body, core, shell;
        CrawlerRig.Pose pose;

        Model(CrawlerRig rig) {
            super(RenderType::entityCutout);
            this.rig = rig;
            this.body = new CrawlerParts(rig, CrawlerRig.BODY);
            this.core = new CrawlerParts(rig, CrawlerRig.CORE);
            this.shell = new CrawlerParts(rig, CrawlerRig.SHELL);
        }

        @Override
        public void setupAnim(PasteCrawler e, float limbSwing, float limbAmount, float age, float headYaw, float headPitch) {
            float pt = age - e.tickCount;
            float walked = e.walkedO + (e.walked - e.walkedO) * pt;
            pose = CrawlerMoves.pose(rig, age, e.act(), age - e.actStart, e.walked - e.walkedO, walked, e.onPaste());
            body.apply(pose);
        }

        @Override
        public void renderToBuffer(PoseStack stack, VertexConsumer buf, int light, int overlay, float r, float g, float b, float a) {
            body.root.render(stack, buf, light, overlay, r, g, b, a);
        }
    }

    /** The item swallowed in the core, then the core, then the shell, each see-through layer drawn over what is inside. */
    static final class Inside extends RenderLayer<PasteCrawler, Model> {
        Inside(RenderLayerParent<PasteCrawler, Model> parent) { super(parent); }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, PasteCrawler e, float limbSwing, float limbAmount,
                           float pt, float age, float headYaw, float headPitch) {
            Model model = getParentModel();
            CrawlerRig.Pose p = model.pose;
            if (e.isInvisible() || p == null) return;
            if (!e.cargo().isEmpty()) {
                Vector3f at = new Vector3f();
                Quaternionf turn = new Quaternionf();
                model.rig.cargo(p, at, turn);
                pose.pushPose();
                pose.translate(at.x, at.y, at.z);
                pose.mulPose(new Quaternionf(turn).rotateZ((float) Math.PI).rotateY((float) Math.PI));
                float size = model.rig.itemPx / 16.0F;
                pose.scale(size, size, size);
                Minecraft.getInstance().getItemRenderer().renderStatic(e.cargo(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                        pose, buffers, e.level(), e.getId());
                pose.popPose();
            }
            int overlay = LivingEntityRenderer.getOverlayCoords(e, 0.0F);
            VertexConsumer buf = buffers.getBuffer(RenderType.entityTranslucentCull(TEXTURE));
            model.core.apply(p);
            model.core.root.render(pose, buf, light, overlay);
            model.shell.apply(p);
            model.shell.root.render(pose, buf, light, overlay);
        }
    }
}
