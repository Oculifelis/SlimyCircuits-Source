package com.slimycircuits.core;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Holds up to six faces and an optional slab cover. Saving is done by the per-version subclass. */
public abstract class CircuitBE extends BlockEntity {
    public final Face[] faces = new Face[6];
    /** Registry name of the covering slab block, or null. */
    public String cover;
    /** Faces changed and need a solve. */
    public boolean dirty;

    protected CircuitBE(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public Face face(int s) {
        return faces[s];
    }

    public int count() {
        int n = 0;
        for (Face f : faces) if (f != null && f.kind != Face.NONE) n++;
        return n;
    }

    public int firstIndex() {
        for (int i = 0; i < 6; i++) if (faces[i] != null) return i;
        return -1;
    }

    public int[] packFaces() {
        int[] out = new int[6 * Face.LEN];
        for (int i = 0; i < 6; i++) {
            Face f = faces[i];
            int[] a = f == null ? new int[Face.LEN] : f.save();
            System.arraycopy(a, 0, out, i * Face.LEN, Face.LEN);
        }
        return out;
    }

    public void unpackFaces(int[] a) {
        for (int i = 0; i < 6; i++) {
            if (a.length < (i + 1) * Face.LEN) {
                faces[i] = null;
                continue;
            }
            Face f = Face.load(a, i * Face.LEN);
            faces[i] = f.kind == Face.NONE ? null : f;
        }
    }

    /** Per-side outputs and living part state, saved beside the face records under their own tag. */
    public int[] packExtra() {
        return Face.packExtra(faces);
    }

    /** Call after {@link #unpackFaces}; worlds saved before the side array existed simply have no tag. */
    public void unpackExtra(int[] a) {
        Face.unpackExtra(faces, a);
    }

    /** Save, resend to clients and redraw. */
    public void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public void serverTick() {
        if (level == null || level.isClientSide()) return;
        Logic.tick(level, worldPosition, this);
    }
}
