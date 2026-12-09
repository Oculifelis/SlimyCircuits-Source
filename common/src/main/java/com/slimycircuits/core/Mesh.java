package com.slimycircuits.core;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;

/** Builds the flat quads that draw a Surface Circuit. Version glue turns each quad into vertices. */
public final class Mesh {
    private Mesh() {}

    public static final String NS = "slimycircuits:block/";
    public static final String STONE = "minecraft:block/smooth_stone";

    public static final class Quad {
        public String sprite;
        /** Four corners, xyz each, in block space. Corner order follows texture (0,0), (1,0), (1,1), (0,1) of the cropped rect. */
        public final float[] p = new float[12];
        public final float[] uv = new float[8];
        public float r = 1, g = 1, b = 1;
        public float nx, ny, nz;
    }

    /** Plate top height above the support, in blocks. */
    public static final float PLATE = 2f / 16f;
    public static final float TRAIL = 0.5f / 16f;

    /** A rectangle of the sprite (texture coords 0..1) drawn at the same place on a face whose "up" is {@code up}. */
    private static void add(List<Quad> out, Direction s, Direction up, float h, String sprite, float x0, float y0, float x1, float y1, float[] tint) {
        addUv(out, s, up, h, sprite, x0, y0, x1, y1, x0, y0, x1, y1, tint);
    }

    private static void addUv(List<Quad> out, Direction s, Direction up, float h, String sprite, float x0, float y0, float x1, float y1,
            float u0, float v0, float u1, float v1, float[] tint) {
        float nx = -s.getStepX(), ny = -s.getStepY(), nz = -s.getStepZ();
        float ux = up.getStepX(), uy = up.getStepY(), uz = up.getStepZ();
        // right = up x normal
        float rx = uy * nz - uz * ny, ry = uz * nx - ux * nz, rz = ux * ny - uy * nx;
        float cx = 0.5f + s.getStepX() * (0.5f - h), cy = 0.5f + s.getStepY() * (0.5f - h), cz = 0.5f + s.getStepZ() * (0.5f - h);
        float[][] c = {{x0, y0}, {x1, y0}, {x1, y1}, {x0, y1}};
        float[][] t4 = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
        Quad q = new Quad();
        q.sprite = sprite;
        for (int i = 0; i < 4; i++) {
            float tx = c[i][0] - 0.5f, ty = c[i][1] - 0.5f;
            q.p[i * 3] = cx + rx * tx - ux * ty;
            q.p[i * 3 + 1] = cy + ry * tx - uy * ty;
            q.p[i * 3 + 2] = cz + rz * tx - uz * ty;
            q.uv[i * 2] = t4[i][0];
            q.uv[i * 2 + 1] = t4[i][1];
        }
        q.nx = nx;
        q.ny = ny;
        q.nz = nz;
        if (tint != null) {
            q.r = tint[0];
            q.g = tint[1];
            q.b = tint[2];
        }
        out.add(q);
    }


    /** World position of local (x, y) at height h above the support; same frame as addUv. */
    private static float[] pt(Direction s, Direction up, float h, float x, float y) {
        float nx = -s.getStepX(), ny = -s.getStepY(), nz = -s.getStepZ();
        float ux = up.getStepX(), uy = up.getStepY(), uz = up.getStepZ();
        float rx = uy * nz - uz * ny, ry = uz * nx - ux * nz, rz = ux * ny - uy * nx;
        float tx = x - 0.5f, ty = y - 0.5f;
        return new float[] {0.5f + s.getStepX() * (0.5f - h) + rx * tx - ux * ty,
                0.5f + s.getStepY() * (0.5f - h) + ry * tx - uy * ty,
                0.5f + s.getStepZ() * (0.5f - h) + rz * tx - uz * ty};
    }

