package com.slimycircuits.checks;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.fml.common.Mod;

@Mod("slimycircuits_checks")
@GameTestHolder("slimycircuits")
@PrefixGameTestTemplate(false)
public final class CircuitGameTests {
    @GameTest(templateNamespace = "slimycircuits", template = "qol_room")
    public static void autoConnect(GameTestHelper h) { QolChecks.autoConnect(h, h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room")
    public static void faceOverlay(GameTestHelper h) { QolChecks.overlay(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room")
    public static void highContrast(GameTestHelper h) { QolChecks.highContrast(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room")
    public static void fullRefund(GameTestHelper h) { QolChecks.fullRefund(h, h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)); }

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

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcAndGate(GameTestHelper h) { NlcChecks.andGate(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcOrGate(GameTestHelper h) { NlcChecks.orGate(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcXorGate(GameTestHelper h) { NlcChecks.xorGate(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcNandGate(GameTestHelper h) { NlcChecks.nandGate(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcNorGate(GameTestHelper h) { NlcChecks.norGate(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcXnorGate(GameTestHelper h) { NlcChecks.xnorGate(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcNotGate(GameTestHelper h) { NlcChecks.notGate(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcSrLatch(GameTestHelper h) { NlcChecks.srLatch(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200, batch = "weather_rain")
    public static void nlcRainDetector(GameTestHelper h) { NlcChecks.rainDetector(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200, batch = "weather_thunder")
    public static void nlcThunderDetector(GameTestHelper h) { NlcChecks.thunderDetector(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcRedstoneClock(GameTestHelper h) { NlcChecks.clock(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcAdvancedClock(GameTestHelper h) { NlcChecks.advancedClock(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcFastRepeater(GameTestHelper h) { NlcChecks.fastRepeater(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcSlowRepeater(GameTestHelper h) { NlcChecks.slowRepeater(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcRotarySwitch(GameTestHelper h) { NlcChecks.rotarySwitch(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcWirelessTransmitter(GameTestHelper h) { NlcChecks.transmitter(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcWirelessReceiver(GameTestHelper h) { NlcChecks.receiver(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcTimer(GameTestHelper h) { NlcChecks.timer(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcPulseFormer(GameTestHelper h) { NlcChecks.pulseFormer(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcToggleLatch(GameTestHelper h) { NlcChecks.toggleLatch(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcCounter(GameTestHelper h) { NlcChecks.counter(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcMultiplexer(GameTestHelper h) { NlcChecks.multiplexer(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcSynchronizer(GameTestHelper h) { NlcChecks.synchronizer(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcRandomizer(GameTestHelper h) { NlcChecks.randomizer(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcSlowOoze(GameTestHelper h) { NlcChecks.slowOoze(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 300)
    public static void nlcSparkBlob(GameTestHelper h) { NlcChecks.sparkBlob(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcAxonStrip(GameTestHelper h) { NlcChecks.axonStrip(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcFadeGel(GameTestHelper h) { NlcChecks.fadeGel(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcBitStrip(GameTestHelper h) { NlcChecks.bitStrip(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 400)
    public static void nlcMemoryVein(GameTestHelper h) { NlcChecks.memoryVein(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcPaste(GameTestHelper h) { NlcChecks.paste(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcStickyRepeater(GameTestHelper h) { NlcChecks.stickyRepeater(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcStickyComparator(GameTestHelper h) { NlcChecks.stickyComparator(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcBeatMixer(GameTestHelper h) { NlcChecks.beatMixer(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcBeatFollower(GameTestHelper h) { NlcChecks.beatFollower(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcBoingGel(GameTestHelper h) { NlcChecks.boingGel(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcSwitchableGate(GameTestHelper h) { NlcChecks.switchableGate(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcMixBlock(GameTestHelper h) { NlcSaveChecks.mixBlock(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcEncoder(GameTestHelper h) { NlcChecks.encoder(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcAnalogMath(GameTestHelper h) { NlcChecks.analogMath(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcEchoBlob(GameTestHelper h) { NlcChecks.echoBlob(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcEchoFeedback(GameTestHelper h) { NlcChecks.echoFeedback(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcSplitGel(GameTestHelper h) { NlcChecks.splitGel(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcLightSensor(GameTestHelper h) { NlcChecks.lightSensor(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcSettingDefaults(GameTestHelper h) { NlcChecks.settingDefaults(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcRateGel(GameTestHelper h) { NlcChecks.rateGel(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcDripOscillator(GameTestHelper h) { NlcChecks.dripOscillator(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcSnapGel(GameTestHelper h) { NlcChecks.snapGel(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcBounceBlob(GameTestHelper h) { NlcChecks.bounceBlob(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 700)
    public static void nlcFireflyGel(GameTestHelper h) { NlcChecks.fireflyGel(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 600)
    public static void nlcGloopHunt(GameTestHelper h) { NlcChecks.gloopHunt(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 400)
    public static void nlcBenjoBlob(GameTestHelper h) { NlcChecks.benjoBlob(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 600)
    public static void nlcRippleSkin(GameTestHelper h) { NlcChecks.rippleSkin(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcSegmentDrip(GameTestHelper h) { NlcChecks.segmentDrip(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 450)
    public static void nlcGaltonGel(GameTestHelper h) { NlcSaveChecks.galtonGel(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void safetySlabCover(GameTestHelper h) { SafetyChecks.slabCover(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void safetyPistonBreaks(GameTestHelper h) { SafetyChecks.pistonBreaks(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void safetyDroppedFaceTurnsOff(GameTestHelper h) { SafetyChecks.droppedFaceTurnsOff(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void safetyRefundPile(GameTestHelper h) { SafetyChecks.refundPile(h, h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void safetyRippleInterior(GameTestHelper h) { SafetyChecks.rippleInterior(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void safetyNoCrossFaceBleed(GameTestHelper h) { SafetyChecks.noCrossFaceBleed(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void safetyConductorOnly(GameTestHelper h) { SafetyChecks.conductorOnly(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void safetyCorruptData(GameTestHelper h) { SafetyChecks.corruptData(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void safetyStrongSourceVeto(GameTestHelper h) { SafetyChecks.strongSourceVeto(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void autoConnectOnePaste(GameTestHelper h) { QolChecks.autoConnectOnePaste(h, h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void settingUse(GameTestHelper h) { QolChecks.settingUse(h, h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void nlcBoingStep(GameTestHelper h) { NlcChecks.boingStep(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 300)
    public static void nlcSnapSlowClock(GameTestHelper h) { NlcChecks.snapSlowClock(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 250)
    public static void nlcBenjoReadout(GameTestHelper h) { NlcChecks.benjoReadout(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void nlcBeatMixerReadout(GameTestHelper h) { NlcChecks.beatMixerReadout(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 200)
    public static void blockGaltonLit(GameTestHelper h) { BlockChecks.galtonLitFace(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void blockHoldState(GameTestHelper h) { BlockChecks.holdSwitchState(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void blockMixReadout(GameTestHelper h) { BlockChecks.mixReadout(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void fullBlockUse(GameTestHelper h) { NlcSaveChecks.fullBlockUse(h, h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void tickPasteIdle(GameTestHelper h) { TickChecks.pasteIdle(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void tickFullBlocksWait(GameTestHelper h) { TickChecks.fullBlocksWait(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void tickGaltonPulseEnds(GameTestHelper h) { TickChecks.galtonPulseEnds(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void fundTimingsSync(GameTestHelper h) { TickChecks.timingsSync(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void fundConfigDefaults(GameTestHelper h) { TickChecks.configDefaults(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void safetyCreativeBreak(GameTestHelper h) { SafetyChecks.creativeBreak(h, h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void safetyUnloadedChunk(GameTestHelper h) { SafetyChecks.unloadedChunk(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void safetyWirelessTickZero(GameTestHelper h) { SafetyChecks.wirelessTickZero(h); }

    @GameTest(templateNamespace = "slimycircuits", template = "qol_room", timeoutTicks = 100)
    public static void blockPickaxeTags(GameTestHelper h) { BlockChecks.pickaxeTags(h); }
}
