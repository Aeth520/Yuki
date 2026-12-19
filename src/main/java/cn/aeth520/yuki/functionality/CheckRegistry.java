package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.api.AbstractCheck;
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

import java.util.*;
import java.util.function.Function;

import static cn.aeth520.yuki.functionality.CheckPhase.*;

/**
 * Single declaration table for every check instance a player owns.
 * <p>
 * One entry per check class states which processing phase(s) it belongs to. Adding a check
 * means adding exactly one line here; the phase decides which listener bucket the instance
 * is dispatched from, and {@link CheckManager} reads the buckets through {@link #fill}.
 * <p>
 * Instances are created per phase, so a class declared in two phases owns two independent
 * instances (and therefore two independent violation buffers) — never one shared object
 * dispatched from both buckets.
 */
public final class CheckRegistry {
    /**
     * One row of the declaration table.
     *
     * @param type    the check class, also the key it is stored under in the phase map
     * @param factory creates the instance for one player
     * @param phases  the phases this class is dispatched from
     */
    private record Declaration<T extends AbstractCheck>(
            Class<T> type, Function<PlayerData, T> factory, Set<CheckPhase> phases) {
    }

    private static final List<Declaration<?>> DECLARATIONS = List.of(
            // --- PACKET ---
            declare(ReachDistance.class, ReachDistance::new, PACKET),
            declare(ReachEntity.class, ReachEntity::new, PACKET),
            declare(ReachMiss.class, ReachMiss::new, PACKET),
            declare(ReachEntityRange.class, ReachEntityRange::new, PACKET),
            declare(ReachRaytrace.class, ReachRaytrace::new, PACKET),
            declare(PacketEntityReplication.class, PacketEntityReplication::new, PACKET),
            declare(PayloadHandler.class, PayloadHandler::new, PACKET),
            declare(PacketChangeGameState.class, PacketChangeGameState::new, PACKET),
            declare(CompensatedInventory.class, CompensatedInventory::new, PACKET),
            declare(AbilitiesHandler.class, AbilitiesHandler::new, PACKET),
            declare(PacketWorldBorder.class, PacketWorldBorder::new, PACKET),
            declare(TeamHandler.class, TeamHandler::new, PACKET),
            declare(GroundNoFall.class, GroundNoFall::new, PACKET),
            declare(BreakInstant.class, BreakInstant::new, PACKET),
            declare(BreakNuker.class, BreakNuker::new, PACKET),
            declare(ClientPayload.class, ClientPayload::new, PACKET),
            declare(ChatLength.class, ChatLength::new, PACKET),
            declare(ChatFrequency.class, ChatFrequency::new, PACKET),
            declare(CommandFrequency.class, CommandFrequency::new, PACKET),
            declare(ImpossibleSlot.class, ImpossibleSlot::new, PACKET),
            declare(ImpossibleAbilities.class, ImpossibleAbilities::new, PACKET),
            declare(ImpossibleVehicle.class, ImpossibleVehicle::new, PACKET),
            declare(ImpossibleDigFace.class, ImpossibleDigFace::new, PACKET),
            declare(ImpossibleSpectate.class, ImpossibleSpectate::new, PACKET),
            declare(ImpossibleUseItem.class, ImpossibleUseItem::new, PACKET),
            declare(ImpossibleMoveId.class, ImpossibleMoveId::new, PACKET),
            declare(ImpossibleMotion.class, ImpossibleMotion::new, PACKET),
            declare(ImpossibleGcd.class, ImpossibleGcd::new, PACKET),
            declare(ImpossibleText.class, ImpossibleText::new, PACKET),
            declare(ImpossibleInteract.class, ImpossibleInteract::new, PACKET),
            declare(ExploitLog4j.class, ExploitLog4j::new, PACKET),
            declare(ExploitTabComplete.class, ExploitTabComplete::new, PACKET),
            declare(ExploitPaperDupe.class, ExploitPaperDupe::new, PACKET),
            declare(ExploitChatBypass.class, ExploitChatBypass::new, PACKET),
            declare(ExploitDupeReset.class, ExploitDupeReset::new, PACKET),
            declare(ExploitBookEdit.class, ExploitBookEdit::new, PACKET),
            declare(ExploitAnvilName.class, ExploitAnvilName::new, PACKET),
            declare(CrashLocation.class, CrashLocation::new, PACKET),
            declare(CrashCreative.class, CrashCreative::new, PACKET),
            declare(CrashNaN.class, CrashNaN::new, PACKET),
            declare(CrashWindowClick.class, CrashWindowClick::new, PACKET),
            declare(CrashClientSettings.class, CrashClientSettings::new, PACKET),
            declare(CrashSlot.class, CrashSlot::new, PACKET),
            declare(CrashSequence.class, CrashSequence::new, PACKET),
            declare(CrashTabComplete.class, CrashTabComplete::new, PACKET),
            declare(CrashSign.class, CrashSign::new, PACKET),
            declare(CrashPayload.class, CrashPayload::new, PACKET),
            declare(CrashPacketSize.class, CrashPacketSize::new, PACKET),
            declare(CrashBundle.class, CrashBundle::new, PACKET),
            declare(CrashBook.class, CrashBook::new, PACKET),
            declare(PingKeepAliveDuplicate.class, PingKeepAliveDuplicate::new, PACKET),
            declare(PingKeepAliveId.class, PingKeepAliveId::new, PACKET),
            declare(PingDelta.class, PingDelta::new, PACKET),
            declare(PingKeepAliveMagic.class, PingKeepAliveMagic::new, PACKET),
            declare(PingMagicValue.class, PingMagicValue::new, PACKET),
            declare(PingDiff.class, PingDiff::new, PACKET),
            declare(InventoryAttack.class, InventoryAttack::new, PACKET),
            declare(InventoryUnopened.class, InventoryUnopened::new, PACKET),
            declare(InventoryClickAction.class, InventoryClickAction::new, PACKET),
            declare(InventoryMoveClick.class, InventoryMoveClick::new, PACKET),
            declare(InventoryHeadMove.class, InventoryHeadMove::new, PACKET),
            declare(InventorySlotAction.class, InventorySlotAction::new, PACKET),
            declare(InventoryHeldSlot.class, InventoryHeldSlot::new, PACKET),
            declare(InventoryClickButton.class, InventoryClickButton::new, PACKET),
            declare(InventoryChestSteal.class, InventoryChestSteal::new, PACKET),
            declare(InventoryClickRate.class, InventoryClickRate::new, PACKET),
            declare(PacketInteractSkip.class, PacketInteractSkip::new, PACKET),
            declare(TotemSwapLimit.class, TotemSwapLimit::new, PACKET),
            declare(TotemSwapOrder.class, TotemSwapOrder::new, PACKET),
            declare(TotemSwapPattern.class, TotemSwapPattern::new, PACKET),
            declare(ClickerTickMismatch.class, ClickerTickMismatch::new, PACKET),
            declare(ClickerFlyingSample.class, ClickerFlyingSample::new, PACKET),
            declare(ClickerCpsLimit.class, ClickerCpsLimit::new, PACKET),
            declare(ClickerDeviation.class, ClickerDeviation::new, PACKET),
            declare(ClickerDuplicateInterval.class, ClickerDuplicateInterval::new, PACKET),
            declare(ClickerLowDeviation.class, ClickerLowDeviation::new, PACKET),
            declare(ClickerKurtosis.class, ClickerKurtosis::new, PACKET),
            declare(ClickerAverageInterval.class, ClickerAverageInterval::new, PACKET),
            declare(ClickerNoRandom.class, ClickerNoRandom::new, PACKET),
            declare(ClickerRatioConsistency.class, ClickerRatioConsistency::new, PACKET),
            declare(ClickerPoorRandom.class, ClickerPoorRandom::new, PACKET),
            declare(ClickerAverageSpread.class, ClickerAverageSpread::new, PACKET),
            declare(ClickerNegativeInterval.class, ClickerNegativeInterval::new, PACKET),
            declare(ClickerSqrtFlow.class, ClickerSqrtFlow::new, PACKET),
            declare(ClickerConsistency.class, ClickerConsistency::new, PACKET),
            declare(ClickerBadRandom.class, ClickerBadRandom::new, PACKET),
            declare(ClickerStdConsistency.class, ClickerStdConsistency::new, PACKET),
            declare(ClickerOscillation.class, ClickerOscillation::new, PACKET),
            declare(ClickerRepeatPattern.class, ClickerRepeatPattern::new, PACKET),
            declare(AttackEntityAction.class, AttackEntityAction::new, PACKET),
            declare(MultiTargetAttack.class, MultiTargetAttack::new, PACKET),
            declare(AttackPacketLoss.class, AttackPacketLoss::new, PACKET),
            declare(AttackProtocolOrder.class, AttackProtocolOrder::new, PACKET),
            declare(AttackNoSwing.class, AttackNoSwing::new, PACKET),
            declare(SprintAttackState.class, SprintAttackState::new, PACKET),
            declare(HitAccuracy.class, HitAccuracy::new, PACKET),
            declare(TargetLockAngle.class, TargetLockAngle::new, PACKET),
            declare(AttackAcceleration.class, AttackAcceleration::new, PACKET),
            declare(AttackPingSkew.class, AttackPingSkew::new, PACKET),
            declare(AttackClickDelay.class, AttackClickDelay::new, PACKET),
            declare(AttackFrequency.class, AttackFrequency::new, PACKET),
            declare(AttackLatencyPattern.class, AttackLatencyPattern::new, PACKET),
            declare(RotationStrategyChain.class, RotationStrategyChain::new, PACKET),
            declare(VehicleNoSaddle.class, VehicleNoSaddle::new, PACKET),
            declare(VehicleFlyMotion.class, VehicleFlyMotion::new, PACKET),
            declare(VehicleFlyDrift.class, VehicleFlyDrift::new, PACKET),
            declare(XRayHeuristic.class, XRayHeuristic::new, PACKET),
            declare(BlinkSync.class, BlinkSync::new, PACKET),
            declare(TimerSlowdown.class, TimerSlowdown::new, PACKET),
            declare(SlotDuplicate.class, SlotDuplicate::new, PACKET),
            declare(SlotFastSwitch.class, SlotFastSwitch::new, PACKET),
            declare(PacketSelfInteract.class, PacketSelfInteract::new, PACKET),
            declare(PacketTabComplete.class, PacketTabComplete::new, PACKET),
            declare(PacketWindowOrder.class, PacketWindowOrder::new, PACKET),
            declare(PacketInteractSpoof.class, PacketInteractSpoof::new, PACKET),
            declare(PacketMitigation.class, PacketMitigation::new, PACKET),
            declare(MetaDataHider.class, MetaDataHider::new, PACKET),
            declare(EquipmentHider.class, EquipmentHider::new, PACKET),
            declare(CancelHandler.class, CancelHandler::new, PACKET),
            declare(MultiActionAttackUse.class, MultiActionAttackUse::new, PACKET),
            declare(MultiActionAttackSwitch.class, MultiActionAttackSwitch::new, PACKET),
            declare(MultiActionUsePlace.class, MultiActionUsePlace::new, PACKET),
            declare(MultiActionAttackDrop.class, MultiActionAttackDrop::new, PACKET),
            declare(MultiActionMultiAttack.class, MultiActionMultiAttack::new, PACKET),
            declare(MultiActionAttackInteract.class, MultiActionAttackInteract::new, PACKET),
            declare(ClickProcessor.class, player -> player.getClickProcessor(), PACKET),
            declare(PacketActionProcessor.class, player -> player.getPacketActionProcessor(), PACKET),
            declare(GeyserManager.class, player -> new GeyserManager(player), PACKET),
            // --- PRE_VIA_PACKET ---
            declare(ClientMessageSpam.class, ClientMessageSpam::new, PRE_VIA_PACKET),
            declare(MessageRepetition.class, MessageRepetition::new, PRE_VIA_PACKET),
            declare(PacketJumpBoost.class, PacketJumpBoost::new, PRE_VIA_PACKET),
            declare(PacketKeepAliveEcho.class, PacketKeepAliveEcho::new, PRE_VIA_PACKET),
            declare(PacketEntityExistence.class, PacketEntityExistence::new, PRE_VIA_PACKET),
            declare(PacketSprintAction.class, PacketSprintAction::new, PRE_VIA_PACKET),
            declare(SlotRangeSwitch.class, SlotRangeSwitch::new, PRE_VIA_PACKET),
            // --- PRE_PREDICTION ---
            declare(ImpossiblePitch.class, ImpossiblePitch::new, PRE_PREDICTION),
            declare(TimerBalance.class, TimerBalance::new, PRE_PREDICTION),
            declare(TimerExploit.class, TimerExploit::new, PRE_PREDICTION),
            declare(TimerVehicle.class, TimerVehicle::new, PRE_PREDICTION),
            declare(TimerAverage.class, TimerAverage::new, PRE_PREDICTION),
            declare(BlockInteractWhileUse.class, BlockInteractWhileUse::new, PRE_PREDICTION),
            declare(UseItemMultiAction.class, UseItemMultiAction::new, PRE_PREDICTION),
            declare(AttackOrderConflict.class, AttackOrderConflict::new, PRE_PREDICTION),
            declare(UseItemAttack.class, UseItemAttack::new, PRE_PREDICTION),
            declare(DiggingAttack.class, DiggingAttack::new, PRE_PREDICTION),
            declare(AutoblockTickChange.class, AutoblockTickChange::new, PRE_PREDICTION),
            declare(NoSlowSneak.class, NoSlowSneak::new, PRE_PREDICTION),
            declare(BaritoneRotationDelta.class, BaritoneRotationDelta::new, PRE_PREDICTION),
            declare(BaritonePitchPredict.class, BaritonePitchPredict::new, PRE_PREDICTION),
            declare(BaritoneSmallRotation.class, BaritoneSmallRotation::new, PRE_PREDICTION),
            declare(PacketTransactionOrder.class, PacketTransactionOrder::new, PRE_PREDICTION),
            declare(PacketActionConflict.class, PacketActionConflict::new, PRE_PREDICTION),
            declare(PacketEntityTarget.class, PacketEntityTarget::new, PRE_PREDICTION),
            declare(PacketEmptyUseItem.class, PacketEmptyUseItem::new, PRE_PREDICTION),
            declare(PacketActionFlood.class, PacketActionFlood::new, PRE_PREDICTION),
            // --- POSITION ---
            declare(PredictionHandler.class, PredictionHandler::new, POSITION),
            declare(CompensatedCooldown.class, CompensatedCooldown::new, POSITION),
            declare(NoSlowWeb.class, NoSlowWeb::new, POSITION),
            // --- ROTATION ---
            declare(RotateProcessor.class, RotateProcessor::new, ROTATION),
            declare(Cinematic.class, Cinematic::new, ROTATION),
            declare(RotationDebugHandler.class, RotationDebugHandler::new, ROTATION),
            declare(RotationAngleStall.class, RotationAngleStall::new, ROTATION),
            declare(RotationJerkProfile.class, RotationJerkProfile::new, ROTATION),
            declare(RotationYawOnly.class, RotationYawOnly::new, ROTATION),
            declare(RotationSnapLock.class, RotationSnapLock::new, ROTATION),
            declare(RotationFarSnap.class, RotationFarSnap::new, ROTATION),
            declare(RotationGcdRatio.class, RotationGcdRatio::new, ROTATION),
            declare(RotationPitchAccel.class, RotationPitchAccel::new, ROTATION),
            declare(RotationThresholdRatio.class, RotationThresholdRatio::new, ROTATION),
            declare(RotationGcdShift.class, RotationGcdShift::new, ROTATION),
            declare(RotationYawAccel.class, RotationYawAccel::new, ROTATION),
            declare(RotationIntegerRepeat.class, RotationIntegerRepeat::new, ROTATION),
            declare(RotationDualDeviation.class, RotationDualDeviation::new, ROTATION),
            declare(RotationDivisorRows.class, RotationDivisorRows::new, ROTATION),
            declare(RotationGcdCollapse.class, RotationGcdCollapse::new, ROTATION),
            declare(RotationPitchFlat.class, RotationPitchFlat::new, ROTATION),
            declare(RotationModuloResidue.class, RotationModuloResidue::new, ROTATION),
            declare(RotationMouseDelta.class, RotationMouseDelta::new, ROTATION),
            declare(RotationYawPitchRatio.class, RotationYawPitchRatio::new, ROTATION),
            declare(RotationVariancePolarity.class, RotationVariancePolarity::new, ROTATION),
            declare(RotationOutlierDensity.class, RotationOutlierDensity::new, ROTATION),
            declare(RotationPathDeviation.class, RotationPathDeviation::new, ROTATION),
            declare(RotationAxisDeviation.class, RotationAxisDeviation::new, ROTATION),
            declare(RotationSensitivityGrid.class, RotationSensitivityGrid::new, ROTATION),
            declare(RotationDerivativeFlow.class, RotationDerivativeFlow::new, ROTATION),
            declare(RotationConsistencyScore.class, RotationConsistencyScore::new, ROTATION),
            declare(RotationOutlierRank.class, RotationOutlierRank::new, ROTATION),
            declare(RotationEntropySpike.class, RotationEntropySpike::new, ROTATION),
            declare(RotationModuleFusion.class, RotationModuleFusion::new, ROTATION),
            declare(RotationEntropyDrift.class, RotationEntropyDrift::new, ROTATION),
            declare(RotationModelInference.class, RotationModelInference::new, ROTATION),
            declare(BaritoneRotationDivisor.class, BaritoneRotationDivisor::new, ROTATION),
            // --- VEHICLE ---
            declare(VehiclePredictionHandler.class, VehiclePredictionHandler::new, VEHICLE),
            // --- PRE_VIA_POST_PREDICTION ---
            declare(PacketInventoryOrder.class, PacketInventoryOrder::new, PRE_VIA_POST_PREDICTION),
            declare(PacketUseItemRotation.class, PacketUseItemRotation::new, PRE_VIA_POST_PREDICTION),
            declare(PacketVerticalDrift.class, PacketVerticalDrift::new, PRE_VIA_POST_PREDICTION),
            declare(PacketTransactionBlink.class, PacketTransactionBlink::new, PRE_VIA_POST_PREDICTION),
            declare(VehicleSaddleState.class, VehicleSaddleState::new, PRE_VIA_POST_PREDICTION),
            // --- POST_PREDICTION ---
            declare(InventoryJump.class, InventoryJump::new, POST_PREDICTION),
            declare(InventoryMove.class, InventoryMove::new, POST_PREDICTION),
            declare(PacketSneakState.class, PacketSneakState::new, POST_PREDICTION),
            declare(SlotChangePacket.class, SlotChangePacket::new, POST_PREDICTION),
            declare(ElytraGlideState.class, ElytraGlideState::new, POST_PREDICTION),
            declare(ElytraNoJump.class, ElytraNoJump::new, POST_PREDICTION),
            declare(ElytraFrequency.class, ElytraFrequency::new, POST_PREDICTION),
            declare(ElytraNoItem.class, ElytraNoItem::new, POST_PREDICTION),
            declare(ElytraFlying.class, ElytraFlying::new, POST_PREDICTION),
            declare(ElytraGround.class, ElytraGround::new, POST_PREDICTION),
            declare(ElytraLevitation.class, ElytraLevitation::new, POST_PREDICTION),
            declare(ElytraVehicle.class, ElytraVehicle::new, POST_PREDICTION),
            declare(ElytraWater.class, ElytraWater::new, POST_PREDICTION),
            declare(ElytraPitchDown.class, ElytraPitchDown::new, POST_PREDICTION),
            declare(ElytraMotionChange.class, ElytraMotionChange::new, POST_PREDICTION),
            declare(NoSlowSneakWalk.class, NoSlowSneakWalk::new, POST_PREDICTION),
            declare(NoSlowUseItem.class, NoSlowUseItem::new, POST_PREDICTION),
            declare(NoSlowBlindness.class, NoSlowBlindness::new, POST_PREDICTION),
            declare(NoSlowExploit.class, NoSlowExploit::new, POST_PREDICTION),
            declare(VelocityExplosion.class, VelocityExplosion::new, POST_PREDICTION),
            declare(VelocityIgnore.class, VelocityIgnore::new, POST_PREDICTION),
            declare(VelocityJumpReset.class, VelocityJumpReset::new, POST_PREDICTION),
            declare(VelocityHorizontal.class, VelocityHorizontal::new, POST_PREDICTION),
            declare(VelocitySpoof.class, VelocitySpoof::new, POST_PREDICTION),
            declare(VelocityMotionDrift.class, VelocityMotionDrift::new, POST_PREDICTION),
            declare(BlockPlacementOrder.class, BlockPlacementOrder::new, POST_PREDICTION),
            declare(InteractOrder.class, InteractOrder::new, POST_PREDICTION),
            declare(DiggingWhileEntity.class, DiggingWhileEntity::new, POST_PREDICTION),
            declare(BlockActionOrder.class, BlockActionOrder::new, POST_PREDICTION),
            declare(PacketOffhandSkip.class, PacketOffhandSkip::new, POST_PREDICTION),
            declare(PacketPostOrder.class, PacketPostOrder::new, POST_PREDICTION),
            declare(GroundStats.class, GroundStats::new, POST_PREDICTION),
            declare(GroundMath.class, GroundMath::new, POST_PREDICTION),
            declare(MovementValidation.class, MovementValidation::new, POST_PREDICTION),
            declare(SprintWater.class, SprintWater::new, POST_PREDICTION),
            declare(SprintWall.class, SprintWall::new, POST_PREDICTION),
            declare(SprintGliding.class, SprintGliding::new, POST_PREDICTION),
            declare(SprintBlindness.class, SprintBlindness::new, POST_PREDICTION),
            declare(TimerNegative.class, TimerNegative::new, POST_PREDICTION),
            declare(NoSlowBlocking.class, NoSlowBlocking::new, POST_PREDICTION),
            declare(GhostBlockDetector.class, GhostBlockDetector::new, POST_PREDICTION),
            declare(PredictionDebugHandler.class, PredictionDebugHandler::new, POST_PREDICTION),
            declare(DebugManager.class, DebugManager::new, POST_PREDICTION),
            declare(SetbackTeleportUtil.class, SetbackTeleportUtil::new, POST_PREDICTION),
            declare(SneakingEstimator.class, SneakingEstimator::new, POST_PREDICTION),
            declare(CompensatedFireworks.class, player -> player.compensatedFireworks, POST_PREDICTION),
            declare(LastInstanceManager.class, player -> player.lastInstanceManager, POST_PREDICTION),
            // --- BLOCK_PLACE ---
            declare(GhostBlockMitigation.class, GhostBlockMitigation::new, BLOCK_PLACE),
            declare(InventoryPlace.class, InventoryPlace::new, BLOCK_PLACE),
            declare(ScaffoldCursor.class, ScaffoldCursor::new, BLOCK_PLACE),
            declare(ScaffoldDirection.class, ScaffoldDirection::new, BLOCK_PLACE),
            declare(ScaffoldExpand.class, ScaffoldExpand::new, BLOCK_PLACE),
            declare(ScaffoldHitVector.class, ScaffoldHitVector::new, BLOCK_PLACE),
            declare(AirPlacement.class, AirPlacement::new, BLOCK_PLACE),
            declare(ScaffoldRaytrace.class, ScaffoldRaytrace::new, BLOCK_PLACE),
            declare(ScaffoldAnalysis.class, ScaffoldAnalysis::new, BLOCK_PLACE),
            declare(ScaffoldPlacement.class, ScaffoldPlacement::new, BLOCK_PLACE),
            declare(ScaffoldMultiPlace.class, ScaffoldMultiPlace::new, BLOCK_PLACE),
            declare(ScaffoldReach.class, ScaffoldReach::new, BLOCK_PLACE),
            declare(ScaffoldRotation.class, ScaffoldRotation::new, BLOCK_PLACE),
            declare(ScaffoldPitch.class, ScaffoldPitch::new, BLOCK_PLACE),
            declare(PacketRotationRatio.class, PacketRotationRatio::new, BLOCK_PLACE),
            declare(PlaceSpeed.class, PlaceSpeed::new, BLOCK_PLACE),
            declare(AnchorCharge.class, AnchorCharge::new, BLOCK_PLACE),
            // --- BLOCK_BREAK ---
            declare(BreakSpeed.class, BreakSpeed::new, BLOCK_BREAK),
            declare(BreakTarget.class, BreakTarget::new, BLOCK_BREAK),
            declare(BreakActionOrder.class, BreakActionOrder::new, BLOCK_BREAK),
            declare(BreakFaceOrder.class, BreakFaceOrder::new, BLOCK_BREAK),
            declare(BreakReach.class, BreakReach::new, BLOCK_BREAK),
            declare(BreakAbort.class, BreakAbort::new, BLOCK_BREAK),
            declare(BreakFluid.class, BreakFluid::new, BLOCK_BREAK),
            declare(BreakDelay.class, BreakDelay::new, BLOCK_BREAK),
            declare(BreakNoSwing.class, BreakNoSwing::new, BLOCK_BREAK),
            declare(BreakMulti.class, BreakMulti::new, BLOCK_BREAK),
            declare(InteractDigAction.class, InteractDigAction::new, BLOCK_BREAK),
            declare(InteractRate.class, InteractRate::new, BLOCK_BREAK),
            declare(InventoryDig.class, InventoryDig::new, BLOCK_BREAK)
    );

