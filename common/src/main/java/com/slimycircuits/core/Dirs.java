package com.slimycircuits.core;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class Dirs {
    private Dirs() {}

    public static final Direction[] D = Direction.values();

    /** The four directions lying in the plane of a face supported toward {@code support}. */
    public static Direction[] plane(Direction support) {
        Direction[] r = new Direction[4];
        int n = 0;
        for (Direction d : D) if (d.getAxis() != support.getAxis()) r[n++] = d;
        return r;
    }

    /** Side direction of a component: sign +1 is the left side seen from above the face, -1 the right. */
    public static Direction side(Direction support, Direction facing, int sign) {
        // cross(normal pointing out of the face, facing); the face normal points away from the support
        int nx = -support.getStepX(), ny = -support.getStepY(), nz = -support.getStepZ();
        int fx = facing.getStepX(), fy = facing.getStepY(), fz = facing.getStepZ();
        int cx = ny * fz - nz * fy, cy = nz * fx - nx * fz, cz = nx * fy - ny * fx;
        Direction best = Direction.NORTH;
        double bd = -1;
        for (Direction d : Direction.values()) {
            double dot = d.getStepX() * cx * sign + d.getStepY() * cy * sign + d.getStepZ() * cz * sign;
            if (dot > bd) { bd = dot; best = d; }
        }
        return best;
    }

    /** Pick the in-plane direction of a face best matching a vector. */
    public static Direction bestInPlane(Direction support, Vec3 v) {
        Direction best = null;
        double bd = -1e9;
        for (Direction d : plane(support)) {
            double dot = d.getStepX() * v.x + d.getStepY() * v.y + d.getStepZ() * v.z;
            if (dot > bd) {
                bd = dot;
                best = d;
            }
        }
        return best;
    }
}
