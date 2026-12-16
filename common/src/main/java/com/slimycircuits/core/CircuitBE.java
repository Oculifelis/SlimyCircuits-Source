package com.slimycircuits.core;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Holds up to six faces and an optional slab cover. Saving is done by the per-version subclass. */
public abstract class CircuitBE extends BlockEntity implements Drawn {
    public final Face[] faces = new Face[6];
    /** Registry name of the covering slab block, or null. */
    public String cover;
    /** Game tick on which a creative player cleared this space; nothing drops then. Not saved. */
    public long noDropTick = Long.MIN_VALUE;
    /** Set when a neighbour changed since the last tick, so detectors look again. Not saved. */
    public boolean nudged = true;

    /**
     * Block state flag: true while a face holds a part that runs every tick. The block only hands out a ticker while it
     * is set, so plain paste costs nothing per tick. Saved worlds load with it set and drop it on the first tick.
     */
    public static final BooleanProperty TICKING = BooleanProperty.create("ticking");

    /**
     * Block light given off by Tiny Lamps and powered Glow Paste: the highest any face asks for. Only on and off
     * changes move it, at most once per {@code light_change_ticks}, and never with neighbour updates, so light can
     * never feed back into a circuit.
     */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
    /** Server setting {@code glow_block_light}: off keeps Glow Paste lit in look only. */
    public static java.util.function.BooleanSupplier GLOW_BLOCK_LIGHT = () -> true;
    /** Game tick of the last light change here. Not saved. */
    private long lightChanged = Long.MIN_VALUE / 2;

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

    /** Remembered text of every face, one line per side; empty when no face has any. */
    public String packTexts() {
        StringBuilder b = new StringBuilder();
        boolean any = false;
        for (int i = 0; i < 6; i++) {
            String t = faces[i] == null ? "" : faces[i].text.replace('\n', ' ');
            any |= !t.isEmpty();
            if (i > 0) b.append('\n');
            b.append(t);
        }
        return any ? b.toString() : "";
    }

    /** Call after {@link #unpackFaces}. Text longer than a block id with its state is dropped. */
    public void unpackTexts(String s) {
        String[] lines = s == null ? new String[0] : s.split("\n", -1);
        for (int i = 0; i < 6; i++) {
            if (faces[i] == null) continue;
            String t = i < lines.length ? lines[i] : "";
            faces[i].text = t.length() > 256 ? "" : t;
        }
    }

    /** Wax seal owners, four ints per side; null when no face is sealed. */
    public int[] packOwners() {
        int[] out = new int[24];
        boolean any = false;
        for (int i = 0; i < 6; i++) {
            java.util.UUID u = faces[i] == null ? null : faces[i].owner;
            if (u == null) continue;
            any = true;
            long hi = u.getMostSignificantBits(), lo = u.getLeastSignificantBits();
            out[i * 4] = (int) (hi >> 32);
            out[i * 4 + 1] = (int) hi;
            out[i * 4 + 2] = (int) (lo >> 32);
            out[i * 4 + 3] = (int) lo;
        }
        return any ? out : null;
    }

    /** Call after {@link #unpackFaces}; a missing or short array leaves faces unsealed. */
    public void unpackOwners(int[] a) {
        for (int i = 0; i < 6; i++) {
            if (faces[i] == null) continue;
            faces[i].owner = null;
            if (a == null || a.length < (i + 1) * 4) continue;
            long hi = (long) a[i * 4] << 32 | (a[i * 4 + 1] & 0xFFFFFFFFL);
            long lo = (long) a[i * 4 + 2] << 32 | (a[i * 4 + 3] & 0xFFFFFFFFL);
            if (hi != 0 || lo != 0) faces[i].owner = new java.util.UUID(hi, lo);
        }
    }

    /** The drawn quads, built once per change instead of every frame. Callers must not change them. */
    public List<Mesh.Quad> quads() {
        int gen = Mesh.generation;
        if (mesh == null || meshGeneration != gen) {
            mesh = Mesh.build(faces);
            meshGeneration = gen;
            withGraph = null;
        }
        if (!Graph.any(this) || level == null) return mesh;
        // Graph Panels scroll, so their part of the drawing is rebuilt at most once per game tick.
        long now = level.getGameTime();
        if (withGraph == null || graphTick != now) {
            List<Mesh.Quad> all = new java.util.ArrayList<>(mesh);
            all.addAll(Graph.overlay(this));
            withGraph = all;
            graphTick = now;
        }
        return withGraph;
    }

    private List<Mesh.Quad> withGraph;
    private long graphTick = Long.MIN_VALUE;

    /** Whether any face holds a part that needs the per-tick update. */
    public boolean needsTick() {
        for (Face f : faces) if (f != null && f.isComponent()) return true;
        return false;
    }

    /** The block light the faces ask for right now. */
    public int wantLight() {
        if (level == null) return 0;
        CircuitTimings t = CircuitTimings.of(level);
        int want = 0;
        for (Face f : faces) {
            if (f == null) continue;
            if (f.kind == Face.PART && f.part == Part.TINY_LAMP.ordinal() && f.count > 0) want = Math.max(want, t.lampLight);
            else if (f.isGlow() && f.power > 0 && GLOW_BLOCK_LIGHT.getAsBoolean()) want = Math.max(want, t.glowPasteLight);
        }
        return want;
    }

    /** The light to set now: the wanted light once the debounce allows, else the current one and a tick to look again. */
    private int nextLight(BlockState st) {
        int cur = st.getValue(LIGHT), want = wantLight();
        if (want == cur) return cur;
        long now = level.getGameTime();
        int gap = CircuitTimings.of(level).lightChangeTicks;
        if (now - lightChanged >= gap) {
            lightChanged = now;
            return want;
        }
        level.scheduleTick(worldPosition, getBlockState().getBlock(), (int) (lightChanged + gap - now));
        return cur;
    }

    /**
     * Set {@link #TICKING} and {@link #LIGHT} to match the faces. Changing only these keeps the block entity; the
     * update goes to clients only, with no neighbour or comparator updates.
     */
    public void updateTicking() {
        if (level == null || level.isClientSide() || isRemoved()) return;
        BlockState st = level.getBlockState(worldPosition);
        if (st.getBlock() != getBlockState().getBlock() || !st.hasProperty(TICKING)) return;
        BlockState next = st;
        boolean want = needsTick();
        if (st.getValue(TICKING) != want) next = next.setValue(TICKING, want);
        if (st.hasProperty(LIGHT)) {
            int light = nextLight(st);
            if (light != st.getValue(LIGHT)) next = next.setValue(LIGHT, light);
        }
        if (next != st) level.setBlock(worldPosition, next, 2 | 16);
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
