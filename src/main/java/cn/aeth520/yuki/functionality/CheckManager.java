package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.combat.velocity.*;
import cn.aeth520.yuki.check.movement.noslow.NoSlowBlocking;
import cn.aeth520.yuki.check.movement.validation.MovementValidation;
import cn.aeth520.yuki.check.type.*;
import cn.aeth520.yuki.check.util.handler.*;
import cn.aeth520.yuki.listener.packets.PacketEntityReplication;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.latency.CompensatedCooldown;
import cn.aeth520.yuki.util.latency.CompensatedInventory;
import cn.aeth520.yuki.util.update.*;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import org.bukkit.Bukkit;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;

import java.util.*;
import java.util.function.Consumer;

public final class CheckManager {
    private final Map<Class<? extends PostPredictionCheck>, PostPredictionCheck> preViaPostPredictionChecks;
    private final Map<Class<? extends PacketCheck>, PacketCheck> preViaPacketChecks;
    private final Map<Class<? extends PacketCheck>, PacketCheck> packetChecks;
    private final Map<Class<? extends PositionCheck>, PositionCheck> positionCheck;
    private final Map<Class<? extends RotationCheck>, RotationCheck> rotationCheck;
    private final Map<Class<? extends VehicleCheck>, VehicleCheck> vehicleCheck;
    private final Map<Class<? extends PacketCheck>, PacketCheck> prePredictionChecks;
    private final Map<Class<? extends BlockBreakCheck>, BlockBreakCheck> blockBreakChecks;
    private final Map<Class<? extends BlockPlaceCheck>, BlockPlaceCheck> blockPlaceCheck;
    private final Map<Class<? extends PostPredictionCheck>, PostPredictionCheck> postPredictionCheck;
    public final Map<Class<? extends AbstractCheck>, AbstractCheck> allChecks;
    private boolean inited;
    private PacketEntityReplication packetEntityReplication;
    private CompensatedInventory inventory;

    public CheckManager(PlayerData player) {
        this.packetChecks = new LinkedHashMap<>();
        this.preViaPacketChecks = new LinkedHashMap<>();
        this.positionCheck = new LinkedHashMap<>();
        this.rotationCheck = new LinkedHashMap<>();
        this.vehicleCheck = new LinkedHashMap<>();
        this.preViaPostPredictionChecks = new LinkedHashMap<>();
        this.postPredictionCheck = new LinkedHashMap<>();
        this.prePredictionChecks = new LinkedHashMap<>();
        this.blockPlaceCheck = new LinkedHashMap<>();
        this.blockBreakChecks = new LinkedHashMap<>();

        CheckRegistry.fill(CheckPhase.PACKET, packetChecks, player);
        CheckRegistry.fill(CheckPhase.PRE_VIA_PACKET, preViaPacketChecks, player);
        CheckRegistry.fill(CheckPhase.PRE_PREDICTION, prePredictionChecks, player);
        CheckRegistry.fill(CheckPhase.POSITION, positionCheck, player);
        CheckRegistry.fill(CheckPhase.ROTATION, rotationCheck, player);
        CheckRegistry.fill(CheckPhase.VEHICLE, vehicleCheck, player);
        CheckRegistry.fill(CheckPhase.PRE_VIA_POST_PREDICTION, preViaPostPredictionChecks, player);
        CheckRegistry.fill(CheckPhase.POST_PREDICTION, postPredictionCheck, player);
        CheckRegistry.fill(CheckPhase.BLOCK_PLACE, blockPlaceCheck, player);
        CheckRegistry.fill(CheckPhase.BLOCK_BREAK, blockBreakChecks, player);

        this.allChecks = buildAllChecks();
        this.init();
    }

    private Map<Class<? extends AbstractCheck>, AbstractCheck> buildAllChecks() {
        Map<Class<? extends AbstractCheck>, AbstractCheck> all = new LinkedHashMap<>();
        all.putAll(positionCheck);
        all.putAll(rotationCheck);
        all.putAll(vehicleCheck);
        all.putAll(postPredictionCheck);
        all.putAll(preViaPostPredictionChecks);
        all.putAll(prePredictionChecks);
        all.putAll(blockPlaceCheck);
        all.putAll(blockBreakChecks);
        all.putAll(packetChecks);
        all.putAll(preViaPacketChecks);
        return all;
    }

