package com.slimycircuits.core;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Holds up to six faces and an optional slab cover. Saving is done by the per-version subclass. */
public abstract class CircuitBE extends BlockEntity {
    public final Face[] faces = new Face[6];
    /** Registry name of the covering slab block, or null. */
    public String cover;
    /** Game tick on which a creative player cleared this space; nothing drops then. Not saved. */
    public long noDropTick = Long.MIN_VALUE;

    /**
     * Block state flag: true while a face holds a part that runs every tick. The block only hands out a ticker while it
     * is set, so plain paste costs nothing per tick. Saved worlds load with it set and drop it on the first tick.
     */
    public static final BooleanProperty TICKING = BooleanProperty.create("ticking");

    private List<Mesh.Quad> mesh;
    private int meshGeneration;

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
            Face f = Face.load(a, i * Face.LEN).fitSide(i);
            faces[i] = f.kind == Face.NONE ? null : f;
        }
        mesh = null;
    }

    /** Per-side outputs and living part state, saved beside the face records under their own tag. */
    public int[] packExtra() {
        return Face.packExtra(faces);
    }

    /** Call after {@link #unpackFaces}; worlds saved before the side array existed simply have no tag. */
    public void unpackExtra(int[] a) {
        Face.unpackExtra(faces, a);
        mesh = null;
    }

    /** The drawn quads, built once per change instead of every frame. Callers must not change them. */
    public List<Mesh.Quad> quads() {
        int gen = Mesh.generation;
        if (mesh == null || meshGeneration != gen) {
            mesh = Mesh.build(faces);
            meshGeneration = gen;
        }
        return mesh;
    }

    /** Whether any face holds a part that needs the per-tick update. */
    public boolean needsTick() {
        for (Face f : faces) if (f != null && f.isComponent()) return true;
        return false;
    }

    /** Set or clear {@link #TICKING} to match the faces. Changing only this flag keeps the block entity. */
    public void updateTicking() {
        if (level == null || level.isClientSide() || isRemoved()) return;
        BlockState st = level.getBlockState(worldPosition);
        if (st.getBlock() != getBlockState().getBlock() || !st.hasProperty(TICKING)) return;
        boolean want = needsTick();
        if (st.getValue(TICKING) != want) level.setBlock(worldPosition, st.setValue(TICKING, want), 2 | 16);
    }

    /** Mark the chunk for saving without the comparator and neighbour updates {@link #setChanged()} sends. */
    public void markUnsaved() {
        if (level != null) level.blockEntityChanged(worldPosition);
    }

    /** Save, resend to clients and redraw. */
    public void sync() {
        mesh = null;
        updateTicking();
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public void serverTick() {
        if (level == null || level.isClientSide()) return;
        if (!needsTick()) {
            updateTicking();
            return;
        }
        Logic.tick(level, worldPosition, this);
    }
}
