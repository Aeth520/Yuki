package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.CheckPipeline;
import cn.aeth520.yuki.check.combat.autoblock.*;
import cn.aeth520.yuki.check.combat.autoblock.BlockActionOrder;
import cn.aeth520.yuki.check.combat.autoblock.BlockPlacementOrder;
import cn.aeth520.yuki.check.combat.autoblock.DiggingWhileEntity;
import cn.aeth520.yuki.check.combat.autoblock.InteractOrder;
import cn.aeth520.yuki.check.combat.clicker.*;
import cn.aeth520.yuki.check.combat.killaura.*;
import cn.aeth520.yuki.check.combat.reach.*;
import cn.aeth520.yuki.check.combat.rotation.*;
import cn.aeth520.yuki.check.combat.velocity.*;
import cn.aeth520.yuki.check.misc.chat.*;
import cn.aeth520.yuki.check.misc.client.ClientPayload;
import cn.aeth520.yuki.check.misc.mitigation.GhostBlockMitigation;
import cn.aeth520.yuki.check.misc.mitigation.PacketMitigation;
import cn.aeth520.yuki.check.misc.spam.*;
import cn.aeth520.yuki.check.misc.visual.*;
import cn.aeth520.yuki.check.movement.elytra.*;
import cn.aeth520.yuki.check.movement.ground.*;
import cn.aeth520.yuki.check.movement.noslow.*;
import cn.aeth520.yuki.check.movement.sprint.SprintBlindness;
import cn.aeth520.yuki.check.movement.sprint.SprintGliding;
import cn.aeth520.yuki.check.movement.sprint.SprintWall;
import cn.aeth520.yuki.check.movement.sprint.SprintWater;
import cn.aeth520.yuki.check.movement.validation.MovementValidation;
import cn.aeth520.yuki.check.movement.vehicle.*;
import cn.aeth520.yuki.check.player.blink.BlinkSync;
import cn.aeth520.yuki.check.player.breaking.*;
import cn.aeth520.yuki.check.player.crash.*;
import cn.aeth520.yuki.check.player.exploit.*;
import cn.aeth520.yuki.check.player.impossible.*;
import cn.aeth520.yuki.check.player.interaction.*;
import cn.aeth520.yuki.check.player.interaction.AirPlacement;
import cn.aeth520.yuki.check.player.interaction.PlaceSpeed;
import cn.aeth520.yuki.check.player.inventory.*;
import cn.aeth520.yuki.check.player.packet.*;
import cn.aeth520.yuki.check.player.packet.PacketPostOrder;
import cn.aeth520.yuki.check.player.packet.processor.PacketActionProcessor;
import cn.aeth520.yuki.check.player.pathing.*;
import cn.aeth520.yuki.check.player.ping.*;
import cn.aeth520.yuki.check.player.scaffold.*;
import cn.aeth520.yuki.check.player.timer.*;
import cn.aeth520.yuki.check.player.xray.XRayHeuristic;
import cn.aeth520.yuki.check.type.*;
import cn.aeth520.yuki.check.util.handler.*;
import cn.aeth520.yuki.check.util.processor.clickprocessor.ClickProcessor;
import cn.aeth520.yuki.check.util.processor.rotateprocessor.Cinematic;
import cn.aeth520.yuki.check.util.processor.rotateprocessor.RotateProcessor;
import cn.aeth520.yuki.functionality.*;
import cn.aeth520.yuki.listener.packets.*;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.predictionengine.GhostBlockDetector;
import cn.aeth520.yuki.predictionengine.SneakingEstimator;
import cn.aeth520.yuki.util.latency.*;
import cn.aeth520.yuki.util.maps.ClassLoadingMap;
import cn.aeth520.yuki.util.team.TeamHandler;

import java.lang.reflect.Constructor;
import java.util.*;

/**
 * Central registry of all anti-cheat checks.
 * Determines the pipeline each check belongs to based on its superclass
 * and {@link CheckData#pipeline()} annotation.
 */