    private static void quad(List<Quad> out, String sprite, float[] a, float[] b, float[] c, float[] d, float[] uv, float nx, float ny, float nz, float[] tint) {
        Quad q = new Quad();
        q.sprite = sprite;
        System.arraycopy(a, 0, q.p, 0, 3);
        System.arraycopy(b, 0, q.p, 3, 3);
        System.arraycopy(c, 0, q.p, 6, 3);
        System.arraycopy(d, 0, q.p, 9, 3);
        q.uv[0] = uv[0]; q.uv[1] = uv[1];
        q.uv[2] = uv[2]; q.uv[3] = uv[1];
        q.uv[4] = uv[2]; q.uv[5] = uv[3];
        q.uv[6] = uv[0]; q.uv[7] = uv[3];
        q.nx = nx; q.ny = ny; q.nz = nz;
        if (tint != null) { q.r = tint[0]; q.g = tint[1]; q.b = tint[2]; }
        out.add(q);
    }

    /**
     * A solid box standing on the support between heights h0 and h1 with footprint x0..x1, y0..y1. The top uses topUv of topSprite,
     * the four sides use sideUv of sideSprite. Each quad is drawn from both sides by the renderers, so winding does not matter.
     */
    private static void box(List<Quad> out, Direction s, Direction up, float h0, float h1, float x0, float y0, float x1, float y1,
            String topSprite, float[] topUv, String sideSprite, float[] sideUv) {
        float nx = -s.getStepX(), ny = -s.getStepY(), nz = -s.getStepZ();
        quad(out, topSprite, pt(s, up, h1, x0, y0), pt(s, up, h1, x1, y0), pt(s, up, h1, x1, y1), pt(s, up, h1, x0, y1), topUv, nx, ny, nz, null);
        float[][] e = {{x0, y0, x1, y0}, {x1, y0, x1, y1}, {x1, y1, x0, y1}, {x0, y1, x0, y0}};
        for (float[] k : e) {
            float dx = k[2] - k[0], dy = k[3] - k[1];
            // outward normal of this side in the support frame: (dy, -dx) rotated into world space
            float[] o = pt(s, up, h0, k[0] + dy, k[1] - dx);
            float[] c0 = pt(s, up, h0, k[0], k[1]);
            quad(out, sideSprite, pt(s, up, h1, k[0], k[1]), pt(s, up, h1, k[2], k[3]), pt(s, up, h0, k[2], k[3]), c0, sideUv,
                    o[0] - c0[0], o[1] - c0[1], o[2] - c0[2], null);
        }
    }

    private static final float[] FULL = {0, 0, 1, 1};
    private static final float[] SLAB_SIDE = {0, 0.875f, 1, 1};

    private static void slab(List<Quad> out, Direction s, Direction up, String top) {
        box(out, s, up, 0, PLATE, 0, 0, 1, 1, top, FULL, STONE, SLAB_SIDE);
    }

    private static final float TORCH_H = 4f / 16f;

    private static void torchBox(List<Quad> out, Direction s, Direction up, boolean on, float cx, float cy) {
        String sp = NS + (on ? "torch_on" : "torch_off");
        float w = 1f / 16f;
        box(out, s, up, PLATE, PLATE + TORCH_H, cx - w, cy - w, cx + w, cy + w, sp, new float[] {0.4375f, 0.4375f, 0.5625f, 0.5625f},
                sp, new float[] {0.4375f, 0.3f, 0.5625f, 0.8f});
    }

    /** Fifteen small studs in a row of eight and a row of seven: lit up to the count, the target one marked by a torch-red base. */
    private static void pips(List<Quad> out, Direction s, Direction d, int count, int target) {
        float w = 1f / 32f;
        for (int i = 0; i < 15; i++) {
            int row = i / 8, col = i % 8;
            float cx = (row == 0 ? 0.0625f : 0.125f) + col * (row == 0 ? 0.125f : 0.125f) + 0.03f;
            float cy = 0.18f + row * 0.1f;
            String sp = NS + (i < count ? "torch_on" : "torch_off");
            box(out, s, d, PLATE, PLATE + (i + 1 == target ? 3f : 1.5f) / 16f, cx - w, cy - w, cx + w, cy + w, sp, new float[] {0.4375f, 0.4375f, 0.5625f, 0.5625f},
                    sp, new float[] {0.4375f, 0.4f, 0.5625f, 0.6f});
        }
    }

    /** Resource file with the paste tint for each signal strength; resource packs may replace it. */
    public static final String TINT_FILE = "paste_tint.json";

