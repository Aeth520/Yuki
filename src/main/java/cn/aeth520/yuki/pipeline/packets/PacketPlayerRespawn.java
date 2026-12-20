package cn.aeth520.yuki.pipeline.packets;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.movement.elytra.ElytraFrequency;
import cn.aeth520.yuki.state.movement.EntitySnapshot;
import cn.aeth520.yuki.state.player.InputSnapshot;
import cn.aeth520.yuki.entity.TrackedEntitySelf;
import cn.aeth520.yuki.pipeline.packets.abstracts.AbstractPacketListener;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.enums.Pose;

import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerJoinGame;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerRespawn;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateHealth;

import java.util.List;
import java.util.Objects;

public class PacketPlayerRespawn extends AbstractPacketListener {
    private static final byte KEEP_ATTRIBUTES = 1;
    private static final byte KEEP_TRACKED_DATA = 2;
    private static final byte KEEP_ALL = 3;

    public PacketPlayerRespawn() {
        super(PacketListenerPriority.HIGH);
    }

    private boolean hasFlag(WrapperPlayServerRespawn respawn, byte flag) {
        if (flag == KEEP_ATTRIBUTES) {

            if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isOlderThan(ServerVersion.V_1_15)) {
                return false;
            }
        } else if (flag == KEEP_TRACKED_DATA) {
            if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isOlderThan(ServerVersion.V_1_15)) {
                return true;
            }
        }

        return (respawn.getKeptData() & flag) != 0;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.UPDATE_HEALTH) {
            WrapperPlayServerUpdateHealth health = new WrapperPlayServerUpdateHealth(event);

            PlayerSession player = getData(event.getUser());
            if (player == null) return;
            if (player.packetState.lastFood == health.getFood()
                    && player.packetState.lastHealth == health.getHealth()
                    && player.packetState.lastSaturation == health.getFoodSaturation()
                    && Yuki.getInstance().getPacketEventsManager().getServerVersion().isOlderThan(ServerVersion.V_1_9))
                return;

            player.packetState.lastFood = health.getFood();
            player.packetState.lastHealth = health.getHealth();
            player.packetState.lastSaturation = health.getFoodSaturation();

            player.sendTransaction();

            // The food value must be bound to the transaction just sent (lastTransactionSent), not
            // to the previously received one (lastTransactionReceived); otherwise a high-latency
            // player whose hunger drops is misreported by SprintWater as "sprinting while hungry".
            if (health.getFood() == 20) {
                player.latencyUtils.addRealTimeTask(player.lastTransactionSent.get(), () -> player.food = 20);
            } else {
                player.latencyUtils.addRealTimeTask(player.lastTransactionSent.get() + 1, () -> player.food = health.getFood());
            }

            if (health.getHealth() <= 0) {
                player.latencyUtils.addRealTimeTask(player.lastTransactionSent.get(), () -> player.clientEntities.self.isDead = true);
            } else {
                player.latencyUtils.addRealTimeTask(player.lastTransactionSent.get() + 1, () -> player.clientEntities.self.isDead = false);
            }

            event.getTasksAfterSend().add(player::sendTransaction);
        }

        if (event.getPacketType() == PacketType.Play.Server.JOIN_GAME) {
            PlayerSession player = getData(event.getUser());
            if (player == null) return;

            WrapperPlayServerJoinGame joinGame = new WrapperPlayServerJoinGame(event);
            player.gamemode = joinGame.getGameMode();
            player.entityID = joinGame.getEntityId();
            player.dimensionType = joinGame.getDimensionType();
            player.worldName = joinGame.getWorldName();

            if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isOlderThan(ServerVersion.V_1_17))
                return;
            player.clientWorld.setDimension(joinGame.getDimensionType());
        }

        if (event.getPacketType() == PacketType.Play.Server.RESPAWN) {
            WrapperPlayServerRespawn respawn = new WrapperPlayServerRespawn(event);

            PlayerSession player = getData(event.getUser());
            if (player == null) return;

            List<Runnable> tasks = event.getTasksAfterSend();
            tasks.add(player::sendTransaction);

            player.getSetbackTeleportUtil().hasAcceptedSpawnTeleport = false;
            player.getSetbackTeleportUtil().lastKnownGoodPosition = null;

            if (isWorldChange(player, respawn)) {
                player.clientEntities.serverPositionsMap.clear();
            }

            player.latencyUtils.addRealTimeTask(player.lastTransactionSent.get() + 1, () -> {
                if (player.getClientVersion().isOlderThan(ClientVersion.V_1_16) || player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_20)) {
                    player.isSneaking = false;
                }

                player.lastOnGround = false;
                player.clientClaimsLastOnGround = false;
                player.onGround = false;
                player.isInBed = false;
                player.packetState.setSlowedByUsingItem(false);
                player.packetState.packetPlayerOnGround = false;
                player.packetState.lastClaimedPosition = new Vector3d();
                player.filterMojangStupidityOnMojangStupidity = new Vector3d();
                player.isAttacking = false;
                player.respawn = true;
                player.worldChange = true;

                player.respawnTick = 0;
                boolean keepTrackedData = this.hasFlag(respawn, KEEP_TRACKED_DATA);

                if (!keepTrackedData) {
                    player.powderSnowFrozenTicks = 0;
                    player.clientEntities.self.hasGravity = true;
                    player.playerEntityHasGravity = true;
                    player.packetState.inputSnapshot = new InputSnapshot(false, false, false, false, false, false, false);
                    player.checkManager.getCheck(ElytraFrequency.class).exempt = true;

                    if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_19_4)) {
                        player.isSprinting = false;
                    } else {
                        player.lastSprintingForSpeed = false;
                    }
                }

                if (isWorldChange(player, respawn)) {
                    player.clientEntities.entityMap.clear();
                    player.clientWorld.activePistons.clear();
                    player.clientWorld.openShulkerBoxes.clear();
                    player.clientWorld.chunks.clear();
                    player.clientWorld.isRaining = false;
                }
                player.dimensionType = respawn.getDimensionType();
                player.worldName = respawn.getWorldName().orElse(null);

                player.clientEntities.serverPlayerVehicle = null;
                player.clientEntities.self = new TrackedEntitySelf(player, player.clientEntities.self);
                player.clientEntities.selfTrackedEntity = new EntitySnapshot(0, 0, 0, 0, 0, EntityTypes.PLAYER, player.lastTransactionSent.get());

                if (player.getClientVersion().isOlderThan(ClientVersion.V_1_14)) {
                    player.isSprinting = false;

                    player.clientEntities.hasSprintingAttributeEnabled = false;
                }
                player.pose = Pose.STANDING;
                player.clientVelocity = new Vec3d();
                player.gamemode = respawn.getGameMode();
                if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_17)) {
                    player.clientWorld.setDimension(respawn.getDimensionType());
                }

                if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_16) && !this.hasFlag(respawn, KEEP_ATTRIBUTES)) {
                    player.clientEntities.self.resetAttributes();
                    player.clientEntities.hasSprintingAttributeEnabled = false;
                }
            });
        }
    }

    private boolean isWorldChange(PlayerSession player, WrapperPlayServerRespawn respawn) {
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_16) && Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThan(ServerVersion.V_1_16)) {
            return !Objects.equals(respawn.getWorldName().orElse(null), player.worldName);
        }

        ClientVersion version = Yuki.getInstance().getPacketEventsManager().getServerVersion().toClientVersion();
        return respawn.getDimensionType().getId(version) != player.dimensionType.getId(version)
                || !Objects.equals(respawn.getDimensionType().getName(), player.dimensionType.getName());
    }
}