    // --- Type-safe accessors ---

    @SuppressWarnings("unchecked")
    public <T extends PositionCheck> T getPositionCheck(Class<T> check) {
        return (T) positionCheck.get(check);
    }

    @SuppressWarnings("unchecked")
    public <T extends RotationCheck> T getRotationCheck(Class<T> check) {
        return (T) rotationCheck.get(check);
    }

    @SuppressWarnings("unchecked")
    public <T extends BlockBreakCheck> T getBlockBreakChecks(Class<T> check) {
        return (T) blockBreakChecks.get(check);
    }

    @SuppressWarnings("unchecked")
    public <T extends AbstractCheck> T getCheck(Class<T> check) {
        return (T) allChecks.get(check);
    }

    @SuppressWarnings("unchecked")
    public <T extends AbstractCheck> Collection<T> getChecks(CheckType type) {
        List<AbstractCheck> list = new ArrayList<>();
        for (AbstractCheck check : allChecks.values()) {
            if (check.getCheckType() == type) {
                list.add(check);
            }
        }
        return (Collection<T>) list;
    }

    @SuppressWarnings("unchecked")
    public <T extends PacketCheck> T getPacketCheck(Class<T> check) {
        return (T) packetChecks.get(check);
    }

    @SuppressWarnings("unchecked")
    public <T extends BlockPlaceCheck> T getBlockPlaceCheck(Class<T> check) {
        return (T) blockPlaceCheck.get(check);
    }

    @SuppressWarnings("unchecked")
    public <T extends PacketCheck> T getPrePredictionCheck(Class<T> check) {
        return (T) prePredictionChecks.get(check);
    }

    @SuppressWarnings("unchecked")
    public <T extends PostPredictionCheck> T getPostPredictionCheck(Class<T> check) {
        return (T) postPredictionCheck.get(check);
    }

    public PacketEntityReplication getEntityReplication() {
        if (packetEntityReplication == null) {
            packetEntityReplication = getCheck(PacketEntityReplication.class);
        }
        return packetEntityReplication;
    }

    public CompensatedInventory getInventory() {
        if (inventory == null) {
            inventory = getCheck(CompensatedInventory.class);
        }
        return inventory;
    }

    public VelocityExplosion getExplosionHandler() {
        return getCheck(VelocityExplosion.class);
    }

    public VelocityIgnore getKnockbackHandler() {
        return getCheck(VelocityIgnore.class);
    }

    public CompensatedCooldown getCompensatedCooldown() {
        return getPositionCheck(CompensatedCooldown.class);
    }

    public NoSlowBlocking getNoSlow() {
        return getCheck(NoSlowBlocking.class);
    }

    public SetbackTeleportUtil getSetbackUtil() {
        return getCheck(SetbackTeleportUtil.class);
    }

    public PredictionDebugHandler getMotionDebugHandler() {
        return getCheck(PredictionDebugHandler.class);
    }

    public RotationDebugHandler getRotationDebugHandler() {
        return getRotationCheck(RotationDebugHandler.class);
    }

    public MovementValidation getMovementValidation() {
        return getCheck(MovementValidation.class);
    }

    // --- Dispatch ---

    /**
     * Runs {@code action} over every check in {@code bucket}, in registration order. A check may be
     * registered under several buckets; each bucket holds its own instance, so this never invokes
     * the same instance twice for one event.
     */
    private static <T> void dispatch(Map<Class<? extends T>, T> bucket, Consumer<? super T> action) {
        for (T check : bucket.values()) {
            action.accept(check);
        }
    }

    public void onPrePredictionReceivePacket(PacketReceiveEvent packet) {
        Consumer<PacketCheck> consumer = i -> i.onPacketReceive(packet);
        dispatch(prePredictionChecks, consumer);
        dispatch(blockBreakChecks, consumer);
    }

