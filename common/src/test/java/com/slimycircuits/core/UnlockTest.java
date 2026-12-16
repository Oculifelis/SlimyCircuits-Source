package com.slimycircuits.core;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Every recipe has an unlock that rewards that recipe and asks only for items the recipe uses, and every item an
 * unlock or advancement names from this mod exists.
 */
class UnlockTest {
    private static final Pattern ID = Pattern.compile("\"([a-z0-9_.-]+:[a-z0-9_/.-]+)\"");
    private static final Path BASE = Path.of("src/main/resources/data/slimycircuits");

    private static Set<String> ownItems() {
        Set<String> s = new HashSet<>();
        for (Part p : Part.values()) s.add("slimycircuits:" + p.id);
        for (String x : new String[] {"redstone_paste", "sticky_repeater", "sticky_comparator", "hold_switch", "mix_block", "galton_gel", "pager", "glow_paste", "ghost_paste", "signal_meter", "paste_probe", "signal_goggles"}) {
            s.add("slimycircuits:" + x);
        }
        return s;
    }

    private static Set<String> ids(String text) {
        Set<String> out = new LinkedHashSet<>();
        Matcher m = ID.matcher(text);
        while (m.find()) out.add(m.group(1));
        return out;
    }

    private static Path dir(String a, String b) {
        return Files.isDirectory(BASE.resolve(a)) ? BASE.resolve(a) : BASE.resolve(b);
    }

    @Test
    void everyRecipeHasAWorkingUnlock() throws Exception {
        Path recipes = dir("recipe", "recipes");
        Path unlocks = dir("advancement", "advancements").resolve("recipes");
        assertTrue(Files.isDirectory(recipes), "recipe folder not found at " + recipes.toAbsolutePath());
        Set<String> own = ownItems();
        int n = 0;
        try (Stream<Path> files = Files.list(recipes)) {
            for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".json"))::iterator) {
                String name = f.getFileName().toString().replace(".json", "");
                String id = "slimycircuits:" + name;
                String raw = Files.readString(f).replaceAll("\\s", "");
                String recipe = withoutConditions(raw);
                int r = recipe.indexOf("\"result\":");
                assertTrue(r > 0, name + " has no result");
                Set<String> inputs = ids(recipe.substring(0, r));
                inputs.remove("minecraft:crafting_shapeless");
                inputs.remove("minecraft:crafting_shaped");
                for (String i : inputs) if (i.startsWith("slimycircuits:")) assertTrue(own.contains(i), name + " uses unknown item " + i);
                assertTrue(own.contains(id), "recipe " + name + " makes an unknown item");

                Path u = unlocks.resolve(name + ".json");
                assertTrue(Files.exists(u), name + " has no unlock at " + u);
                String advRaw = Files.readString(u).replaceAll("\\s", "");
                String adv = withoutConditions(advRaw);
                // an item that can be switched off loads its recipe and unlock only while it exists
                boolean core = id.equals("slimycircuits:redstone_paste") || id.equals("slimycircuits:sticky_repeater")
                        || id.equals("slimycircuits:sticky_comparator");
                String need = "item_exists\",\"item\":\"" + id + "\"";
                String need26 = "\"registry\":\"minecraft:item\",\"value\":\"" + id + "\"";
                assertEquals(!core, raw.contains(need) || raw.contains(need26), name + " recipe load condition");
                assertEquals(!core, advRaw.contains(need) || advRaw.contains(need26), name + " unlock load condition");
                int inv = adv.indexOf("\"minecraft:inventory_changed\"");
                int unl = adv.indexOf("\"minecraft:recipe_unlocked\"");
                int rew = adv.indexOf("\"rewards\"");
                assertTrue(inv >= 0 && unl >= 0 && rew >= 0, name + " unlock lacks a trigger or reward");
                String invPart = inv < unl ? adv.substring(inv, unl) : adv.substring(inv, rew);
                Set<String> held = ids(invPart);
                held.remove("minecraft:inventory_changed");
                assertFalse(held.isEmpty(), name + " unlock asks for no items");
                for (String h : held) assertTrue(inputs.contains(h), name + " unlock asks for " + h + ", which the recipe does not use");
                assertTrue(ids(adv.substring(unl)).contains(id), name + " unlock does not name its own recipe");
                assertTrue(ids(adv.substring(rew)).contains(id), name + " unlock does not reward its own recipe");
                n++;
            }
        }
        assertEquals(own.size(), n, "every item should have exactly one recipe");
    }

    /** Drops the load conditions, which name items without using them. */
    static String withoutConditions(String json) {
        return json.replaceAll(",\"(neoforge:)?conditions\":\\[[^\\]]*\\]", "");
    }

    @Test
    void advancementsNameRealItems() throws Exception {
        Path main = dir("advancement", "advancements").resolve("main");
        assertTrue(Files.isDirectory(main), "no advancements at " + main.toAbsolutePath());
        Set<String> own = ownItems();
        Set<String> names = new HashSet<>();
        try (Stream<Path> files = Files.list(main)) {
            for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".json"))::iterator) {
                names.add("slimycircuits:main/" + f.getFileName().toString().replace(".json", ""));
            }
        }
        assertTrue(names.contains("slimycircuits:main/root"));
        for (String a : names) {
            String text = Files.readString(main.resolve(a.substring("slimycircuits:main/".length()) + ".json"));
            for (String i : ids(text)) {
                if (!i.startsWith("slimycircuits:")) continue;
                assertTrue(own.contains(i) || names.contains(i), a + " names unknown id " + i);
            }
        }
    }
}
