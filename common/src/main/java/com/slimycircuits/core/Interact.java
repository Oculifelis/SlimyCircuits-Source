package com.slimycircuits.core;

import com.slimycircuits.mod.SlimyCircuits;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SlabBlock;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Placing, removing and adjusting faces. Item creation is supplied by the version glue. */
public final class Interact {
    private Interact() {}

    /** Item a face gives back when removed. Set by the registration code. */
    public static Function<Face, ItemStack> DROP;
    /** Item for a cover, given its registry name. Set by the registration code. */
    public static Function<String, ItemStack> COVER_ITEM;
    /** Shows a short line above the hotbar. Set by the registration code. */
    public static BiConsumer<Player, Component> NOTIFY;
    /** Server setting: show a changed part's setting above the hotbar. */
    public static java.util.function.BooleanSupplier ACTIONBAR = () -> true;
    /** New paste also lays the arms that join it to paste next to it (the auto_connect setting). */
    public static java.util.function.BooleanSupplier AUTO_CONNECT = () -> true;

    private static final double THICK = 2.0 / 16.0;
    private static final double CENTRE = 2.5 / 16.0;

    /** Plate box for the face whose support lies in direction s, in block-local coordinates. */
    public static AABB plate(int s) {
        return box(s, THICK);
    }

    /** Box of the given thickness lying against the support in direction s, in block-local coordinates. */
    public static AABB box(int s, double t) {
        return switch (s) {
            case 0 -> new AABB(0, 0, 0, 1, t, 1);
            case 1 -> new AABB(0, 1 - t, 0, 1, 1, 1);
            case 2 -> new AABB(0, 0, 0, 1, 1, t);
            case 3 -> new AABB(0, 0, 1 - t, 1, 1, 1);
            case 4 -> new AABB(0, 0, 0, t, 1, 1);
            default -> new AABB(1 - t, 0, 0, 1, 1, 1);
        };
    }

    /** A saved cover name, or null when edited data left something that is not a block id. */
    public static String cleanCover(String name) {
        return Face.cleanCover(name);
    }

    /** True when a slab cover sits over the single face of this space. */
    public static boolean covered(CircuitBE be) {
        return be != null && be.cover != null && be.count() == 1 && be.firstIndex() >= 0;
    }

    /** Half-block box of a slab cover, against the support of the covered face. */
    public static VoxelShape coverShape(CircuitBE be) {
        return Shapes.create(box(be.firstIndex(), 0.5));
    }

    /** What entities bump into: the slab of a cover, nothing for bare paste and parts. */
    public static VoxelShape collision(CircuitBE be) {
        return covered(be) ? coverShape(be) : Shapes.empty();
    }

    public static VoxelShape shape(CircuitBE be) {
        if (covered(be)) return coverShape(be);
        VoxelShape out = Shapes.empty();
        for (int i = 0; i < 6; i++) {
            if (be.face(i) != null) out = Shapes.or(out, Shapes.create(plate(i)));
        }
        return out.isEmpty() ? Shapes.create(plate(0)) : out;
    }

    private static boolean sturdy(Level level, BlockPos pos, Direction support) {
        BlockPos sp = pos.relative(support);
        // An unloaded support is not a missing one: keep the face until its chunk is back.
        if (!level.hasChunkAt(sp)) return true;
        BlockState st = level.getBlockState(sp);
        return st.isFaceSturdy(level, sp, support.getOpposite());
    }

    /** Arm mask from a local hit position on a face, or 0 for the centre. */
    private static int armFor(Direction support, Vec3 local, boolean sneak) {
        Direction best = null;
        double bd = -1;
        for (Direction d : Dirs.plane(support)) {
            double off = (local.x - 0.5) * d.getStepX() + (local.y - 0.5) * d.getStepY() + (local.z - 0.5) * d.getStepZ();
            if (off > bd) {
                bd = off;
                best = d;
            }
        }
        if (best == null || bd < CENTRE) return sneak ? -1 : 0;
        int mask = 1 << best.ordinal();
        if (sneak) mask |= 1 << best.getOpposite().ordinal();
        return mask;
    }

