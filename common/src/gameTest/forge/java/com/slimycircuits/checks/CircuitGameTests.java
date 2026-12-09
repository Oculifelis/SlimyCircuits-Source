package com.slimycircuits.checks;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.fml.common.Mod;

@Mod("slimycircuits_checks")
@GameTestHolder("slimycircuits")
@PrefixGameTestTemplate(false)
public final class CircuitGameTests {
    @GameTest(templateNamespace = "slimycircuits", template = "qol_room")
    public static void autoConnect(GameTestHelper h) { QolChecks.autoConnect(h, h.makeMockPlayer()); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room")
    public static void faceOverlay(GameTestHelper h) { QolChecks.overlay(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room")
    public static void highContrast(GameTestHelper h) { QolChecks.highContrast(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room")
    public static void fullRefund(GameTestHelper h) { QolChecks.fullRefund(h, h.makeMockPlayer()); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcGapGel(GameTestHelper h) { NlcChecks.gapGel(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcOoze(GameTestHelper h) { NlcChecks.ooze(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcLichen(GameTestHelper h) { NlcChecks.lichen(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcOldSave(GameTestHelper h) { NlcSaveChecks.oldSave(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcHoldSwitch(GameTestHelper h) { NlcSaveChecks.holdSwitch(h); }
}