    private static final int[] DEFAULT_TINTS = {0x81DB53, 0x87E657, 0x96E753, 0xA6E94F, 0xB8EB4B, 0xCCED47, 0xE0EF43, 0xF0EA3F,
            0xF2D73A, 0xF4C136, 0xF6AA31, 0xF8922D, 0xFA7828, 0xFB5D23, 0xFD401E, 0xFF2119};
    private static int[] tints = DEFAULT_TINTS;
    private static boolean strengthDots;

    public static void loadPasteTints(java.io.Reader in) { loadPasteTints(in, false); }

    public static void loadPasteTints(java.io.Reader in, boolean highContrastPack) {
        resetPasteTints(highContrastPack);
        try {
            var config = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
            if (config.has("high_contrast")) strengthDots |= config.get("high_contrast").getAsBoolean();
            if (!config.has("colors")) return;
            var colors = config.getAsJsonArray("colors");
            int[] palette = DEFAULT_TINTS.clone();
            for (int i = 0; i < Math.min(palette.length, colors.size()); i++) {
                String color = colors.get(i).getAsString().trim();
                if (color.startsWith("#")) color = color.substring(1);
                palette[i] = Integer.parseInt(color, 16) & 0xFFFFFF;
            }
            tints = palette;
        } catch (RuntimeException ignored) {
            tints = DEFAULT_TINTS;
        }
    }

    public static void resetPasteTints() { resetPasteTints(false); }

    public static void resetPasteTints(boolean highContrastPack) {
        tints = DEFAULT_TINTS;
        strengthDots = highContrastPack;
    }

    private static void strengthDots(List<Quad> out, Direction support, Direction up, int power) {
        for (int i = 0; i < Math.min(15, power); i++) {
            float x = 0.33f + (i % 4) * 0.095f, y = 0.33f + (i / 4) * 0.095f;
            addUv(out, support, up, TRAIL + 0.0015f, "minecraft:block/white_concrete",
                    x, y, x + 0.065f, y + 0.065f, 0, 0, 1, 1, null);
        }
    }

    /** Rows of a 3x5 font, top row first, three bits each with the left column high. */
    private static final int[][] FONT = {
            {7, 5, 5, 5, 7}, {2, 6, 2, 2, 7}, {7, 1, 7, 4, 7}, {7, 1, 7, 1, 7}, {5, 5, 7, 1, 1},
            {7, 4, 7, 1, 7}, {7, 4, 7, 5, 7}, {7, 1, 1, 1, 1}, {7, 5, 7, 5, 7}, {7, 5, 7, 1, 7}};
    private static final float DIGIT_PX = 0.03f;
    private static final float[] DIGIT_RED = {1f, 0.15f, 0.1f};

    /** The 0-15 level of an analog part as small red digits in a dark window on the plate. */
    private static void digits(List<Quad> out, Direction s, Direction up, int level) {
        int v = Math.max(0, Math.min(15, level));
        float x0 = 0.365f, y0 = 0.3f;
        addUv(out, s, up, PLATE + 0.003f, "minecraft:block/black_concrete", x0, y0, x0 + 9 * DIGIT_PX, y0 + 7 * DIGIT_PX, 0, 0, 1, 1, null);
        if (v >= 10) {
            digit(out, s, up, 1, x0 + DIGIT_PX, y0 + DIGIT_PX);
            digit(out, s, up, v - 10, x0 + 5 * DIGIT_PX, y0 + DIGIT_PX);
        } else digit(out, s, up, v, x0 + 3 * DIGIT_PX, y0 + DIGIT_PX);
    }

    private static void digit(List<Quad> out, Direction s, Direction up, int n, float x, float y) {
        int[] rows = FONT[n];
        for (int r = 0; r < 5; r++) {
            for (int c = 0; c < 3; c++) {
                if ((rows[r] >> (2 - c) & 1) == 0) continue;
                float px = x + c * DIGIT_PX, py = y + r * DIGIT_PX;
                addUv(out, s, up, PLATE + 0.004f, "minecraft:block/white_concrete", px, py, px + DIGIT_PX, py + DIGIT_PX, 0, 0, 1, 1, DIGIT_RED);
            }
        }
    }

