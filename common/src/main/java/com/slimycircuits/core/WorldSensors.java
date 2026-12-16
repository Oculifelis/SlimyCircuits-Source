package com.slimycircuits.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Sensor readings that look at the world. */
public final class WorldSensors {
    private WorldSensors() {}

    /** The block state a Block Detector looks for, or null when it has no sample or the block is unknown. */
    public static BlockState sample(Face f) {
        if (f.text.isEmpty()) return null;
        if (!f.text.equals(f.parsedFrom)) {
            f.parsed = Ids.state(f.text);
            f.parsedFrom = f.text;
        }
        return f.parsed instanceof BlockState st ? st : null;
    }

    public static boolean matches(BlockState sample, BlockState seen, boolean exact) {
        return exact ? sample == seen : sample.getBlock() == seen.getBlock();
    }

    private static TagKey<EntityType<?>> proximityIgnores, padIgnores;

    static TagKey<EntityType<?>> proximityIgnores() {
        if (proximityIgnores == null) proximityIgnores = Ids.entityTag("slimycircuits:proximity_ignores");
        return proximityIgnores;
    }

    static TagKey<EntityType<?>> padIgnores() {
        if (padIgnores == null) padIgnores = Ids.entityTag("slimycircuits:pressure_pad_ignores");
        return padIgnores;
    }

    /** Middle of the part's plate, just off its support. */
    public static Vec3 faceCentre(BlockPos pos, int side) {
        Direction sup = Dirs.D[side];
        return Vec3.atCenterOf(pos).add(sup.getStepX() * 0.4, sup.getStepY() * 0.4, sup.getStepZ() * 0.4);
    }

    /** Players (mode 0), mobs (1) or both (2); armor stands and spectators never count. */
    static boolean fits(Entity e, int mode) {
        if (!e.isAlive() || e.isSpectator()) return false;
        return switch (mode) {
            case 0 -> e instanceof Player;
            case 1 -> e instanceof Mob;
            default -> e instanceof Player || e instanceof Mob;
        };
    }

    public static int proximity(Level level, BlockPos pos, int side, int mode, int range) {
        Vec3 c = faceCentre(pos, side);
        AABB box = new AABB(c.x - range, c.y - range, c.z - range, c.x + range, c.y + range, c.z + range);
        double best = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> fits(e, mode) && !Ids.entityIs(e, proximityIgnores()))) {
            best = Math.min(best, e.getBoundingBox().getCenter().distanceTo(c));
        }
        return Sensors.strength(best, range);
    }

    /** The face square, one eighth of a block deep, on the support side. */
    public static AABB padBox(BlockPos pos, int side) {
        Direction sup = Dirs.D[side];
        double x0 = pos.getX(), y0 = pos.getY(), z0 = pos.getZ(), x1 = x0 + 1, y1 = y0 + 1, z1 = z0 + 1;
        double deep = 0.125;
        switch (sup) {
            case DOWN -> y1 = y0 + deep;
            case UP -> y0 = y1 - deep;
            case NORTH -> z1 = z0 + deep;
            case SOUTH -> z0 = z1 - deep;
            case WEST -> x1 = x0 + deep;
            case EAST -> x0 = x1 - deep;
        }
        return new AABB(x0, y0, z0, x1, y1, z1);
    }

    /** Things touching a pad: anything (mode 0), mobs and players (1) or players (2). Up to 15. */
    public static int pad(Level level, BlockPos pos, int side, int mode) {
        int n = 0;
        for (Entity e : level.getEntities((Entity) null, padBox(pos, side), e -> e.isAlive() && !e.isSpectator())) {
            if (Ids.entityIs(e, padIgnores())) continue;
            if (mode == 1 && !(e instanceof Mob || e instanceof Player)) continue;
            if (mode == 2 && !(e instanceof Player)) continue;
            if (++n >= 15) break;
        }
        return n;
    }

    /** Matching dropped items in the part's block space and the block in front: 15 when any (mode 0) or their count. */
    public static int drops(Level level, BlockPos pos, Direction front, String sample, boolean count) {
        AABB box = new AABB(pos).expandTowards(front.getStepX(), front.getStepY(), front.getStepZ());
        int n = 0;
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, box, ItemEntity::isAlive)) {
            if (!sample.isEmpty() && !sample.equals(Ids.id(e.getItem().getItem()))) continue;
            n += e.getItem().getCount();
            if (!count || n >= 15) break;
        }
        return count ? Math.min(15, n) : n > 0 ? 15 : 0;
    }

    /** True when the ray from {@code eye} along {@code look} passes within half a block of {@code c}, ahead of the eye. */
    public static boolean aimsAt(Vec3 eye, Vec3 look, Vec3 c, double range) {
        Vec3 v = c.subtract(eye);
        double d2 = v.lengthSqr();
        if (d2 > range * range) return false;
        double t = v.dot(look);
        return t > 0 && d2 - t * t / look.lengthSqr() <= 0.25;
    }

    /** Players looking straight at the part with nothing in between: 15 when any (mode 0) or their count. */
    public static int glance(Level level, BlockPos pos, int side, int range, boolean count) {
        Vec3 c = faceCentre(pos, side);
        int n = 0;
        for (Player p : level.players()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            Vec3 eye = p.getEyePosition();
            if (!aimsAt(eye, p.getLookAngle(), c, range)) continue;
            BlockHitResult hit = level.clip(new ClipContext(eye, c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(pos)) continue;
            if (++n >= 15 || !count) break;
        }
        return count ? n : n > 0 ? 15 : 0;
    }
}