@SuppressWarnings("unchecked")
public final class CheckRegistry {
    private static final Class<?>[] PACKET_CHECK_CLASSES = {
        // Reach
        ReachDistance.class, ReachEntity.class, ReachMiss.class, ReachEntityRange.class, ReachRaytrace.class,
        // Packet handlers
        PacketEntityReplication.class, PayloadHandler.class, PacketChangeGameState.class,
        CompensatedInventory.class, AbilitiesHandler.class, PacketWorldBorder.class,
        TeamHandler.class,
        // GroundSpoof
        GroundNoFall.class,
        // FastBreak
        BreakInstant.class, BreakNuker.class,
        // Client
        ClientPayload.class,
        // Chat
        ChatLength.class, ChatFrequency.class, CommandFrequency.class,
        // Impossible
        ImpossibleSlot.class, ImpossibleAbilities.class, ImpossibleVehicle.class, ImpossibleDigFace.class,
        ImpossibleSpectate.class, ImpossibleUseItem.class, ImpossibleMoveId.class, ImpossibleMotion.class,
        ImpossibleGcd.class, ImpossibleText.class, ImpossibleInteract.class,
        // Exploit
        ExploitLog4j.class, ExploitTabComplete.class, ExploitPaperDupe.class, ExploitChatBypass.class,
        ExploitDupeReset.class, ExploitBookEdit.class, ExploitAnvilName.class,
        // Crash
        CrashLocation.class, CrashCreative.class, CrashNaN.class, CrashWindowClick.class, CrashClientSettings.class,
        CrashSlot.class, CrashSequence.class, CrashTabComplete.class, CrashSign.class, CrashPayload.class,
        CrashPacketSize.class, CrashBundle.class, CrashBook.class,
        // PingSpoof
        PingKeepAliveDuplicate.class, PingKeepAliveId.class, PingDelta.class,
        PingKeepAliveMagic.class, PingMagicValue.class, PingDiff.class,
        // Inventory
        InventoryAttack.class, InventoryUnopened.class, InventoryClickAction.class, InventoryMoveClick.class,
        InventoryHeadMove.class, InventorySlotAction.class, InventoryHeldSlot.class, InventoryClickButton.class,
        InventoryChestSteal.class, InventoryClickRate.class, PacketInteractSkip.class,
        // AutoTotem
        TotemSwapLimit.class, TotemSwapOrder.class, TotemSwapPattern.class,
        // AutoClicker
        ClickerTickMismatch.class, ClickerFlyingSample.class,
        ClickerCpsLimit.class, ClickerDeviation.class, ClickerDuplicateInterval.class, ClickerLowDeviation.class,
        ClickerKurtosis.class, ClickerAverageInterval.class, ClickerNoRandom.class, ClickerRatioConsistency.class,
        ClickerPoorRandom.class, ClickerAverageSpread.class, ClickerNegativeInterval.class, ClickerSqrtFlow.class,
        ClickerConsistency.class, ClickerBadRandom.class, ClickerStdConsistency.class, ClickerOscillation.class,
        ClickerRepeatPattern.class,
        // KillAura
        AttackEntityAction.class, MultiTargetAttack.class, AttackPacketLoss.class, AttackProtocolOrder.class,
        AttackNoSwing.class, SprintAttackState.class, HitAccuracy.class, TargetLockAngle.class,
        AttackAcceleration.class, AttackPingSkew.class, AttackClickDelay.class, AttackFrequency.class,
        AttackLatencyPattern.class, RotationStrategyChain.class,
        // Vehicle
        VehicleNoSaddle.class, VehicleFlyMotion.class, VehicleFlyDrift.class,
        // Misc
        XRayHeuristic.class, BlinkSync.class, TimerSlowdown.class,
        // BadPackets
        SlotDuplicate.class, SlotFastSwitch.class, PacketSelfInteract.class,
        PacketTabComplete.class, PacketWindowOrder.class, PacketInteractSpoof.class,
        // Mitigation
        PacketMitigation.class, MetaDataHider.class, EquipmentHider.class,
        CancelHandler.class,
        // MultiActions
        MultiActionAttackUse.class, MultiActionAttackSwitch.class, MultiActionUsePlace.class,
        MultiActionAttackDrop.class, MultiActionMultiAttack.class, MultiActionAttackInteract.class,
    };

    private static final Class<?>[] PRE_VIA_PACKET_CLASSES = {
        ClientMessageSpam.class, MessageRepetition.class,
        PacketJumpBoost.class, PacketKeepAliveEcho.class,
        PacketEntityExistence.class, PacketSprintAction.class,
        SlotRangeSwitch.class,
    };

