package com.slimycircuits.checks;

import com.slimycircuits.mod.SlimyCircuits;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("slimycircuits_checks")
public final class CircuitGameTests {
    public CircuitGameTests(IEventBus bus) {
        Map<String, Consumer<GameTestHelper>> checks = new LinkedHashMap<>();
        Map<String, Integer> ticks = new HashMap<>();
        Map<String, String> batches = new HashMap<>();
        checks.put("auto_connect", h -> QolChecks.autoConnect(h, h.makeMockPlayer(GameType.SURVIVAL)));
        checks.put("face_overlay", QolChecks::overlay);
        checks.put("high_contrast", QolChecks::highContrast);
        checks.put("full_refund", h -> QolChecks.fullRefund(h, h.makeMockPlayer(GameType.SURVIVAL)));
        checks.put("nlc_gap_gel", NlcChecks::gapGel);
        checks.put("nlc_ooze", NlcChecks::ooze);
        checks.put("nlc_lichen", NlcChecks::lichen);
        checks.put("nlc_old_save", NlcChecks26::oldSave);
        checks.put("nlc_hold_switch", NlcChecks26::holdSwitch);
        checks.put("nlc_and_gate", NlcChecks::andGate);
        checks.put("nlc_or_gate", NlcChecks::orGate);
        checks.put("nlc_xor_gate", NlcChecks::xorGate);
        checks.put("nlc_nand_gate", NlcChecks::nandGate);
        checks.put("nlc_nor_gate", NlcChecks::norGate);
        checks.put("nlc_xnor_gate", NlcChecks::xnorGate);
        checks.put("nlc_not_gate", NlcChecks::notGate);
        checks.put("nlc_sr_latch", NlcChecks::srLatch);
        checks.put("nlc_rain_detector", NlcChecks::rainDetector);
        batches.put("nlc_rain_detector", "weather_rain");
        checks.put("nlc_thunder_detector", NlcChecks::thunderDetector);
        batches.put("nlc_thunder_detector", "weather_thunder");
        checks.put("nlc_redstone_clock", NlcChecks::clock);
        checks.put("nlc_advanced_clock", NlcChecks::advancedClock);
        checks.put("nlc_fast_repeater", NlcChecks::fastRepeater);
        checks.put("nlc_slow_repeater", NlcChecks::slowRepeater);
        checks.put("nlc_rotary_switch", NlcChecks::rotarySwitch);
        checks.put("nlc_wireless_transmitter", NlcChecks::transmitter);
        checks.put("nlc_wireless_receiver", NlcChecks::receiver);
        checks.put("nlc_timer", NlcChecks::timer);
        checks.put("nlc_pulse_former", NlcChecks::pulseFormer);
        checks.put("nlc_toggle_latch", NlcChecks::toggleLatch);
        checks.put("nlc_counter", NlcChecks::counter);
        checks.put("nlc_multiplexer", NlcChecks::multiplexer);
        checks.put("nlc_synchronizer", NlcChecks::synchronizer);
        checks.put("nlc_randomizer", NlcChecks::randomizer);
        checks.put("nlc_slow_ooze", NlcChecks::slowOoze);
        checks.put("nlc_spark_blob", NlcChecks::sparkBlob);
        ticks.put("nlc_spark_blob", 300);
        checks.put("nlc_axon_strip", NlcChecks::axonStrip);
        checks.put("nlc_fade_gel", NlcChecks::fadeGel);
        checks.put("nlc_bit_strip", NlcChecks::bitStrip);
        checks.put("nlc_memory_vein", NlcChecks::memoryVein);
        ticks.put("nlc_memory_vein", 400);
        checks.put("nlc_paste", NlcChecks::paste);
        checks.put("nlc_sticky_repeater", NlcChecks::stickyRepeater);
        checks.put("nlc_sticky_comparator", NlcChecks::stickyComparator);
        checks.put("nlc_beat_mixer", NlcChecks::beatMixer);
        checks.put("nlc_beat_follower", NlcChecks::beatFollower);
        checks.put("nlc_boing_gel", NlcChecks::boingGel);
        checks.put("nlc_switchable_gate", NlcChecks::switchableGate);
        checks.put("nlc_mix_block", NlcChecks26::mixBlock);
        checks.put("nlc_encoder", NlcChecks::encoder);
        checks.put("nlc_analog_math", NlcChecks::analogMath);
        checks.put("nlc_echo_blob", NlcChecks::echoBlob);
        checks.put("nlc_echo_feedback", NlcChecks::echoFeedback);
        checks.put("nlc_split_gel", NlcChecks::splitGel);
        checks.put("nlc_light_sensor", NlcChecks::lightSensor);
        checks.put("nlc_setting_defaults", NlcChecks::settingDefaults);
        checks.put("nlc_rate_gel", NlcChecks::rateGel);
        checks.put("nlc_drip_oscillator", NlcChecks::dripOscillator);
        checks.put("nlc_snap_gel", NlcChecks::snapGel);
        checks.put("nlc_bounce_blob", NlcChecks::bounceBlob);
        checks.put("nlc_firefly_gel", NlcChecks::fireflyGel);
        ticks.put("nlc_firefly_gel", 700);
        checks.put("nlc_gloop_hunt", NlcChecks::gloopHunt);
        ticks.put("nlc_gloop_hunt", 600);
        checks.put("nlc_benjo_blob", NlcChecks::benjoBlob);
        ticks.put("nlc_benjo_blob", 400);
        checks.put("nlc_ripple_skin", NlcChecks::rippleSkin);
        ticks.put("nlc_ripple_skin", 600);
        checks.put("nlc_segment_drip", NlcChecks::segmentDrip);
        checks.put("nlc_galton_gel", NlcChecks26::galtonGel);
        ticks.put("nlc_galton_gel", 450);
        DeferredRegister<Consumer<GameTestHelper>> functions = DeferredRegister.create(Registries.TEST_FUNCTION, SlimyCircuits.MOD_ID);
        checks.forEach((name, check) -> functions.register(name, () -> check));
        functions.register(bus);
        bus.addListener((RegisterGameTestsEvent event) -> {
            var qol = event.registerEnvironment(SlimyCircuits.id("qol"), new TestEnvironmentDefinition.AllOf(List.of()));
            var rain = event.registerEnvironment(SlimyCircuits.id("weather_rain"), new TestEnvironmentDefinition.AllOf(List.of()));
            var thunder = event.registerEnvironment(SlimyCircuits.id("weather_thunder"), new TestEnvironmentDefinition.AllOf(List.of()));
            for (String name : checks.keySet()) {
                String batch = batches.getOrDefault(name, "qol");
                var env = batch.equals("weather_rain") ? rain : batch.equals("weather_thunder") ? thunder : qol;
                var id = SlimyCircuits.id(name);
                event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id),
                        new TestData<>(env, SlimyCircuits.id("qol_room"), ticks.getOrDefault(name, 200), 0, true)));
            }
        });
    }
}