    private static int allArms(Direction support) {
        int m = 0;
        for (Direction d : Dirs.plane(support)) m |= 1 << d.ordinal();
        return m;
    }

    private static boolean isCircuit(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() == Circuits.BLOCK;
    }

    /** Choose the target space and support for a click. Returns {pos, supportOrdinal} or null. */
    private static Object[] target(Level level, BlockPos clicked, Direction face, Vec3 hit) {
        if (isCircuit(level, clicked)) {
            CircuitBE be = Circuits.at(level, clicked);
            if (be == null) return null;
            Direction wanted = face.getOpposite();
            if (be.face(wanted.ordinal()) == null && sturdy(level, clicked, wanted)) return new Object[] {clicked, wanted.ordinal()};
            // choose the plate nearest the hit
            Vec3 local = hit.subtract(clicked.getX(), clicked.getY(), clicked.getZ());
            int best = -1;
            double bd = 1e9;
            for (int i = 0; i < 6; i++) {
                if (be.face(i) == null) continue;
                AABB b = plate(i);
                double dx = Math.max(Math.max(b.minX - local.x, 0), local.x - b.maxX);
                double dy = Math.max(Math.max(b.minY - local.y, 0), local.y - b.maxY);
                double dz = Math.max(Math.max(b.minZ - local.z, 0), local.z - b.maxZ);
                double d = dx * dx + dy * dy + dz * dz;
                if (d < bd) {
                    bd = d;
                    best = i;
                }
            }
            return best < 0 ? null : new Object[] {clicked, best};
        }
        BlockPos pos = clicked.relative(face);
        Direction support = face.getOpposite();
        if (!isCircuit(level, pos) && !level.getBlockState(pos).isAir()) return null;
        if (!sturdy(level, pos, support)) return null;
        return new Object[] {pos, support.ordinal()};
    }

    private static CircuitBE ensure(Level level, BlockPos pos) {
        if (!isCircuit(level, pos)) {
            if (!level.getBlockState(pos).isAir()) return null;
            level.setBlock(pos, Circuits.BLOCK.defaultBlockState(), 3);
        }
        return Circuits.at(level, pos);
    }

    private static void finish(Level level, BlockPos pos, CircuitBE be) {
        be.sync();
        Net.solveAround(level, pos);
        level.updateNeighborsAt(pos, Circuits.BLOCK);
    }

    private static void cleanup(Level level, BlockPos pos, CircuitBE be) {
        if (be.count() == 0 && isCircuit(level, pos)) level.removeBlock(pos, false);
    }

    /** Place or extend paste. Returns the paste used (0 when nothing changed). */
    public static int placePaste(Level level, Player pl, BlockPos clicked, Direction face, Vec3 hit, int avail) {
        Preview plan = preview(level, pl, clicked, face, hit, Face.PASTE, 0, avail);
        if (plan == null || ensure(level, plan.pos) == null) return 0;
        int paid = 0;
        java.util.List<CircuitBE> changed = new java.util.ArrayList<>();
        for (var entry : plan.pieces.entrySet()) {
            CircuitBE be = Circuits.at(level, entry.getKey());
            if (be == null || be.cover != null) continue;
            for (int side = 0; side < 6; side++) {
                Face addition = entry.getValue()[side];
                if (addition == null) continue;
                Face old = be.face(side);
                if (old == null) {
                    if (!entry.getKey().equals(plan.pos) || side != plan.mainSide) continue;
                    be.faces[side] = addition;
                    paid += addition.pasteAmount();
                } else if (old.isPaste()) {
                    int arms = addition.arms & ~old.arms;
                    if (old.paidCentre()) old.aux = 1;
                    old.arms |= arms;
                    paid += Integer.bitCount(arms);
                }
            }
            changed.add(be);
        }
        for (CircuitBE be : changed) be.sync();
        Net.solveAround(level, plan.pos);
        for (CircuitBE be : changed) level.updateNeighborsAt(be.getBlockPos(), Circuits.BLOCK);
        return paid;
    }