    private static final Class<?>[] PRE_PREDICTION_CLASSES = {
        ImpossiblePitch.class,
        TimerBalance.class, TimerExploit.class, TimerVehicle.class, TimerAverage.class,
        BlockInteractWhileUse.class, UseItemMultiAction.class, AttackOrderConflict.class, UseItemAttack.class,
        DiggingAttack.class, AutoblockTickChange.class,
        NoSlowSneak.class, NoSlowWeb.class,
        BaritoneRotationDelta.class, BaritonePitchPredict.class, BaritoneSmallRotation.class,
        PacketTransactionOrder.class, PacketActionConflict.class, PacketEntityTarget.class,
        PacketEmptyUseItem.class, PacketActionFlood.class,
    };

    private static final Class<?>[] POSITION_CLASSES = {
        PredictionHandler.class,
        CompensatedCooldown.class,
        NoSlowWeb.class,
    };

    private static final Class<?>[] ROTATION_CLASSES = {
        RotateProcessor.class,
        Cinematic.class,
        RotationDebugHandler.class,
        RotationAngleStall.class, RotationJerkProfile.class, RotationYawOnly.class, RotationSnapLock.class, RotationFarSnap.class, RotationGcdRatio.class,
        RotationPitchAccel.class, RotationThresholdRatio.class, RotationGcdShift.class, RotationYawAccel.class, RotationIntegerRepeat.class,
        RotationDualDeviation.class, RotationDivisorRows.class, RotationGcdCollapse.class, RotationPitchFlat.class, RotationModuloResidue.class,
        RotationMouseDelta.class, RotationYawPitchRatio.class, RotationVariancePolarity.class, RotationOutlierDensity.class, RotationPathDeviation.class,
        RotationAxisDeviation.class, RotationSensitivityGrid.class,
        RotationDerivativeFlow.class, RotationConsistencyScore.class, RotationOutlierRank.class, RotationEntropySpike.class,
        RotationModuleFusion.class, RotationEntropyDrift.class, RotationModelInference.class,
        BaritoneRotationDivisor.class,
    };

    private static final Class<?>[] VEHICLE_CLASSES = {
        VehiclePredictionHandler.class,
    };

    private static final Class<?>[] PRE_VIA_POST_PREDICTION_CLASSES = {
        PacketInventoryOrder.class, PacketUseItemRotation.class, PacketVerticalDrift.class, PacketTransactionBlink.class,
        VehicleSaddleState.class,
    };

    private static final Class<?>[] POST_PREDICTION_CLASSES = {
        InventoryJump.class, InventoryMove.class,
        PacketSneakState.class, SlotChangePacket.class,
        ElytraGlideState.class, ElytraNoJump.class, ElytraFrequency.class, ElytraNoItem.class, ElytraFlying.class,
        ElytraGround.class, ElytraLevitation.class, ElytraVehicle.class, ElytraWater.class, ElytraPitchDown.class,
        ElytraMotionChange.class,
        NoSlowSneakWalk.class, NoSlowUseItem.class, NoSlowBlindness.class, NoSlowExploit.class,
        VelocityExplosion.class, VelocityIgnore.class, VelocityJumpReset.class, VelocityHorizontal.class,
        VelocitySpoof.class, VelocityMotionDrift.class,
        BlockPlacementOrder.class, InteractOrder.class, DiggingWhileEntity.class, BlockActionOrder.class,
        PacketOffhandSkip.class,
        PacketPostOrder.class,
        GroundStats.class, GroundMath.class,
        MovementValidation.class,
        SprintWater.class, SprintWall.class, SprintGliding.class, SprintBlindness.class,
        TimerNegative.class,
        NoSlowBlocking.class,
        GhostBlockDetector.class,
        PredictionDebugHandler.class,
        DebugManager.class,
        SetbackTeleportUtil.class,
        CompensatedFireworks.class,
        SneakingEstimator.class,
        LastInstanceManager.class,
    };

