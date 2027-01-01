package cn.aeth520.yuki.pipeline.packets;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.state.player.InputSnapshot;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.entity.TrackedEntityHorse;
import cn.aeth520.yuki.pipeline.packets.abstracts.SessionPacketBridge;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.motion.engine.PredictionEngine;
import cn.aeth520.yuki.protocol.nms.vec.Vec2;

import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerInput;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientSteerVehicle;

public final class PacketPlayerSteer extends SessionPacketBridge {
    public PacketPlayerSteer() {
        super(PacketListenerPriority.LOWEST);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.STEER_VEHICLE) {
            PlayerSession player = getData(event.getUser());
            if (player == null) return;

            WrapperPlayClientSteerVehicle steer = new WrapperPlayClientSteerVehicle(event);

            float forwards = steer.getForward();
            float sideways = steer.getSideways();

            player.vehicleFrame.nextVehicleForward = forwards;
            player.vehicleFrame.nextVehicleHorizontal = sideways;

            this.tickPlayerWorld(player);
        } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_INPUT) {
            PlayerSession player = getData(event.getUser());
            if (player == null) return;

            WrapperPlayClientPlayerInput input = new WrapperPlayClientPlayerInput(event);
            byte forward = 0;
            byte sideways = 0;
            if (input.isForward()) {
                forward++;
            }

            if (input.isBackward()) {
                forward--;
            }

            if (input.isLeft()) {
                sideways++;
            }

            if (input.isRight()) {
                sideways--;
            }

            Vec2 inputVector = player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_5)
                    ? PredictionEngine.modifyInput(player, new Vec2(forward, sideways).normalized())
                    : new Vec2(forward * 0.98f, sideways * 0.98f);

            player.vehicleFrame.nextVehicleForward = inputVector.x();
            player.vehicleFrame.nextVehicleHorizontal = inputVector.y();

            if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_6)) {
                player.isSneaking = input.isShift();
            }

            player.packetState.inputSnapshot = new InputSnapshot(input.isForward(), input.isBackward(), input.isLeft(), input.isRight(), input.isJump(), input.isShift(), input.isSprint());
        } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_ROTATION) {
            PlayerSession player = getData(event.getUser());
            if (player == null || !player.inVehicle() || player.getClientVersion().isOlderThan(ClientVersion.V_1_21_2))
                return;

            this.tickPlayerWorld(player);
        }
    }

    private void tickPlayerWorld(PlayerSession player) {
        TrackedEntity riding = player.clientEntities.self.getRiding();

        if (player.packetState.receivedSteerVehicle && riding != null) {

            if ((riding.isBoat || riding.isHappyGhast || (riding instanceof TrackedEntityHorse horse && horse.hasSaddle())) &&
                    riding.passengers.get(0) == player.clientEntities.self &&

                    player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) &&

                    Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_9)) {
                return;
            }

            player.clientWorld.tickPlayerInPistonPushingArea();
            player.clientEntities.tick();

            player.vehicleFrame.lastDummy = true;

            int controllingEntityId = player.inVehicle() ? player.getRidingVehicleId() : player.entityID;
            player.firstBreadKB = player.checkIndex.getKnockback().calculateFirstBreadKnockBack(controllingEntityId, player.lastTransactionReceived.get());
            player.likelyKB = player.checkIndex.getKnockback().calculateRequiredKB(controllingEntityId, player.lastTransactionReceived.get(), false);

            if (player.firstBreadKB != null) {
                player.clientVelocity = player.firstBreadKB.vector;
            }
            if (player.likelyKB != null) {
                player.clientVelocity = player.likelyKB.vector;
            }

            player.firstBreadExplosion = player.checkIndex.getExplosion().getFirstBreadAddedExplosion(player.lastTransactionReceived.get());
            player.likelyExplosions = player.checkIndex.getExplosion().getPossibleExplosions(player.lastTransactionReceived.get(), false);

            player.checkIndex.getExplosion().forceExempt();
            player.checkIndex.getKnockback().forceExempt();

            player.lastX = player.x;
            player.lastY = player.y;
            player.lastZ = player.z;

            CuboidShape vehiclePos = player.clientEntities.self.getRiding().getPossibleCollisionBoxes();

            player.x = (vehiclePos.minX + vehiclePos.maxX) / 2;
            player.y = (vehiclePos.minY + vehiclePos.maxY) / 2;
            player.z = (vehiclePos.minZ + vehiclePos.maxZ) / 2;

            if (player.isSprinting != player.lastSprinting) {
                player.clientEntities.setSprintingAttribute(player.isSprinting);
            }
            player.lastSprinting = player.isSprinting;

            // 1.21.5+ 载具内冲刺属性会再次与服务端脱节
            if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_5)) {
                player.clientEntities.removeSprintingAttribute();
            }
        }

        player.packetState.receivedSteerVehicle = true;
    }

}
