package com.slimycircuits.core;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Client-only extra geometry drawn each frame on top of the world: the Paste Probe's traced network and the Signal
 * Goggles' strength labels. Each version's preview renderer draws the pieces with the hologram code.
 */
public final class Overlay {
    private Overlay() {}

    /** Quads in block space, drawn at {@code pos}. */
    public record Piece(BlockPos pos, List<Mesh.Quad> quads) {}

    /** One strength label: where it floats (world space) and the number. */
    public record Label(double x, double y, double z, int value) {}

    /** True for a head item that shows strength labels. Set per version. */
    public static Predicate<ItemStack> GOGGLES = st -> false;
    /** Most labels drawn at once; the nearest win. */
    public static final int MAX_LABELS = 128;
    /** Ticks between two label scans. */
    public static final int SCAN_TICKS = 10;
    private static final float LABEL_HALF = 0.16f;
    private static final float LABEL_LIFT = 0.32f;

    private static List<Label> labels = List.of();
    private static long nextScan;
    private static WeakReference<Level> scanLevel = new WeakReference<>(null);
    @SuppressWarnings("unchecked")
    private static final List<Mesh.Quad>[] OUTLINES = new List[6];
    private static int outlineGen = -1;

    public static boolean wearsGoggles(Player p) {
        return GOGGLES.test(p.getItemBySlot(EquipmentSlot.HEAD));
    }

    /** Everything to draw this frame, seen from the camera at (cx, cy, cz). */
    public static List<Piece> collect(Level level, Player player, double cx, double cy, double cz) {
        List<Piece> out = new ArrayList<>();
        List<Circuits.Spot> traced = Probe.shown(level);
        if (!traced.isEmpty()) {
            if (outlineGen != Mesh.generation) {
                for (int s = 0; s < 6; s++) OUTLINES[s] = Probe.outline(s);
                outlineGen = Mesh.generation;
            }
            for (Circuits.Spot sp : traced) out.add(new Piece(sp.pos(), OUTLINES[sp.side()]));
        }
        if (wearsGoggles(player)) {
            long now = level.getGameTime();
            if (scanLevel.get() != level || now >= nextScan || now < nextScan - SCAN_TICKS) {
                if (scanLevel.get() != level) scanLevel = new WeakReference<>(level);
                nextScan = now + SCAN_TICKS;
                labels = scan(level, player.blockPosition(), FundLink.gogglesRange(), FundLink.gogglesVanilla(), cx, cy, cz);
            }
            for (Label l : labels) {
                BlockPos at = BlockPos.containing(l.x, l.y, l.z);
                out.add(new Piece(at, List.of(label(l, at, cx, cy, cz))));
            }
        } else if (!labels.isEmpty()) {
            labels = List.of();
        }
        return out;
    }

    /** Labels for every circuit face (and vanilla dust when asked) within {@code range} blocks, nearest first. */
    public static List<Label> scan(Level level, BlockPos centre, int range, boolean vanilla, double cx, double cy, double cz) {
        List<Label> found = new ArrayList<>();
        int r2 = range * range;
        for (int chx = (centre.getX() - range) >> 4; chx <= (centre.getX() + range) >> 4; chx++) {
            for (int chz = (centre.getZ() - range) >> 4; chz <= (centre.getZ() + range) >> 4; chz++) {
                if (!level.hasChunk(chx, chz)) continue;
                LevelChunk chunk = level.getChunk(chx, chz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof CircuitBE c)) continue;
                    BlockPos p = be.getBlockPos();
                    if (p.distSqr(centre) > r2) continue;
                    for (int s = 0; s < 6; s++) {
                        Face f = c.face(s);
                        if (f == null || (!f.isPaste() && f.power <= 0)) continue;
                        if (f.isPaste() && f.isGhost() && !FundLink.ghostReveal()) continue;
                        Direction d = Dirs.D[s];
                        double lift = 0.5 - LABEL_LIFT;
                        found.add(new Label(p.getX() + 0.5 + d.getStepX() * lift, p.getY() + 0.5 + d.getStepY() * lift,
                                p.getZ() + 0.5 + d.getStepZ() * lift, f.power));
                    }
                }
                if (vanilla) scanDust(found, chunk, centre, range, r2);
            }
        }
        return Nearest.pick(found, l -> sq(l.x - cx) + sq(l.y - cy) + sq(l.z - cz), MAX_LABELS);
    }

    private static void scanDust(List<Label> found, LevelChunk chunk, BlockPos centre, int range, int r2) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        int minX = Math.max(x0, centre.getX() - range), maxX = Math.min(x0 + 15, centre.getX() + range);
        int minZ = Math.max(z0, centre.getZ() - range), maxZ = Math.min(z0 + 15, centre.getZ() + range);
        var sections = chunk.getSections();
        int first = Math.max(0, chunk.getSectionIndex(centre.getY() - range));
        int last = Math.min(sections.length - 1, chunk.getSectionIndex(centre.getY() + range));
        for (int i = first; i <= last; i++) {
            var section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(st -> Net.WIRE_POWER.applyAsInt(st) >= 0)) continue;
            int y0 = chunk.getSectionYFromSectionIndex(i) << 4;
            int minY = Math.max(y0, centre.getY() - range), maxY = Math.min(y0 + 15, centre.getY() + range);
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    for (int x = minX; x <= maxX; x++) {
                        int dx = x - centre.getX(), dy = y - centre.getY(), dz = z - centre.getZ();
                        if (dx * dx + dy * dy + dz * dz > r2) continue;
                        BlockState st = section.getBlockState(x - x0, y - y0, z - z0);
                        int wire = Net.WIRE_POWER.applyAsInt(st);
                        if (wire >= 0) found.add(new Label(x + 0.5, y + LABEL_LIFT, z + 0.5, wire));
                    }
                }
            }
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    /** A number card that turns to face the camera, in the block space of {@code at}. */
    private static Mesh.Quad label(Label l, BlockPos at, double cx, double cy, double cz) {
        float x = (float) (l.x - at.getX()), y = (float) (l.y - at.getY()), z = (float) (l.z - at.getZ());
        double vx = cx - l.x, vz = cz - l.z;
        double len = Math.sqrt(vx * vx + vz * vz);
        if (len < 1e-4) {
            vx = 0;
            vz = 1;
            len = 1;
        }
        float nx = (float) (vx / len), nz = (float) (vz / len);
        // the viewer's right, looking from the camera toward the label
        float rx = nz * LABEL_HALF, rz = -nx * LABEL_HALF;
        float h = LABEL_HALF;
        Mesh.Quad q = new Mesh.Quad();
        q.sprite = Mesh.NS + "number_display_dec_" + Math.max(0, Math.min(15, l.value));
        float[][] c = {{x - rx, y + h, z - rz}, {x + rx, y + h, z + rz}, {x + rx, y - h, z + rz}, {x - rx, y - h, z - rz}};
        float[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        for (int i = 0; i < 4; i++) {
            q.p[i * 3] = c[i][0];
            q.p[i * 3 + 1] = c[i][1];
            q.p[i * 3 + 2] = c[i][2];
            q.uv[i * 2] = uv[i][0];
            q.uv[i * 2 + 1] = uv[i][1];
        }
        q.nx = nx;
        q.nz = nz;
        q.glow = true;
        return q;
    }
}
