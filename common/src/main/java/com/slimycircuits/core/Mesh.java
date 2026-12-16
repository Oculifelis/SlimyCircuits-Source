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
        /** Lit parts of the face: lit paste, lit torches and lamps, number readouts. Drawn full-bright when glow is on. */
        public boolean glow;
        /** Revealed Ghost Paste: drawn see-through in the hologram colour, never full-bright. */
        public boolean ghost;
        /** The renderer's resolved sprite for {@link #sprite}, filled on first draw. Cleared with the cache on reload. */
        public Object tex;
    }

    /**
     * Bumped whenever something that changes the built quads but not the faces changes: the tint table, a resource
     * reload, the high-contrast option. Cached quads built under an older generation are rebuilt.
     */
    public static volatile int generation;

    /** Plate top height above the support, in blocks. */
    public static final float PLATE = 2f / 16f;
    public static final float TRAIL = 0.5f / 16f;
    /** Height step between paste arms; four steps stay under the strength dots. */
    private static final float ARM_STEP = 0.00025f;

    /** A rectangle of the sprite (texture coords 0..1) drawn at the same place on a face whose "up" is {@code up}. */
    static void add(List<Quad> out, Direction s, Direction up, float h, String sprite, float x0, float y0, float x1, float y1, float[] tint) {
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
            // outward normal of this side in the support frame: (dy, -dx) rotated into world space, made unit length
            float[] o = pt(s, up, h0, k[0] + dy, k[1] - dx);
            float[] c0 = pt(s, up, h0, k[0], k[1]);
            float ox = o[0] - c0[0], oy = o[1] - c0[1], oz = o[2] - c0[2];
            float len = (float) Math.sqrt(ox * ox + oy * oy + oz * oz);
            if (len > 0) {
                ox /= len;
                oy /= len;
                oz /= len;
            }
            quad(out, sideSprite, pt(s, up, h1, k[0], k[1]), pt(s, up, h1, k[2], k[3]), pt(s, up, h0, k[2], k[3]), c0, sideUv,
                    ox, oy, oz, null);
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
        int from = out.size();
        box(out, s, up, PLATE, PLATE + TORCH_H, cx - w, cy - w, cx + w, cy + w, sp, new float[] {0.4375f, 0.4375f, 0.5625f, 0.5625f},
                sp, new float[] {0.4375f, 0.3f, 0.5625f, 0.8f});
        if (on) glowFrom(out, from);
    }

    /** The nine Combination Pad buttons; the last one pressed in a running entry sits lower and red. */
    private static void padButtons(List<Quad> out, Direction s, Direction d, int pressed) {
        float w = 1f / 16f;
        for (int i = 0; i < 9; i++) {
            float cx = Living.PAD_X[i % 3] / 16f, cy = Living.PAD_Y[i / 3] / 16f;
            String sp = NS + (i == pressed ? "combination_button_pressed" : "combination_button");
            box(out, s, d, PLATE, PLATE + (i == pressed ? 0.5f : 1f) / 16f, cx - w, cy - w, cx + w, cy + w, sp, new float[] {0.375f, 0.375f, 0.625f, 0.625f},
                    sp, new float[] {0.375f, 0.4375f, 0.625f, 0.5625f});
        }
    }

    private static void glowFrom(List<Quad> out, int from) {
        for (int i = from; i < out.size(); i++) out.get(i).glow = true;
    }

    /** Fifteen small studs in a row of eight and a row of seven: lit up to the count, the target one marked by a torch-red base. */
    private static void pips(List<Quad> out, Direction s, Direction d, int count, int target) {
        float w = 1f / 32f;
        for (int i = 0; i < 15; i++) {
            int row = i / 8, col = i % 8;
            float cx = (row == 0 ? 0.0625f : 0.125f) + col * 0.125f + 0.03f;
            float cy = 0.18f + row * 0.1f;
            String sp = NS + (i < count ? "torch_on" : "torch_off");
            int from = out.size();
            box(out, s, d, PLATE, PLATE + (i + 1 == target ? 3f : 1.5f) / 16f, cx - w, cy - w, cx + w, cy + w, sp, new float[] {0.4375f, 0.4375f, 0.5625f, 0.5625f},
                    sp, new float[] {0.4375f, 0.4f, 0.5625f, 0.6f});
            if (i < count) glowFrom(out, from);
        }
    }

    /** Resource file with the paste tint for each signal strength; resource packs may replace it. */
    public static final String TINT_FILE = "paste_tint.json";

    private static final int[] DEFAULT_TINTS = {0x81DB53, 0x87E657, 0x96E753, 0xA6E94F, 0xB8EB4B, 0xCCED47, 0xE0EF43, 0xF0EA3F,
            0xF2D73A, 0xF4C136, 0xF6AA31, 0xF8922D, 0xFA7828, 0xFB5D23, 0xFD401E, 0xFF2119};
    private static int[] tints = DEFAULT_TINTS;
    private static boolean strengthDots;
    private static boolean strengthDotsOption;

    /** The high-contrast option from the settings screen: strength dots on paste even without the pack. */
    public static void setStrengthDotsOption(boolean on) {
        if (strengthDotsOption == on) return;
        strengthDotsOption = on;
        generation++;
    }

    public static void loadPasteTints(java.io.Reader in) { loadPasteTints(in, false); }

    public static void loadPasteTints(java.io.Reader in, boolean highContrastPack) {
        resetPasteTints(highContrastPack);
        generation++;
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
        generation++;
    }

    private static void strengthDots(List<Quad> out, Direction support, Direction up, int power) {
        for (int i = 0; i < Math.min(15, power); i++) {
            float x = 0.33f + (i % 4) * 0.095f, y = 0.33f + (i / 4) * 0.095f;
            addUv(out, support, up, TRAIL + 0.0015f, "minecraft:block/white_concrete",
                    x, y, x + 0.065f, y + 0.065f, 0, 0, 1, 1, null);
        }
    }

    /**
     * The 0-15 level of an analog part: one full-face overlay (readout_0 .. readout_15) holding a small framed number
     * panel; everything outside the panel is see-through, so the part's own face shows around it.
     */
    private static void digits(List<Quad> out, Direction s, Direction up, int level) {
        int v = Math.max(0, Math.min(15, level));
        add(out, s, up, PLATE + 0.003f, NS + "readout_" + v, 0, 0, 1, 1, null);
        out.get(out.size() - 1).glow = true;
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
            q.glow = false;
        }
        return out;
    }

    /**
     * Client: true while the player holds paste or the Paste Probe, or wears Signal Goggles. Ghost Paste is drawn only
     * then. Set through {@link #setReveal}, which redraws circuits once per flip.
     */
    private static volatile boolean reveal;

    public static boolean reveal() {
        return reveal;
    }

    public static void setReveal(boolean on) {
        if (reveal == on) return;
        reveal = on;
        generation++;
    }

    /** Number Display overlays: decimal, hex, bar. */
    public static final String[] DISPLAY_MODES = {"dec", "hex", "bar"};

    public static List<Quad> build(Face[] faces) {
        List<Quad> out = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Face f = faces[i];
            if (f == null || f.kind == Face.NONE) continue;
            Direction s = Dirs.D[i];
            Direction fwd = Dirs.plane(s)[0];
            switch (f.kind) {
                case Face.PASTE -> {
                    if (f.isGhost() && !reveal) continue;
                    float[] t = pasteTint(f.power);
                    int from = out.size();
                    boolean glowPaste = f.isGlow();
                    String flecks = NS + (f.power > 0 ? "glow_paste_flecks_" : "glow_paste_flecks_off_");
                    add(out, s, fwd, TRAIL, NS + "paste_dot", 0, 0, 1, 1, t);
                    if (glowPaste) {
                        add(out, s, fwd, TRAIL + ARM_STEP * 0.5f, flecks + "dot", 0, 0, 1, 1, null);
                        out.get(out.size() - 1).glow = f.power > 0;
                    }
                    // Each arm sits a hair above the last so crossing arms never fight for the same depth.
                    int k = 0;
                    for (Direction d : Dirs.plane(s)) {
                        k++;
                        if (!f.hasArm(d)) continue;
                        add(out, s, d, TRAIL + ARM_STEP * k, NS + "paste_arm", 0, 0, 1, 1, t);
                        if (glowPaste) {
                            add(out, s, d, TRAIL + ARM_STEP * (k + 0.5f), flecks + "arm", 0, 0, 1, 1, null);
                            out.get(out.size() - 1).glow = f.power > 0;
                        }
                    }
                    if (f.power > 0 && !f.isGhost()) glowFrom(out, from);
                    if (f.isGhost()) {
                        for (int qi = from; qi < out.size(); qi++) {
                            Quad q = out.get(qi);
                            q.r = GHOST[0];
                            q.g = GHOST[1];
                            q.b = GHOST[2];
                            q.ghost = true;
                        }
                    }
                    if (strengthDots || strengthDotsOption) strengthDots(out, s, fwd, f.power);
                }
                case Face.REPEATER -> {
                    Direction d = Dirs.D[f.facing];
                    boolean on = f.power > 0;
                    slab(out, s, d, on ? "minecraft:block/repeater_on" : "minecraft:block/repeater");
                    add(out, s, d, PLATE + 0.002f, NS + (on ? "rep_on" : "rep_off"), 0, 0, 1, 1, null);
                    out.get(out.size() - 1).glow = on;
                    torchBox(out, s, d, on, 0.5f, 0.8f);
                    torchBox(out, s, d, on, 0.5f, 0.125f + (f.delay - 1) * 0.11f);
                    if (f.locked) box(out, s, d, PLATE, PLATE + 0.03f, 0.125f, 0.4375f, 0.875f, 0.5625f, NS + "lock_bar", FULL, NS + "lock_bar", FULL);
                }
                case Face.COMPARATOR -> {
                    Direction d = Dirs.D[f.facing];
                    boolean on = f.power > 0;
                    slab(out, s, d, on ? "minecraft:block/comparator_on" : "minecraft:block/comparator");
                    add(out, s, d, PLATE + 0.002f, NS + (on ? "cmp_on" : "cmp_off"), 0, 0, 1, 1, null);
                    out.get(out.size() - 1).glow = on;
                    torchBox(out, s, d, on, 0.28f, 0.8f);
                    torchBox(out, s, d, on, 0.72f, 0.8f);
                    torchBox(out, s, d, f.mode == 1, 0.5f, 0.2f);
                }
                default -> {
                    Direction d = Dirs.D[f.facing];
                    boolean on = f.power > 0;
                    Part p = f.partType();
                    if (p == Part.GRAPH_PANEL) {
                        // The frame and the trace depend on neighbours and time, so CircuitBE adds them (see Graph).
                        slab(out, s, Graph.up(s, f), Graph.screenSprite());
                        break;
                    }
                    slab(out, s, d, STONE);
                    if (p == Part.NUMBER_DISPLAY) {
                        // The shown value is kept in count; the part itself gives no output.
                        int v = Math.max(0, Math.min(15, f.count));
                        add(out, s, d, PLATE + 0.002f, NS + "number_display_" + DISPLAY_MODES[Math.floorMod(f.setting, 3)] + "_" + v, 0, 0, 1, 1, null);
                        out.get(out.size() - 1).glow = true;
                        break;
                    }
                    if (p == Part.TINY_LAMP) {
                        int lv = Math.max(0, Math.min(15, f.count));
                        boolean lit = lv > 0;
                        add(out, s, d, PLATE + 0.002f, NS + (lit ? "gate_tiny_lamp_on" : "gate_tiny_lamp_off"), 0, 0, 1, 1, null);
                        String sp = NS + (lit ? "tiny_lamp_on" : "tiny_lamp_off");
                        int from = out.size();
                        box(out, s, d, PLATE, PLATE + 2f / 16f, 6f / 16f, 6f / 16f, 10f / 16f, 10f / 16f, sp, new float[] {6f / 16f, 6f / 16f, 10f / 16f, 10f / 16f},
                                sp, new float[] {6f / 16f, 4f / 16f, 10f / 16f, 6f / 16f});
                        if (lit) {
                            glowFrom(out, from);
                            // Shade by strength: four drawn brightness steps; the block light never changes with it.
                            if (f.setting == 1) {
                                float k = 0.4f + 0.15f * Math.min(4, (lv + 3) / 4);
                                for (int qi = from; qi < out.size(); qi++) {
                                    Quad q = out.get(qi);
                                    q.r *= k;
                                    q.g *= k;
                                    q.b *= k;
                                }
                            }
                        }
                        break;
                    }
                    String art = p == Part.JELLY_JAR ? "gate_jelly_jar_" + Living.jarStage(f.power) : "gate_" + p.art(f.setting) + (on ? "_on" : "_off");
                    add(out, s, d, PLATE + 0.002f, NS + art, 0, 0, 1, 1, null);
                    out.get(out.size() - 1).glow = on;
                    for (int bi = 0; bi < 3; bi++) {
                        float cx = 0.2f + bi * 0.3f;
                        String sp = NS + (on ? "torch_on" : "torch_off");
                        int from = out.size();
                        box(out, s, d, PLATE, PLATE + 2f / 16f, cx - 0.07f, 0.9f, cx + 0.07f, 0.97f, sp, new float[] {0.4375f, 0.4375f, 0.5625f, 0.5625f},
                                sp, new float[] {0.4375f, 0.4f, 0.5625f, 0.6f});
                        if (on) glowFrom(out, from);
                    }
                    if (p == Part.COMBINATION_PAD) padButtons(out, s, d, f.extra[4] - 1);
                    if (p == Part.CROSSOVER) {
                        // The left to right line rides over the base face on a small stone arch.
                        boolean lit = f.out(Dirs.side(s, d, -1)) > 0;
                        String sp = NS + (lit ? "crossover_arch_on" : "crossover_arch_off");
                        int from = out.size();
                        box(out, s, d, PLATE, PLATE + 2f / 16f, 0, 6f / 16f, 1, 10f / 16f, sp, new float[] {0, 6f / 16f, 1, 10f / 16f},
                                sp, new float[] {0, 12f / 16f, 1, 14f / 16f});
                        if (lit) glowFrom(out, from);
                    }
                    if (p == Part.COUNTER) pips(out, s, d, f.count, f.setting + 1);
                    if (p.analog()) digits(out, s, d, f.power);
                }
            }
            // A sealed face carries a small wax blob in its top left corner.
            if (f.owner != null) {
                Direction sealUp = f.isPaste() ? fwd : Dirs.D[f.facing];
                if (f.kind == Face.PART && f.partType() == Part.GRAPH_PANEL) sealUp = Graph.up(s, f);
                add(out, s, sealUp, (f.isPaste() ? TRAIL : PLATE) + 0.006f, NS + "wax_seal", 0, 0, 1, 1, null);
            }
        }
        return out;
    }
}
