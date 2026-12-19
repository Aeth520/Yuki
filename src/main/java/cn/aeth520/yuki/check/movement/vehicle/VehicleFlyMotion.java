package cn.aeth520.yuki.check.movement.vehicle;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientVehicleMove;

/**
 * Invalid Vehicle Motion.
 */
@CheckData(
        name = "VehicleFlyMotion",
        type = CheckType.VEHICLE,
        configName = "VehicleFlyMotion",
        description = "Invalid Vehicle Motion",
        decay = 0.25,
        setback = 12
)
public final class VehicleFlyMotion extends Check implements PacketCheck {
    private WrapperPlayClientVehicleMove vehicleMove;
    private boolean lastGround;
    private int ticks;
    private double lastY;
    private boolean lastGravity;

    public VehicleFlyMotion(PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.VEHICLE_MOVE) {
            vehicleMove = new WrapperPlayClientVehicleMove(event);

            if (player.packetStateData.lastPacketWasTeleport) return;

            double deltaY = vehicleMove.getPosition().getY() - lastY;

            if (player.bukkitPlayer == null) {
                return;
            }

            if (player.inVehicle() && player.bukkitPlayer.getVehicle() != null) {
                final String entityName = player.compensatedEntities.getSelf().getRiding().getType().getName().toString();

                final boolean gravity = player.compensatedEntities.getSelf().getRiding().hasGravity;
                final boolean ground = player.bukkitPlayer.getVehicle().isOnGround();
                final boolean isBoat = player.compensatedEntities.getSelf().getRiding().isBoat();

                if (gravity && lastGravity) {
                    if (++ticks > 3) {
                        boolean flagged = false;

                        if (deltaY > 2.5 && isBoat && !ground && !lastGround) {
                            flagged = reportViolation("Moving upwards \ndy= " + deltaY + "\ntype= " + entityName);
                        } else if (deltaY > 4 && isBoat && player.getY() > player.getLastY()) {
                            flagged = reportViolation("Moving upwards (2) \ndy= " + deltaY + "\ntype= " + entityName);
                        } else if (deltaY > 7.5 && player.getY() > player.getLastY()) {
                            flagged = reportViolation("Moving upwards (3) \ndy= " + deltaY + "\ntype= " + entityName);
                        }

                        if (flagged) {
                            event.setCancelled(true);
                            player.onPacketCancel();
                            applySetbackIfOverThreshold();
                            setLast(ground);
                            player.bukkitPlayer.leaveVehicle();
                            return;
                        }
                    }
                }
                lastGravity = gravity;
                setLast(ground);
            }

            if (player.getRidingVehicleId() == -1) {
                ticks = 0;
            }
        }
    }

    private void setLast(boolean ground) {
        lastGround = ground;
        lastY = vehicleMove.getPosition().getY();
    }
}
