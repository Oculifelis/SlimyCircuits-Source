package com.slimycircuits.checks;

import net.minecraft.server.level.ServerLevel;

/** Sets the weather for the detector checks; the call moved between game versions. */
final class TestWeather {
    private TestWeather() {}

    static void set(ServerLevel level, int clear, int rain, boolean raining, boolean thundering) {
        level.getServer().setWeatherParameters(clear, rain, raining, thundering);
    }
}