    private static final Class<?>[] BLOCK_PLACE_CLASSES = {
        GhostBlockMitigation.class,
        InventoryPlace.class,
        ScaffoldCursor.class, ScaffoldDirection.class, ScaffoldExpand.class, ScaffoldHitVector.class,
        AirPlacement.class,
        ScaffoldRaytrace.class, ScaffoldAnalysis.class, ScaffoldPlacement.class, ScaffoldMultiPlace.class,
        ScaffoldReach.class, ScaffoldRotation.class, ScaffoldPitch.class,
        PacketRotationRatio.class,
        PlaceSpeed.class,
        AnchorCharge.class,
    };

    private static final Class<?>[] BLOCK_BREAK_CLASSES = {
        BreakSpeed.class,
        BreakTarget.class, BreakActionOrder.class, BreakFaceOrder.class,
        BreakReach.class,
        BreakAbort.class, BreakFluid.class, BreakDelay.class,
        BreakNoSwing.class, BreakMulti.class,
        InteractDigAction.class, InteractRate.class,
        InventoryDig.class,
    };

    private CheckRegistry() {}

    // --- Instantiation helpers ---

    private static <T extends AbstractCheck> void instantiateInto(ClassLoadingMap<T> map, Class<?>[] classes, PlayerData player) {
        for (Class<?> cls : classes) {
            try {
                Constructor<?> ctor = cls.getDeclaredConstructor(PlayerData.class);
                ctor.setAccessible(true);
                T instance = (T) ctor.newInstance(player);
                map.putAndMoveToLast((Class<T>) cls, instance);
            } catch (Exception e) {
                throw new RuntimeException("Failed to instantiate check: " + cls.getSimpleName(), e);
            }
        }
    }

    // --- Special entry points for manually-constructed objects ---

    private static void addSpecial(ClassLoadingMap<PacketCheck> map, PlayerData player) {
        map.putAndMoveToLast(ClickProcessor.class, player.getClickProcessor());
        map.putAndMoveToLast(PacketActionProcessor.class, player.getPacketActionProcessor());
        map.putAndMoveToLast(GeyserManager.class, new GeyserManager(player));
    }

    private static void addSpecialPostPrediction(ClassLoadingMap<PostPredictionCheck> map, PlayerData player) {
        map.putAndMoveToLast(CompensatedFireworks.class, player.compensatedFireworks);
        map.putAndMoveToLast(LastInstanceManager.class, player.lastInstanceManager);
    }

    // --- Public API used by CheckManager ---

    public static void fillPacketChecks(ClassLoadingMap<PacketCheck> map, PlayerData player) {
        instantiateInto(map, PACKET_CHECK_CLASSES, player);
        addSpecial(map, player);
    }

    public static void fillPreViaPacketChecks(ClassLoadingMap<PacketCheck> map, PlayerData player) {
        instantiateInto(map, PRE_VIA_PACKET_CLASSES, player);
    }

    public static void fillPrePredictionChecks(ClassLoadingMap<PacketCheck> map, PlayerData player) {
        instantiateInto(map, PRE_PREDICTION_CLASSES, player);
    }

    public static void fillPositionChecks(ClassLoadingMap<PositionCheck> map, PlayerData player) {
        instantiateInto(map, POSITION_CLASSES, player);
    }

    public static void fillRotationChecks(ClassLoadingMap<RotationCheck> map, PlayerData player) {
        instantiateInto(map, ROTATION_CLASSES, player);
    }

    public static void fillVehicleChecks(ClassLoadingMap<VehicleCheck> map, PlayerData player) {
        instantiateInto(map, VEHICLE_CLASSES, player);
    }

    public static void fillPreViaPostPredictionChecks(ClassLoadingMap<PostPredictionCheck> map, PlayerData player) {
        instantiateInto(map, PRE_VIA_POST_PREDICTION_CLASSES, player);
    }

    public static void fillPostPredictionChecks(ClassLoadingMap<PostPredictionCheck> map, PlayerData player) {
        instantiateInto(map, POST_PREDICTION_CLASSES, player);
        addSpecialPostPrediction(map, player);
    }

    public static void fillBlockPlaceChecks(ClassLoadingMap<BlockPlaceCheck> map, PlayerData player) {
        instantiateInto(map, BLOCK_PLACE_CLASSES, player);
    }

    public static void fillBlockBreakChecks(ClassLoadingMap<BlockBreakCheck> map, PlayerData player) {
        instantiateInto(map, BLOCK_BREAK_CLASSES, player);
    }
}
