package com.slimycircuits.mod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slimycircuits.core.CrawlerMoves;
import com.slimycircuits.core.CrawlerParts;
import com.slimycircuits.core.CrawlerRig;
import com.slimycircuits.mod.PasteCrawler;
import com.slimycircuits.mod.SlimyCircuits;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the Paste Crawler: the body cut out, the carried item at its core, then the see-through core and shell. */
public final class CrawlerRenderer extends MobRenderer<PasteCrawler, CrawlerRenderer.State, CrawlerRenderer.Model> {
    public static final Identifier TEXTURE = SlimyCircuits.id("textures/entity/paste_crawler.png");
    private final ItemModelResolver items;

    public CrawlerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(load(ctx)), 0.25F);
        items = ctx.getItemModelResolver();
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
    public Identifier getTextureLocation(State s) { return TEXTURE; }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(PasteCrawler e, State s, float pt) {
        super.extractRenderState(e, s, pt);
        float walked = e.walkedO + (e.walked - e.walkedO) * pt;
        s.pose = CrawlerMoves.pose(model.rig, e.tickCount + pt, e.act(), e.tickCount - e.actStart + pt, e.walked - e.walkedO, walked, e.onPaste());
        if (e.cargo().isEmpty()) s.item.clear();
        else items.updateForNonLiving(s.item, e.cargo(), ItemDisplayContext.FIXED, e);
    }

    public static final class State extends LivingEntityRenderState {
        public CrawlerRig.Pose pose;
        public final ItemStackRenderState item = new ItemStackRenderState();
    }

    public static final class Model extends EntityModel<State> {
        final CrawlerRig rig;
        final CrawlerParts body, core, shell;

        Model(CrawlerRig rig) {
            this(rig, new CrawlerParts(rig, CrawlerRig.BODY));
        }

        private Model(CrawlerRig rig, CrawlerParts body) {
            super(body.root, RenderTypes::entityCutoutCull);
            this.rig = rig;
            this.body = body;
            this.core = new CrawlerParts(rig, CrawlerRig.CORE);
            this.shell = new CrawlerParts(rig, CrawlerRig.SHELL);
        }

        @Override
        public void setupAnim(State s) {
            if (s.pose != null) body.apply(s.pose);
        }
    }

    /** The item swallowed in the core, then the core, then the shell, each see-through layer drawn over what is inside. */
    static final class Inside extends RenderLayer<State, Model> {
        private final RenderType clear = RenderTypes.entityTranslucentCullItemTarget(TEXTURE);

        Inside(RenderLayerParent<State, Model> parent) { super(parent); }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State s, float yRot, float xRot) {
            if (s.isInvisible || s.pose == null) return;
            Model model = getParentModel();
            CrawlerRig.Pose p = s.pose;
            if (!s.item.isEmpty()) {
                Vector3f at = new Vector3f();
                Quaternionf turn = new Quaternionf();
                model.rig.cargo(p, at, turn);
                pose.pushPose();
                pose.translate(at.x, at.y, at.z);
                pose.mulPose(new Matrix4f().rotation(turn).rotateZ((float) Math.PI).rotateY((float) Math.PI));
                float size = model.rig.itemPx / 16.0F;
                pose.scale(size, size, size);
                s.item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            int overlay = LivingEntityRenderer.getOverlayCoords(s, 0.0F);
            collector.order(1).submitCustomGeometry(pose, clear, (at, buf) -> {
                model.core.apply(p);
                model.core.root.render(stack(at), buf, light, overlay);
            });
            collector.order(2).submitCustomGeometry(pose, clear, (at, buf) -> {
                model.shell.apply(p);
                model.shell.root.render(stack(at), buf, light, overlay);
            });
        }

        private static PoseStack stack(PoseStack.Pose at) {
            PoseStack out = new PoseStack();
            out.last().set(at);
            return out;
        }
    }
}
