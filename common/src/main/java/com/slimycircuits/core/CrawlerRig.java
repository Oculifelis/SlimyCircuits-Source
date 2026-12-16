package com.slimycircuits.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Paste Crawler's parts and moves, read from {@code assets/slimycircuits/citadel/paste_crawler.json}. Parts sit in
 * model pixels (16 a block, y down, front toward -z); a clip's keys add to the rest pose (degrees and pixels) and its
 * scales multiply. Clips blend by weight. Nothing here touches the game, so the client draws from it and checks read it.
 */
public final class CrawlerRig {
    public static final String BODY = "body", CORE = "core", SHELL = "shell";

    /** One box of the model, in pixels, with the sheet corner of its box map and the layer it draws in. */
    public record Box(float x, float y, float z, float w, float h, float d, int u, int v, String layer) {}

    public static final class Bone {
        public final String name;
        public final int parent;
        public final float[] pivot, rot;
        public final List<Box> boxes = new ArrayList<>();

        Bone(String name, int parent, float[] pivot, float[] rot) {
            this.name = name;
            this.parent = parent;
            this.pivot = pivot;
            this.rot = rot;
        }
    }

    private record Track(float[] time, float[] xyz) {
        void add(float at, float weight, float base, float[] out) {
            int n = time.length, hi = 0;
            while (hi < n && time[hi] < at) hi++;
            int a = Math.max(0, hi - 1), b = Math.min(n - 1, hi);
            float f = a == b ? 0.0F : (at - time[a]) / (time[b] - time[a]);
            for (int i = 0; i < 3; i++) out[i] += weight * (xyz[a * 3 + i] + f * (xyz[b * 3 + i] - xyz[a * 3 + i]) - base);
        }
    }

    private record Moves(int bone, Track rot, Track move, Track scale) {}

    public record Clip(float length, boolean loop, Moves[] bones) {}

    /** Where every part is for one frame: turn in radians, place in pixels, scale. */
    public static final class Pose {
        public final float[][] r, m, s;

        Pose(int n) {
            r = new float[n][3];
            m = new float[n][3];
            s = new float[n][3];
        }
    }

    public final List<Bone> bones = new ArrayList<>();
    public final Map<String, Clip> clips = new HashMap<>();
    public final int sheetW, sheetH;
    /** The part the carried item follows, and how wide the item is drawn, in pixels. */
    public final int cargo;
    public final float itemPx;

    public static CrawlerRig read(Reader in) {
        return new CrawlerRig(JsonParser.parseReader(in).getAsJsonObject());
    }

    private CrawlerRig(JsonObject o) {
        float[] sheet = floats(o.get("sheet"));
        sheetW = (int) sheet[0];
        sheetH = (int) sheet[1];
        Map<String, Integer> index = new HashMap<>();
        for (JsonElement e : o.getAsJsonArray("parts")) {
            JsonObject p = e.getAsJsonObject();
            String name = p.get("name").getAsString();
            int parent = p.get("parent").isJsonNull() ? -1 : index.get(p.get("parent").getAsString());
            Bone b = new Bone(name, parent, floats(p.get("pivot")), floats(p.get("rot")));
            for (JsonElement ce : p.getAsJsonArray("cubes")) {
                JsonObject c = ce.getAsJsonObject();
                float[] at = floats(c.get("origin")), size = floats(c.get("size")), uv = floats(c.get("uv"));
                b.boxes.add(new Box(at[0], at[1], at[2], size[0], size[1], size[2], (int) uv[0], (int) uv[1],
                        c.has("layer") ? c.get("layer").getAsString() : BODY));
            }
            index.put(name, bones.size());
            bones.add(b);
        }
        JsonObject item = o.getAsJsonObject("item");
        cargo = index.get(item.get("bone").getAsString());
        itemPx = item.get("size_px").getAsFloat();
        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("clips").entrySet()) {
            JsonObject c = e.getValue().getAsJsonObject();
            List<Moves> moves = new ArrayList<>();
            for (Map.Entry<String, JsonElement> b : c.getAsJsonObject("bones").entrySet()) {
                JsonObject t = b.getValue().getAsJsonObject();
                moves.add(new Moves(index.get(b.getKey()), track(t.get("rot"), (float) (Math.PI / 180.0)), track(t.get("move"), 1.0F),
                        track(t.get("scale"), 1.0F)));
            }
            clips.put(e.getKey(), new Clip(c.get("length").getAsFloat(), c.get("loop").getAsBoolean(), moves.toArray(Moves[]::new)));
        }
    }

    private static float[] floats(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsFloat();
        return out;
    }

    private static Track track(JsonElement e, float unit) {
        if (e == null) return null;
        JsonArray keys = e.getAsJsonArray();
        float[] time = new float[keys.size()], xyz = new float[time.length * 3];
        for (int k = 0; k < time.length; k++) {
            float[] row = floats(keys.get(k));
            time[k] = row[0];
            for (int i = 0; i < 3; i++) xyz[k * 3 + i] = row[i + 1] * unit;
        }
        return new Track(time, xyz);
    }

    public int bone(String name) {
        for (int i = 0; i < bones.size(); i++) if (bones.get(i).name.equals(name)) return i;
        throw new IllegalArgumentException(name);
    }

    /** The rest pose, ready for {@link #play}. */
    public Pose rest() {
        Pose p = new Pose(bones.size());
        for (int i = 0; i < bones.size(); i++) {
            Bone b = bones.get(i);
            for (int k = 0; k < 3; k++) {
                p.r[i][k] = b.rot[k] * (float) (Math.PI / 180.0);
                p.m[i][k] = b.pivot[k];
                p.s[i][k] = 1.0F;
            }
        }
        return p;
    }

    /** Adds a clip at {@code seconds} in, with the given weight. Looping clips wrap, the others hold their last frame. */
    public void play(Pose p, String name, float seconds, float weight) {
        Clip c = clips.get(name);
        if (c == null || weight <= 0.0F) return;
        float t = c.loop ? ((seconds % c.length) + c.length) % c.length : Math.max(0.0F, Math.min(seconds, c.length));
        for (Moves b : c.bones) {
            if (b.rot != null) b.rot.add(t, weight, 0.0F, p.r[b.bone]);
            if (b.move != null) b.move.add(t, weight, 0.0F, p.m[b.bone]);
            if (b.scale != null) b.scale.add(t, weight, 1.0F, p.s[b.bone]);
        }
    }

    public float length(String clip) {
        Clip c = clips.get(clip);
        return c == null ? 0.0F : c.length;
    }

    /**
     * Where the carried item sits, in blocks from the model origin, and its turn: the cargo part's place takes every
     * scale above it into account, its turn leaves the scales out, so a squashed body never flattens the item.
     */
    public void cargo(Pose p, Vector3f at, Quaternionf turn) {
        Matrix4f full = new Matrix4f();
        turn.identity();
        List<Integer> chain = new ArrayList<>();
        for (int i = cargo; i >= 0; i = bones.get(i).parent) chain.add(0, i);
        for (int i : chain) {
            Quaternionf q = new Quaternionf().rotationZYX(p.r[i][2], p.r[i][1], p.r[i][0]);
            full.translate(p.m[i][0] / 16.0F, p.m[i][1] / 16.0F, p.m[i][2] / 16.0F).rotate(q).scale(p.s[i][0], p.s[i][1], p.s[i][2]);
            turn.mul(q);
        }
        full.getTranslation(at);
    }
}
