package com.slimycircuits.checks;

import com.slimycircuits.mod.SlimyCircuits;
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
        Map<String, Consumer<GameTestHelper>> checks = Map.of(
                "auto_connect", h -> QolChecks.autoConnect(h, h.makeMockPlayer(GameType.SURVIVAL)),
                "face_overlay", QolChecks::overlay,
                "high_contrast", QolChecks::highContrast,
                "full_refund", h -> QolChecks.fullRefund(h, h.makeMockPlayer(GameType.SURVIVAL)),
                "nlc_gap_gel", NlcChecks::gapGel,
                "nlc_ooze", NlcChecks::ooze,
                "nlc_lichen", NlcChecks::lichen,
                "nlc_old_save", NlcChecks26::oldSave,
                "nlc_hold_switch", NlcChecks26::holdSwitch);
        DeferredRegister<Consumer<GameTestHelper>> functions = DeferredRegister.create(Registries.TEST_FUNCTION, SlimyCircuits.MOD_ID);
        checks.forEach((name, check) -> functions.register(name, () -> check));
        functions.register(bus);
        bus.addListener((RegisterGameTestsEvent event) -> {
            var env = event.registerEnvironment(SlimyCircuits.id("qol"), new TestEnvironmentDefinition.AllOf(List.of()));
            for (String name : checks.keySet()) {
                var id = SlimyCircuits.id(name);
                event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id),
                        new TestData<>(env, SlimyCircuits.id("qol_room"), 200, 0, true)));
            }
        });
    }
}