    /** A hit on the neighbour block's face lies on the plane of the new support; shift it to the middle band. */
    private static Vec3 centreFallback(Vec3 local, Direction sup) {
        double x = local.x, y = local.y, z = local.z;
        // coordinates along the support axis are irrelevant to armFor, which only reads in-plane offsets
        if (sup.getAxis() == Direction.Axis.X) x = 0.5;
        if (sup.getAxis() == Direction.Axis.Y) y = 0.5;
        if (sup.getAxis() == Direction.Axis.Z) z = 0.5;
        return new Vec3(((x % 1) + 1) % 1, ((y % 1) + 1) % 1, ((z % 1) + 1) % 1);
    }

    /** kind is REPEATER, COMPARATOR or PART; part is the Part ordinal when kind is PART. */
    public static boolean placeComponent(Level level, Player pl, BlockPos clicked, Direction face, Vec3 hit, int kind, int part) {
        Object[] t = target(level, clicked, face, hit);
        if (t == null) return false;
        BlockPos pos = (BlockPos) t[0];
        int s = (Integer) t[1];
        CircuitBE existing = Circuits.at(level, pos);
        if (existing != null && (existing.face(s) != null || existing.cover != null)) return false;
        Direction sup = Dirs.D[s];
        Direction front = Dirs.bestInPlane(sup, pl.getLookAngle());
        if (front == null) return false;
        CircuitBE be = ensure(level, pos);
        if (be == null) return false;
        Face f = new Face();
        f.kind = kind;
        f.part = part;
        f.facing = front.ordinal();
        f.start = level.getGameTime();
        be.faces[s] = f;
        finish(level, pos, be);
        return true;
    }

    /** What a click would place, for the hologram preview. Never changes the level. */
    public static final class Preview {
        public final BlockPos pos;
        public final Face[] faces = new Face[6];
        private final java.util.Map<BlockPos, Face[]> pieces = new java.util.LinkedHashMap<>();
        private int pasteCost;
        private int mainSide;

        public java.util.List<Mesh.Quad> quads() {
            java.util.List<Mesh.Quad> all = new java.util.ArrayList<>();
            for (var entry : pieces.entrySet()) {
                java.util.List<Mesh.Quad> quads = Mesh.ghost(entry.getValue());
                BlockPos offset = entry.getKey().subtract(pos);
                for (Mesh.Quad quad : quads) {
                    for (int i = 0; i < quad.p.length; i += 3) {
                        quad.p[i] += offset.getX();
                        quad.p[i + 1] += offset.getY();
                        quad.p[i + 2] += offset.getZ();
                    }
                }
                all.addAll(quads);
            }
            return all;
        }

        Preview(BlockPos pos) {
            this.pos = pos;
            pieces.put(pos, faces);
        }
    }