    private static final Map<CheckPhase, List<Declaration<?>>> BY_PHASE = index();

    private CheckRegistry() {}

    private static <T extends AbstractCheck> Declaration<T> declare(
            Class<T> type, Function<PlayerData, T> factory, CheckPhase... phases) {
        return new Declaration<>(type, factory, Set.of(phases));
    }

    private static Map<CheckPhase, List<Declaration<?>>> index() {
        Map<CheckPhase, List<Declaration<?>>> index = new EnumMap<>(CheckPhase.class);
        Set<String> seen = new HashSet<>();
        for (CheckPhase phase : CheckPhase.values()) {
            index.put(phase, new ArrayList<>());
        }
        for (Declaration<?> declaration : DECLARATIONS) {
            if (declaration.phases().isEmpty()) {
                throw new IllegalStateException(
                        "Check " + declaration.type().getSimpleName() + " declares no phase");
            }
            for (CheckPhase phase : declaration.phases()) {
                String key = phase + "/" + declaration.type().getName();
                if (!seen.add(key)) {
                    throw new IllegalStateException("Duplicate check declaration: " + key);
                }
                if (!phase.requiredType().isAssignableFrom(declaration.type())) {
                    throw new IllegalStateException("Check "
                            + declaration.type().getSimpleName()
                            + " is declared in phase "
                            + phase
                            + " but does not implement "
                            + phase.requiredType().getSimpleName());
                }
                index.get(phase).add(declaration);
            }
        }
        return index;
    }

    /**
     * Instantiates every check declared for {@code phase} into {@code map}, in declaration order.
     */
    @SuppressWarnings("unchecked")
    public static <T extends AbstractCheck> void fill(
            CheckPhase phase, ClassLoadingMap<T> map, PlayerData player) {
        for (Declaration<?> declaration : BY_PHASE.get(phase)) {
            AbstractCheck check = declaration.factory().apply(player);
            map.putAndMoveToLast((Class<? extends T>) declaration.type(), (T) check);
        }
    }

    /**
     * Every declared check class, in declaration order. Exposed for diagnostics and tests;
     * does not instantiate anything.
     */
    public static List<Class<?>> declaredTypes() {
        List<Class<?>> types = new ArrayList<>(DECLARATIONS.size());
        for (Declaration<?> declaration : DECLARATIONS) {
            types.add(declaration.type());
        }
        return Collections.unmodifiableList(types);
    }
}