    public void onPacketReceive(PacketReceiveEvent packet) {
        Consumer<PacketCheck> consumer = i -> i.onPacketReceive(packet);
        dispatch(packetChecks, consumer);
        dispatch(postPredictionCheck, consumer);
        dispatch(blockPlaceCheck, consumer);
        // The PRE_VIA_PACKET bucket is dispatched separately by onPreViaPacketReceive and must not
        // be dispatched again here; otherwise its checks would run twice per packet and their
        // buffers would grow at double rate.
    }

    public void onPreViaPacketReceive(PacketReceiveEvent packet) {
        Consumer<PacketCheck> consumer = i -> i.onPacketReceive(packet);
        dispatch(preViaPacketChecks, consumer);
        dispatch(preViaPostPredictionChecks, consumer);
        dispatch(blockBreakChecks, consumer);
    }

    public void onPacketSend(PacketSendEvent packet) {
        Consumer<PacketCheck> consumer = i -> i.onPacketSend(packet);
        dispatch(prePredictionChecks, consumer);
        dispatch(packetChecks, consumer);
        dispatch(postPredictionCheck, consumer);
    }

    public void onPreViaPacketSend(PacketSendEvent packet) {
        Consumer<PacketCheck> consumer = i -> i.onPacketSend(packet);
        dispatch(preViaPacketChecks, consumer);
        dispatch(preViaPostPredictionChecks, consumer);
        dispatch(blockBreakChecks, consumer);
    }

    public void onPositionUpdate(PositionUpdate position) {
        Consumer<PositionCheck> consumer = check -> check.onPositionUpdate(position);
        dispatch(positionCheck, consumer);
    }

    public void onRotationUpdate(RotationUpdate rotation) {
        Consumer<RotationCheck> consumer = check -> check.process(rotation);
        dispatch(rotationCheck, consumer);
        dispatch(blockPlaceCheck, consumer);
    }

    public void onVehiclePositionUpdate(VehiclePositionUpdate update) {
        Consumer<VehicleCheck> consumer = check -> check.process(update);
        dispatch(vehicleCheck, consumer);
    }

    public void onPredictionFinish(PredictionComplete complete) {
        Consumer<PostPredictionCheck> consumer = check -> check.onPredictionComplete(complete);
        dispatch(postPredictionCheck, consumer);
        dispatch(blockPlaceCheck, consumer);
        dispatch(preViaPostPredictionChecks, consumer);
    }

    public void onBlockPlace(BlockPlace place) {
        Consumer<BlockPlaceCheck> consumer = check -> check.onBlockPlace(place);
        dispatch(blockPlaceCheck, consumer);
    }

    public void onPostFlyingBlockPlace(BlockPlace place) {
        Consumer<BlockPlaceCheck> consumer = check -> check.onPostFlyingBlockPlace(place);
        dispatch(blockPlaceCheck, consumer);
    }

    public void onBlockBreak(BlockBreak blockBreak) {
        Consumer<BlockBreakCheck> consumer = i -> i.onBlockBreak(blockBreak);
        dispatch(blockBreakChecks, consumer);
    }

    public void onPostFlyingBlockBreak(BlockBreak blockBreak) {
        Consumer<BlockBreakCheck> consumer = i -> i.onPostFlyingBlockBreak(blockBreak);
        dispatch(blockBreakChecks, consumer);
    }

    // --- Init ---

    private void init() {
        if (inited) return;
        inited = true;
        Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
            Set<String> permissionNames = new LinkedHashSet<>();
            for (AbstractCheck check : allChecks.values()) {
                if (check.isUtilityClass()) continue;
                String configName = check.getConfigName();
                if (configName != null && !configName.isEmpty()) {
                    permissionNames.add("yuki.exempt." + configName.toLowerCase());
                }
            }
            PluginManager pluginManager = Bukkit.getPluginManager();
            for (String permissionName : permissionNames) {
                try {
                    Permission permission = pluginManager.getPermission(permissionName);
                    if (permission == null) {
                        pluginManager.addPermission(new Permission(permissionName, PermissionDefault.FALSE));
                    } else {
                        permission.setDefault(PermissionDefault.FALSE);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        });
    }
}