    /**
     * The piece a right click with this item would add, or null when the click would do nothing. Follows placePaste and placeComponent.
     * kind is Face.PASTE, REPEATER, COMPARATOR or PART; avail is the paste the player can spend.
     */
    public static Preview preview(Level level, Player pl, BlockPos clicked, Direction face, Vec3 hit, int kind, int part, int avail) {
        Object[] t = target(level, clicked, face, hit);
        if (t == null) return null;
        BlockPos pos = (BlockPos) t[0];
        int s = (Integer) t[1];
        Direction sup = Dirs.D[s];
        CircuitBE existing = Circuits.at(level, pos);
        if (existing != null && existing.cover != null) return null;
        Face cur = existing == null ? null : existing.face(s);
        Preview out = new Preview(pos);
        if (kind == Face.PASTE) {
            Vec3 local = hit.subtract(pos.getX(), pos.getY(), pos.getZ());
            if (!isCircuit(level, clicked)) local = centreFallback(local, sup);
            int arms = armFor(sup, local, pl.isShiftKeyDown());
            if (arms == -1) arms = allArms(sup);
            if (cur != null && !cur.isPaste()) return null;
            int added = cur == null ? arms : arms & ~cur.arms;
            if (cur != null && added == 0) return null;
            Face change = Face.paste();
            change.arms = added;
            out.mainSide = s;
            out.faces[s] = change;
            out.pasteCost = cur == null ? Math.max(1, Integer.bitCount(added)) : Integer.bitCount(added);
            boolean joins = AUTO_CONNECT.getAsBoolean();
            for (Direction edge : Dirs.plane(sup)) {
                if (!joins || !change.hasArm(edge)) continue;
                BlockPos across = pos.relative(edge);
                join(level, out, across, sup, edge.getOpposite());
                join(level, out, pos, edge, sup);
                if (level.hasChunkAt(across) && !level.getBlockState(across).isCollisionShapeFullBlock(level, across)) {
                    join(level, out, pos.relative(sup).relative(edge), edge.getOpposite(), sup.getOpposite());
                }
            }
            if (out.pasteCost <= avail) return out;
            // Not enough paste for the joins: lay just the new arms, the neighbours can be joined later.
            int own = cur == null ? Math.max(1, Integer.bitCount(added)) : Integer.bitCount(added);
            if (own > avail) return null;
            Preview bare = new Preview(pos);
            bare.mainSide = s;
            bare.faces[s] = change;
            bare.pasteCost = own;
            return bare;
        }
        if (cur != null) return null;
        Direction front = Dirs.bestInPlane(sup, pl.getLookAngle());
        if (front == null) return null;
        Face f = new Face();
        f.kind = kind;
        f.part = part;
        f.facing = front.ordinal();
        if (kind == Face.REPEATER) f.delay = 1;
        out.faces[s] = f;
        return out;
    }

    private static void join(Level level, Preview plan, BlockPos pos, Direction support, Direction edge) {
        CircuitBE be = Circuits.at(level, pos);
        if (be == null || be.cover != null) return;
        int s = support.ordinal();
        Face existing = be.face(s);
        if (existing == null || !existing.isPaste() || existing.hasArm(edge)) return;
        Face[] faces = plan.pieces.computeIfAbsent(pos, ignored -> new Face[6]);
        if (faces[s] == null) faces[s] = Face.paste();
        if (!faces[s].hasArm(edge)) {
            faces[s].arms |= 1 << edge.ordinal();
            plan.pasteCost++;
        }
    }

    private static final TagKey<Block> EXCLUDED_COVERS =
            TagKey.create(Registries.BLOCK, SlimyCircuits.id("excluded_slab_covers"));

    public static boolean acceptsCover(Block block) {
        return block instanceof SlabBlock && !block.defaultBlockState().is(EXCLUDED_COVERS);
    }

    /** Set or clear a slab cover on a space with exactly one face. */
    public static boolean setCover(Level level, BlockPos pos, String name) {
        if (COVER_ITEM == null || !(COVER_ITEM.apply(name).getItem() instanceof BlockItem item) || !acceptsCover(item.getBlock())) return false;
        CircuitBE be = Circuits.at(level, pos);
        if (be == null || be.count() != 1 || be.cover != null) return false;
        be.cover = name;
        finish(level, pos, be);
        return true;
    }

    private static int pick(CircuitBE be, BlockPos pos, Vec3 from, Vec3 to) {
        int best = -1;
        double bd = 1e18;
        for (int i = 0; i < 6; i++) {
            if (be.face(i) == null) continue;
            Optional<Vec3> r = plate(i).move(pos).clip(from, to);
            if (r.isPresent()) {
                double d = r.get().distanceToSqr(from);
                if (d < bd) {
                    bd = d;
                    best = i;
                }
            }
        }
        return best;
    }

    private static void give(Level level, BlockPos pos, ItemStack st) {
        if (st != null && !st.isEmpty()) Block.popResource(level, pos, st);
    }

