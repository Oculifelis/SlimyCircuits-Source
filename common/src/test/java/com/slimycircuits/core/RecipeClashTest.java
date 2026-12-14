package com.slimycircuits.core;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** No two crafting recipes may take the same inputs, or only one of the parts can ever be crafted. */
class RecipeClashTest {
    @Test
    void everyRecipeHasItsOwnInputs() throws Exception {
        Path base = Path.of("src/main/resources/data/slimycircuits");
        Path dir = Files.isDirectory(base.resolve("recipe")) ? base.resolve("recipe") : base.resolve("recipes");
        assertTrue(Files.isDirectory(dir), "recipe folder not found at " + dir.toAbsolutePath());
        Map<String, String> seen = new HashMap<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".json"))::iterator) {
                String s = UnlockTest.withoutConditions(Files.readString(f).replaceAll("\\s", ""));
                int r = s.indexOf("\"result\":");
                if (r < 0) continue;
                int end = s.indexOf('}', r);
                String inputs = s.substring(0, r) + s.substring(end + 1);
                String other = seen.putIfAbsent(inputs, f.getFileName().toString());
                assertNull(other, f.getFileName() + " has the same inputs as " + other);
            }
        }
    }
}