    public static float[] pasteTint(int power) {
        int c = tints[Math.max(0, Math.min(15, power))];
        return new float[] {(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f};
    }

    public static List<Quad> build(CircuitBE be) {
        return build(be.faces);
    }

    /** Hologram colour for previews: a see-through slime green. */
    public static final float[] GHOST = {0.45f, 1f, 0.4f, 0.55f};

    /** The quads of a placement preview, recoloured slime green. */
    public static List<Quad> ghost(Face[] faces) {
        List<Quad> out = build(faces);
        for (Quad q : out) {
            boolean paste = q.sprite.endsWith("paste_dot") || q.sprite.endsWith("paste_arm");
            float k = paste ? 1f : 0.85f;
            q.r = GHOST[0] * k;
            q.g = GHOST[1] * k;
            q.b = GHOST[2] * k;
        }
        return out;
    }

    public static List<Quad> build(Face[] faces) {
        List<Quad> out = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Face f = faces[i];
            if (f == null || f.kind == Face.NONE) continue;
            Direction s = Dirs.D[i];
            Direction fwd = Dirs.plane(s)[0];
            switch (f.kind) {
                case Face.PASTE -> {
                    float[] t = pasteTint(f.power);
                    add(out, s, fwd, TRAIL, NS + "paste_dot", 0, 0, 1, 1, t);
                    for (Direction d : Dirs.plane(s)) {
                        if (f.hasArm(d)) add(out, s, d, TRAIL, NS + "paste_arm", 0, 0, 1, 1, t);
                    }
                    if (strengthDots) strengthDots(out, s, fwd, f.power);
                }
                case Face.REPEATER -> {
                    Direction d = Dirs.D[f.facing];
                    boolean on = f.power > 0;
                    slab(out, s, d, on ? "minecraft:block/repeater_on" : "minecraft:block/repeater");
                    add(out, s, d, PLATE + 0.002f, NS + (on ? "rep_on" : "rep_off"), 0, 0, 1, 1, null);
                    torchBox(out, s, d, on, 0.5f, 0.8f);
                    torchBox(out, s, d, on, 0.5f, 0.125f + (f.delay - 1) * 0.11f);
                    if (f.locked) box(out, s, d, PLATE, PLATE + 0.03f, 0.125f, 0.4375f, 0.875f, 0.5625f, NS + "lock_bar", FULL, NS + "lock_bar", FULL);
                }
                case Face.COMPARATOR -> {
                    Direction d = Dirs.D[f.facing];
                    boolean on = f.power > 0;
                    slab(out, s, d, on ? "minecraft:block/comparator_on" : "minecraft:block/comparator");
                    add(out, s, d, PLATE + 0.002f, NS + (on ? "cmp_on" : "cmp_off"), 0, 0, 1, 1, null);
                    torchBox(out, s, d, false, 0.28f, 0.8f);
                    torchBox(out, s, d, false, 0.72f, 0.8f);
                    torchBox(out, s, d, f.mode == 1, 0.5f, 0.2f);
                }
                default -> {
                    Direction d = Dirs.D[f.facing];
                    boolean on = f.power > 0;
                    Part p = f.partType();
                    slab(out, s, d, STONE);
                    add(out, s, d, PLATE + 0.002f, NS + "gate_" + p.art + (on ? "_on" : "_off"), 0, 0, 1, 1, null);
                    for (int bi = 0; bi < 3; bi++) {
                        float cx = 0.2f + bi * 0.3f;
                        String sp = NS + (on ? "torch_on" : "torch_off");
                        box(out, s, d, PLATE, PLATE + 2f / 16f, cx - 0.07f, 0.9f, cx + 0.07f, 0.97f, sp, new float[] {0.4375f, 0.4375f, 0.5625f, 0.5625f},
                                sp, new float[] {0.4375f, 0.4f, 0.5625f, 0.6f});
                    }
                    if (p == Part.COUNTER) pips(out, s, d, f.count, f.setting + 1);
                    if (p.analog()) digits(out, s, d, f.power);
                }
            }
        }
        return out;
    }
}