    /** Remove the cover, an arm, or the face under the cursor. */
    public static boolean remove(Level level, Player pl, BlockPos pos, Vec3 from, Vec3 to, boolean drop) {
        CircuitBE be = Circuits.at(level, pos);
        if (be == null) return false;
        if (be.cover != null) {
            if (drop && COVER_ITEM != null) give(level, pos, COVER_ITEM.apply(be.cover));
            be.cover = null;
            finish(level, pos, be);
            return true;
        }
        int s = pick(be, pos, from, to);
        if (s < 0) s = be.firstIndex();
        if (s < 0) return false;
        Face f = be.faces[s];
        boolean whole = true;
        Face given = f;
        if (f.isPaste() && f.arms != 0) {
            Optional<Vec3> r = plate(s).move(pos).clip(from, to);
            Vec3 local = r.map(v -> v.subtract(pos.getX(), pos.getY(), pos.getZ())).orElse(new Vec3(0.5, 0.5, 0.5));
            int mask = armFor(Dirs.D[s], local, pl.isShiftKeyDown());
            if (mask == -1) mask = f.arms;
            mask &= f.arms;
            if (mask != 0) {
                boolean centre = f.paidCentre();
                whole = false;
                given = Face.paste();
                given.arms = mask;
                f.arms &= ~mask;
                if (f.arms == 0 && !centre) whole = true;
            }
        }
        if (whole) be.faces[s] = null;
        if (drop && DROP != null) give(level, pos, DROP.apply(given));
        be.sync();
        cleanup(level, pos, be);
        Net.solveAround(level, pos);
        level.updateNeighborsAt(pos, Circuits.BLOCK);
        for (Direction d : Dirs.D) level.updateNeighborsAt(pos.relative(d), Circuits.BLOCK);
        return true;
    }

    /** Right click with an empty hand: cycle the setting of the face under the cursor. Sneaking steps it back. */
    public static boolean use(Level level, Player pl, BlockPos pos, Vec3 from, Vec3 to) {
        CircuitBE be = Circuits.at(level, pos);
        if (be == null || be.cover != null) return false;
        int s = pick(be, pos, from, to);
        if (s < 0) return false;
        Face f = be.faces[s];
        boolean sneak = pl.isShiftKeyDown();
        Part part = f.kind == Face.PART ? f.partType() : null;
        CircuitTimings t = CircuitTimings.of(level);
        boolean changed = false;
        if (f.kind == Face.REPEATER) {
            f.delay = sneak ? (f.delay + 2) % 4 + 1 : f.delay % 4 + 1;
            changed = true;
        } else if (f.kind == Face.COMPARATOR) {
            f.mode = 1 - f.mode;
            changed = true;
        } else if (sneak && (part == Part.SLOW_OOZE || part == Part.TRIPLE_OOZE)) {
            // Sneak-use nudges the orbit instead of changing the pace.
            f.setD(0, f.getD(0) + Living.OOZE_NUDGE);
            be.setChanged();
            click(level, pos, true);
            return true;
        } else if (sneak && part == Part.SEGMENT_DRIP) {
            // Sneak-use steps the segment's time; plain use picks ramp, hold or step.
            f.delay = f.delay % 4 + 1;
            changed = true;
        } else if (sneak && part == Part.ANALOG_MATH) {
            // Sneak-use picks the operation; plain use picks math, invert or cut. Stored one higher so 0 keeps the pack default.
            f.count = (Logic.analogOp(f, t) + 1) % Living.ANALOG_OPS.length + 1;
            changed = true;
        } else if (sneak && part == Part.SPLIT_GEL) {
            // Sneak-use turns the percent dial; plain use flips invert.
            int idx = f.count > 0 ? Math.floorMod(f.count - 1, t.splitDial.length) : -1;
            for (int i = 0; idx < 0 && i < t.splitDial.length; i++) if (t.splitDial[i] == t.splitPercent) idx = i;
            f.count = (idx + 1) % t.splitDial.length + 1;
            changed = true;
        } else if (part != null && part.hasSetting()) {
            int choices = t.settingCount(part);
            f.setting = Math.floorMod(Math.floorMod(f.setting, choices) + (sneak ? -1 : 1), choices);
            f.start = level.getGameTime();
            changed = true;
            if (part == Part.LICHEN_TILE) {
                // One rule per patch: the whole connected patch follows the tile that was clicked.
                for (BlockPos q : Logic.lichenPatch(level, pos, s, t.lichenLimit())) {
                    CircuitBE other = Circuits.at(level, q);
                    if (other == null || other == be) continue;
                    other.face(s).setting = f.setting;
                    other.sync();
                }
            }
        }
        if (changed) {
            f.pending = -1;
            be.sync();
            level.updateNeighborsAt(pos, Circuits.BLOCK);
            click(level, pos, sneak);
            Component readout = CircuitInfo.setting(f, s, t);
            if (readout != null && NOTIFY != null && ACTIONBAR.getAsBoolean()) NOTIFY.accept(pl, CircuitInfo.name(f).copy().append(" · ").append(readout));
        }
        return changed;
    }

