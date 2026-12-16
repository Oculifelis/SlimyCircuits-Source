package com.slimycircuits.core;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * One draw layer of the Paste Crawler as game model parts: the whole part tree, holding only the boxes of that layer,
 * so the cutout body and the two see-through layers can be drawn apart and in order. Client only.
 */
public final class CrawlerParts {
    /** The model's root holder; draw this. */
    public final ModelPart root;
    private final ModelPart[] parts;

    public CrawlerParts(CrawlerRig rig, String layer) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition[] defs = new PartDefinition[rig.bones.size()];
        String[][] paths = new String[defs.length][];
        for (int i = 0; i < defs.length; i++) {
            CrawlerRig.Bone b = rig.bones.get(i);
            CubeListBuilder cubes = CubeListBuilder.create();
            for (CrawlerRig.Box x : b.boxes) {
                if (x.layer().equals(layer)) cubes.texOffs(x.u(), x.v()).addBox(x.x(), x.y(), x.z(), x.w(), x.h(), x.d());
            }
            PartDefinition parent = b.parent < 0 ? mesh.getRoot() : defs[b.parent];
            float d = (float) (Math.PI / 180.0);
            defs[i] = parent.addOrReplaceChild(b.name, cubes,
                    PartPose.offsetAndRotation(b.pivot[0], b.pivot[1], b.pivot[2], b.rot[0] * d, b.rot[1] * d, b.rot[2] * d));
            String[] up = b.parent < 0 ? new String[0] : paths[b.parent];
            paths[i] = java.util.Arrays.copyOf(up, up.length + 1);
            paths[i][up.length] = b.name;
        }
        root = LayerDefinition.create(mesh, rig.sheetW, rig.sheetH).bakeRoot();
        parts = new ModelPart[defs.length];
        for (int i = 0; i < defs.length; i++) {
            ModelPart p = root;
            for (String n : paths[i]) p = p.getChild(n);
            parts[i] = p;
        }
    }

    /** Puts every part where the pose says. */
    public void apply(CrawlerRig.Pose pose) {
        for (int i = 0; i < parts.length; i++) {
            ModelPart p = parts[i];
            p.setPos(pose.m[i][0], pose.m[i][1], pose.m[i][2]);
            p.xRot = pose.r[i][0];
            p.yRot = pose.r[i][1];
            p.zRot = pose.r[i][2];
            p.xScale = pose.s[i][0];
            p.yScale = pose.s[i][1];
            p.zScale = pose.s[i][2];
            p.visible = true;
        }
    }
}
