package cn.aeth520.yuki.check.movement.noslow;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.block.collision.datatypes.SimpleCollisionBox;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.player.inventory.InventoryMoveClick;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.type.PositionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.materials.Materials;
import cn.aeth520.yuki.util.update.PositionUpdate;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.potion.PotionTypes;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.jetbrains.annotations.NotNull;

/**
 * Web or liquid slowdown that the client ignores.
 */
@CheckData(
        name = "NoSlowWeb",
        type = CheckType.NOSLOW,
        configName = "NoSlowWeb",
        description = "Web or liquid slowdown that the client ignores",
        experimental = true
)
public final class NoSlowWeb extends Check implements PositionCheck, PacketCheck {
    public static final BlockFace[] relatives = new BlockFace[]{
            BlockFace.EAST,
            BlockFace.NORTH,
            BlockFace.SOUTH,
            BlockFace.WEST,
            BlockFace.NORTH_EAST,
            BlockFace.NORTH_WEST,
            BlockFace.SOUTH_EAST,
            BlockFace.SOUTH_WEST
    };
    private static final Material webMaterial;

    static {
        if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_13)) {
            webMaterial = Material.COBWEB;
        } else {
            webMaterial = Material.valueOf("WEB");
        }
    }

    private double preMotionY = 0.0D;

    public NoSlowWeb(@NotNull PlayerData player) {
        super(player);
    }

    @Override
    public void onPositionUpdate(PositionUpdate update) {
        if (update.isTeleport()) {
            return;
        }

        final Vector3d to = update.getTo();
        final Vector3d from = update.getFrom();

        if (isExempt(ExemptType.ELYTRA_FLYING, ExemptType.RESPAWN, ExemptType.INVALID_GAMEMODE, ExemptType.FLYING, ExemptType.CLIENT_ANTICHEAT, ExemptType.TELEPORT, ExemptType.GSIT_ACTION, ExemptType.BREWERRY_PUSH, ExemptType.BED)) {
            return;
        }

        if (player.getBukkitPlayer() == null) {
            return;
        }

        final double walkSpeed = player.getBukkitPlayer().getWalkSpeed();

        if (Math.abs(walkSpeed - 0.2F) > 0.02F) {
            return;
        }

        // Player state must be snapshotted before scheduling: by the time runTask executes on the
        // main thread the knockback/velocity state has expired, and judging a position update from
        // "execution time" state misfires (e.g. cleared knockback collapses the vertical limit from
        // 0.25 to 0.1)
        final boolean groundNow = player.isOnGround();
        final boolean hasKnockback = player.getLikelyKB() != null;
        final int velocityTick = player.velocitySinceTick;
        final boolean sneakingNow = player.isSneaking();
        final boolean sprintingNow = player.isSprinting();
        final boolean glidingNow = player.isGliding();
        final boolean explosionNow = player.getPredictedVelocity().isExplosion();
        final int speedLevel = player.getCompensatedEntities().getSelf().getPotionEffectLevel(PotionTypes.SPEED).orElse(0);
        float moveSpeedRaw = (float) player.getCompensatedEntities().getSelf().getAttributeValue(Attributes.MOVEMENT_SPEED);
        if (!sprintingNow) {
            moveSpeedRaw *= 1.3f;
        }
        final float moveSpeed = moveSpeedRaw;

        double horizontalVel = 0;
        final InventoryMoveClick invCheck = player.getCheckManager().getCheck(InventoryMoveClick.class);
        if (invCheck != null && !invCheck.getVelocityData().isEmpty()) {
            horizontalVel = invCheck.getHorizontalVelocity();
        }
        final double horizontalVelocity = horizontalVel;

        final double motY = to.getY() - from.getY();
        final double distance = MathUtil.getHorizontalDistance(from, to);
        final WrappedBlockState toBlock = player.getCompensatedWorld().getBlock(to.toVector3i());
        final SimpleCollisionBox aabb =
                player.getBoundingBox().copy().expand(1.5, 0, 1.5);
        final boolean nearSoulBlock = player.getCompensatedWorld().getBlock(
                aabb.getMinX(), aabb.getMinY(), aabb.getMinZ()
        ).getType() == StateTypes.SOUL_SAND;

        Location bukkitLocation = new Location(player.getBukkitPlayer().getWorld(), from.getX(), from.getY(), from.getZ());
        Block a = bukkitLocation.getBlock();
        Block b = bukkitLocation.getBlock().getRelative(BlockFace.UP);

        // Update immediately so queued position updates cannot make runTask read the same stale value
        final double lastMotionY = this.preMotionY;
        this.preMotionY = motY;

        Bukkit.getScheduler().runTask(Yuki.getInstance(), () -> {
            if (a.getType() == Material.AIR && a.getRelative(BlockFace.DOWN).getType() == webMaterial) {
                if (groundNow) {
                    boolean pass = false;
                    Block down = bukkitLocation.getBlock().getRelative(BlockFace.DOWN);
                    for (BlockFace face : relatives) {
                        Block downrel = down.getRelative(face);
                        if (downrel.getType() != Material.AIR && downrel.getType() != webMaterial) {
                            pass = true;
                        }
                    }
                    if (to.getY() < from.getY()) {
                        pass = true;
                    }
                    if (from.getY() % 1D != 0D) {
                        pass = true;
                    }
                    if (!pass) {
                        reportViolation("(Spoof)\nval= " + (to.getY() - from.getY()));
                    }
                }
            }

            if (a.getType() == webMaterial || b.getType() == webMaterial) {
                // (VertB) Judge the vertical limit from the snapshotted knockback state
                if (motY != 0) {
                    double maxSpeed = hasKnockback ? 0.25 : 0.1;
                    if (Math.abs(motY) > maxSpeed && Math.abs(motY) >= Math.abs(lastMotionY) && !Materials.isStairs(toBlock.getType()) && !nearSoulBlock) {
                        if (reportViolation("(VertB)\nd= " + Math.round(motY * 1000) / 1000F)) {
                            if (Math.random() < 0.5 || motY > 0.5) {
                                player.getSetbackTeleportUtil().executeTeleport(player.getLocationData().clone().add(0, 0.5, 0));
                                player.onPacketCancel();
                                player.mitigateDamage();
                            }
                        }
                    }
                }

                // (HorA/HorB) Derive the limit from the snapshotted velocity/knockback/state
                double limit = 0.121;
                if (velocityTick <= 10) {
                    limit += 0.9;
                }
                limit += speedLevel * 0.005;
                limit += horizontalVelocity;
                if (explosionNow) {
                    limit += 3.5;
                }

                if (sneakingNow && groundNow) {
                    limit -= 0.06;
                }
                if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)) {
                    if (glidingNow) {
                        limit += 0.2;
                    }
                }
                if (moveSpeed > 0.14) {
                    limit += 0.3;
                }
                if (toBlock.getType() == StateTypes.COBWEB) {
                    if (distance > limit) {
                        reportViolation("(HorA)\nd= " + Math.round(distance * 1000) / 1000F);
                    }
                    if (!groundNow && to.getY() < from.getY()) {
                        limit = 0.075;
                        if (velocityTick <= 10) {
                            limit += 0.9;
                        }
                        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)) {
                            limit += 0.01;
                        }
                        if (distance > limit) {
                            reportViolation("(HorB)\nd= " + Math.round(distance * 1000) / 1000F);

                        }
                    }
                }
            }
        });
    }

}