    /** A quiet click for a changed setting, a little lower when stepping back. */
    private static void click(Level level, BlockPos pos, boolean back) {
        level.playSound(null, pos, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, CLICK_VOLUME, back ? 0.5F : 0.6F);
    }

    /** Volume of the setting click, well under the vanilla comparator's. */
    public static final float CLICK_VOLUME = 0.25F;

    /** Drop every face whose support is gone. Returns true when the space emptied. */
    /** After the block is gone: wake the pieces around its neighbours too, so paste wrapped over an edge re-solves. */
    public static void afterRemoved(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        for (Direction d : Dirs.D) level.updateNeighborsAt(pos.relative(d), Circuits.BLOCK);
    }

    public static boolean checkSupport(Level level, BlockPos pos) {
        CircuitBE be = Circuits.at(level, pos);
        if (be == null) return false;
        int dropped = 0;
        BlockPos dropPos = pos;
        for (int i = 0; i < 6; i++) {
            Face f = be.faces[i];
            if (f == null) continue;
            if (!sturdy(level, pos, Dirs.D[i])) {
                be.faces[i] = null;
                dropPos = pos.relative(Dirs.D[i]);
                if (DROP != null) RefundPile.drop(level, dropPos, DROP.apply(f));
                dropped |= 1 << i;
            }
        }
        if (dropped == 0) return false;
        if (be.count() == 0) {
            if (be.cover != null && COVER_ITEM != null) RefundPile.drop(level, dropPos, COVER_ITEM.apply(be.cover));
            be.cover = null;
            // Removing the block updates its neighbours, and afterRemoved wakes the paste around them.
            level.removeBlock(pos, false);
            return true;
        }
        be.sync();
        Net.solveAround(level, pos);
        // The faces that fell may have been powering blocks beside them or the block they lay on: tell those blocks.
        level.updateNeighborsAt(pos, Circuits.BLOCK);
        for (int i = 0; i < 6; i++) {
            if ((dropped & 1 << i) != 0) level.updateNeighborsAt(pos.relative(Dirs.D[i]), Circuits.BLOCK);
        }
        return false;
    }

    /** Give back everything when the block is replaced by something else. */
    public static void dropAll(Level level, BlockPos pos, CircuitBE be) {
        // A creative player broke or built over the space this tick: clear it without drops, as vanilla does.
        boolean give = be.noDropTick != level.getGameTime();
        for (int i = 0; i < 6; i++) {
            Face f = be.faces[i];
            if (give && f != null && DROP != null) RefundPile.drop(level, pos, DROP.apply(f));
            be.faces[i] = null;
        }
        if (give && be.cover != null && COVER_ITEM != null) RefundPile.drop(level, pos, COVER_ITEM.apply(be.cover));
        be.cover = null;
    }

    /** Mark the space as cleared by a creative player this tick, so {@link #dropAll} gives nothing back. */
    public static void creativeClear(Level level, BlockPos pos, Player player) {
        if (player == null || !player.getAbilities().instabuild) return;
        CircuitBE be = Circuits.at(level, pos);
        if (be != null) be.noDropTick = level.getGameTime();
    }
}
