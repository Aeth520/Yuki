package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.entity.*;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.util.Vector3d;

/**
 * Yeah, I know this is a bad class
 * I just can't figure out how to PR it to PacketEvents due to babies, slimes, and other irregularities
 * <p>
 * I could PR a ton of classes in order to accomplish it but then no one would use it
 * (And even if they did they would likely be breaking my license...)
 */
public final class BoundingBoxSize {
    public static float getWidth(PlayerSession player, TrackedEntity packetEntity) {
        if (packetEntity.type == EntityTypes.TURTLE && packetEntity.isBaby) return 0.36f;
        return getWidthMinusBaby(player, packetEntity) * (packetEntity.isBaby ? 0.5f : 1f);
    }

    private static float getWidthMinusBaby(PlayerSession player, TrackedEntity packetEntity) {
        final EntityType type = packetEntity.type;
        if (EntityTypes.AXOLOTL.equals(type)) {
            return 0.75f;
        } else if (EntityTypes.PANDA.equals(type)) {
            return 1.3f;
        } else if (EntityTypes.BAT.equals(type) || EntityTypes.PARROT.equals(type) || EntityTypes.COD.equals(type) || EntityTypes.EVOKER_FANGS.equals(type) || EntityTypes.TROPICAL_FISH.equals(type) || EntityTypes.FROG.equals(type)) {
            return 0.5f;
        } else if (EntityTypes.ARMADILLO.equals(type) || EntityTypes.BEE.equals(type) || EntityTypes.PUFFERFISH.equals(type) || EntityTypes.SALMON.equals(type) || EntityTypes.SNOW_GOLEM.equals(type) || EntityTypes.CAVE_SPIDER.equals(type)) {
            return 0.7f;
        } else if (EntityTypes.WITHER_SKELETON.equals(type)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 0.7f : 0.72f;
        } else if (EntityTypes.WITHER_SKULL.equals(type) || EntityTypes.SHULKER_BULLET.equals(type)) {
            return 0.3125f;
        } else if (EntityTypes.HOGLIN.equals(type) || EntityTypes.ZOGLIN.equals(type)) {
            return 1.3964844f;
        } else if (EntityTypes.SKELETON_HORSE.equals(type) || EntityTypes.ZOMBIE_HORSE.equals(type) || EntityTypes.HORSE.equals(type) || EntityTypes.DONKEY.equals(type) || EntityTypes.MULE.equals(type)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 1.3964844f : 1.4f;
        } else if (EntityTypes.isTypeInstanceOf(type, EntityTypes.BOAT)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 1.375f : 1.5f;
        } else if (EntityTypes.HAPPY_GHAST.equals(type)) {
            return 4.0f;
        } else if (EntityTypes.CHICKEN.equals(type) || EntityTypes.ENDERMITE.equals(type) || EntityTypes.SILVERFISH.equals(type) || EntityTypes.VEX.equals(type) || EntityTypes.TADPOLE.equals(type)) {
            return 0.4f;
        } else if (EntityTypes.RABBIT.equals(type)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 0.4f : 0.6f;
        } else if (EntityTypes.CREAKING.equals(type)
                || EntityTypes.STRIDER.equals(type)
                || EntityTypes.COW.equals(type)
                || EntityTypes.SHEEP.equals(type)
                || EntityTypes.MOOSHROOM.equals(type)
                || EntityTypes.PIG.equals(type)
                || EntityTypes.LLAMA.equals(type)
                || EntityTypes.DOLPHIN.equals(type)
                || EntityTypes.WITHER.equals(type)
                || EntityTypes.TRADER_LLAMA.equals(type)
                || EntityTypes.WARDEN.equals(type)
                || EntityTypes.GOAT.equals(type)) {
            return 0.95f;
        } else if (EntityTypes.PHANTOM.equals(type)) {
            if (packetEntity instanceof TrackedEntitySizeable sizeable) {
                return 0.9f + sizeable.size * 0.2f;
            }

            return 1.5f;
        } else if (packetEntity instanceof TrackedEntityGuardian packetEntityGuardian) {
            return packetEntityGuardian.isElder ? 1.9975f : 0.85f;
        } else if (EntityTypes.END_CRYSTAL.equals(type)) {
            return 2f;
        } else if (EntityTypes.ENDER_DRAGON.equals(type)) {
            return 18.35f;
        } else if (EntityTypes.FIREBALL.equals(type)) {
            return 1f;
        } else if (EntityTypes.GHAST.equals(type)) {
            return 4f;
        } else if (EntityTypes.GIANT.equals(type)) {
            return 3.6f;
        } else if (EntityTypes.GUARDIAN.equals(type)) {
            return 0.85f;
        } else if (EntityTypes.IRON_GOLEM.equals(type)) {
            return 1.4f;
        } else if (EntityTypes.MAGMA_CUBE.equals(type)) {
            if (packetEntity instanceof TrackedEntitySizeable sizeable) {
                float size = sizeable.size;
                return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_20_5)
                        ? 0.52f * size : player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)
                        ? 2.04f * (0.255f * size)
                        : 0.51000005f * size;
            }

            return 0.98f;
        } else if (EntityTypes.isTypeInstanceOf(type, EntityTypes.MINECART_ABSTRACT)) {
            return 0.98f;
        } else if (EntityTypes.PLAYER.equals(type)) {
            return 0.61f;
        } else if (EntityTypes.POLAR_BEAR.equals(type)) {
            return 1.4f;
        } else if (EntityTypes.RAVAGER.equals(type)) {
            return 1.95f;
        } else if (EntityTypes.SHULKER.equals(type)) {
            return 1f;
        } else if (EntityTypes.SLIME.equals(type)) {
            if (packetEntity instanceof TrackedEntitySizeable sizeable) {
                float size = sizeable.size;
                return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_20_5)
                        ? 0.52f * size : player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)
                        ? 2.04f * (0.255f * size) : 0.51000005f * size;
            }

            return 0.3125f;
        } else if (EntityTypes.SMALL_FIREBALL.equals(type)) {
            return 0.3125f;
        } else if (EntityTypes.SPIDER.equals(type)) {
            return 1.4f;
        } else if (EntityTypes.SQUID.equals(type)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 0.8f : 0.95f;
        } else if (EntityTypes.TURTLE.equals(type)) {
            return 1.2f;
        } else if (EntityTypes.ALLAY.equals(type)) {
            return 0.35f;
        } else if (EntityTypes.SNIFFER.equals(type)) {
            return 1.9f;
        } else if (EntityTypes.CAMEL.equals(type)) {
            return 1.7f;
        } else if (EntityTypes.WIND_CHARGE.equals(type)) {
            return 0.3125f;
        } else if (EntityTypes.ARMOR_STAND.equals(type)) {
            return 0.5F;
        } else if (EntityTypes.FALLING_BLOCK.equals(type)) {
            return 0.98F;
        } else if (EntityTypes.FIREWORK_ROCKET.equals(type)) {
            return 0.25F;
        }
        return 0.6f;
    }

    public static Vector3d getRidingOffsetFromVehicle(TrackedEntity entity, PlayerSession player) {
        CuboidShape box = entity.getPossibleCollisionBoxes();
        double x = (box.maxX + box.minX) / 2d;
        double y = box.minY;
        double z = (box.maxZ + box.minZ) / 2d;

        if (entity instanceof TrackedEntityTrackYaw entityYaw) {

            if (EntityTypes.isTypeInstanceOf(entity.getType(), EntityTypes.BOAT)) {
                float seatOffset = 0f;
                float ridingOffset = (float) (getPassengerRidingOffset(player, entity) - 0.35f);

                if (!entity.passengers.isEmpty()) {
                    int seatIndex = entity.passengers.indexOf(player.clientEntities.getSelf());
                    if (seatIndex == 0) {
                        seatOffset = 0.2f;
                    } else if (seatIndex == 1) {
                        seatOffset = -0.6f;
                    }
                }

                Vector3d offset = new Vector3d(seatOffset, 0d, 0d);
                offset = yRot(MathUtil.radians(-entityYaw.interpYaw) - ((float) Math.PI / 2f), offset);
                return new Vector3d(x + offset.x, y + (double) ridingOffset, z + offset.z);
            } else if (entity.getType() == EntityTypes.LLAMA) {
                float cosYaw = player.trigHandler.cos(MathUtil.radians(entityYaw.interpYaw));
                float sinYaw = player.trigHandler.sin(MathUtil.radians(entityYaw.interpYaw));
                return new Vector3d(x + (double) (0.3f * sinYaw), y + getPassengerRidingOffset(player, entity) - 0.35f, z + (double) (0.3f * cosYaw));
            } else if (entity.getType() == EntityTypes.CHICKEN) {
                float sinYaw = player.trigHandler.sin(MathUtil.radians(entityYaw.interpYaw));
                float cosYaw = player.trigHandler.cos(MathUtil.radians(entityYaw.interpYaw));
                y = y + (getHeight(player, entity) * 0.5f);
                return new Vector3d(x + (double) (0.1f * sinYaw), y - 0.35f, z - (double) (0.1f * cosYaw));
            }
        }

        return new Vector3d(x, y + getPassengerRidingOffset(player, entity) - 0.35f, z);
    }

    private static Vector3d yRot(float yaw, Vector3d start) {
        double cos = (float) Math.cos(yaw);
        double sin = (float) Math.sin(yaw);
        return new Vector3d(
                start.x * cos + start.z * sin,
                start.y,
                start.z * cos - start.x * sin
        );
    }

    public static float getHeight(PlayerSession player, TrackedEntity packetEntity) {
        if (packetEntity.type == EntityTypes.TURTLE && packetEntity.isBaby) return 0.12f;
        return getHeightMinusBaby(player, packetEntity) * (packetEntity.isBaby ? 0.5f : 1f);
    }

    public static double getMyRidingOffset(TrackedEntity packetEntity) {
        final EntityType type = packetEntity.type;
        if (EntityTypes.PIGLIN.equals(type) || EntityTypes.ZOMBIFIED_PIGLIN.equals(type) || EntityTypes.ZOMBIE.equals(type)) {
            return packetEntity.isBaby ? -0.05 : -0.45;
        } else if (EntityTypes.SKELETON.equals(type)) {
            return -0.6;
        } else if (EntityTypes.ENDERMITE.equals(type) || EntityTypes.SILVERFISH.equals(type)) {
            return 0.1;
        } else if (EntityTypes.EVOKER.equals(type) || EntityTypes.ILLUSIONER.equals(type) || EntityTypes.PILLAGER.equals(type) || EntityTypes.RAVAGER.equals(type) || EntityTypes.VINDICATOR.equals(type) || EntityTypes.WITCH.equals(type)) {
            return -0.45;
        } else if (EntityTypes.PLAYER.equals(type)) {
            return -0.35;
        }

        if (EntityTypes.isTypeInstanceOf(type, EntityTypes.ABSTRACT_ANIMAL)) {
            return 0.14;
        }

        return 0;
    }

    public static double getPassengerRidingOffset(PlayerSession player, TrackedEntity packetEntity) {
        if (packetEntity instanceof TrackedEntityHorse)
            return (getHeight(player, packetEntity) * 0.75) - 0.25;

        final EntityType type = packetEntity.type;
        if (EntityTypes.isTypeInstanceOf(type, EntityTypes.MINECART_ABSTRACT)) {
            return 0;
        } else if (EntityTypes.isTypeInstanceOf(type, EntityTypes.BOAT)) {
            return -0.1;
        } else if (EntityTypes.HAPPY_GHAST.equals(type)) {
            return 0.5;
        } else if (EntityTypes.HOGLIN.equals(type) || EntityTypes.ZOGLIN.equals(type)) {
            return getHeight(player, packetEntity) - (packetEntity.isBaby ? 0.2 : 0.15);
        } else if (EntityTypes.LLAMA.equals(type)) {
            return getHeight(player, packetEntity) * 0.67;
        } else if (EntityTypes.PIGLIN.equals(type)) {
            return getHeight(player, packetEntity) * 0.92;
        } else if (EntityTypes.RAVAGER.equals(type)) {
            return 2.1;
        } else if (EntityTypes.SKELETON.equals(type)) {
            return (getHeight(player, packetEntity) * 0.75) - 0.1875;
        } else if (EntityTypes.SPIDER.equals(type)) {
            return getHeight(player, packetEntity) * 0.5;
        } else if (EntityTypes.STRIDER.equals(type)) {
            return getHeight(player, packetEntity) - 0.19;
        }
        return getHeight(player, packetEntity) * 0.75;
    }

    private static float getHeightMinusBaby(PlayerSession player, TrackedEntity packetEntity) {
        final EntityType type = packetEntity.type;
        if (EntityTypes.ARMADILLO.equals(type)) {
            return 0.65f;
        } else if (EntityTypes.AXOLOTL.equals(type)) {
            return 0.42f;
        } else if (EntityTypes.BEE.equals(type) || EntityTypes.DOLPHIN.equals(type) || EntityTypes.ALLAY.equals(type)) {
            return 0.6f;
        } else if (EntityTypes.EVOKER_FANGS.equals(type) || EntityTypes.VEX.equals(type)) {
            return 0.8f;
        } else if (EntityTypes.SQUID.equals(type)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 0.8f : 0.95f;
        } else if (EntityTypes.PARROT.equals(type) || EntityTypes.BAT.equals(type) || EntityTypes.PIG.equals(type) || EntityTypes.SPIDER.equals(type)) {
            return 0.9f;
        } else if (EntityTypes.WITHER_SKULL.equals(type) || EntityTypes.SHULKER_BULLET.equals(type)) {
            return 0.3125f;
        } else if (EntityTypes.BLAZE.equals(type)) {
            return 1.8f;
        } else if (EntityTypes.isTypeInstanceOf(type, EntityTypes.BOAT)) {

            return 0.5625f;
        } else if (EntityTypes.HAPPY_GHAST.equals(type)) {
            return 4.0f;
        } else if (EntityTypes.CAT.equals(type)) {
            return 0.7f;
        } else if (EntityTypes.CAVE_SPIDER.equals(type)) {
            return 0.5f;
        } else if (EntityTypes.FROG.equals(type)) {
            return 0.55f;
        } else if (EntityTypes.CHICKEN.equals(type)) {
            return 0.7f;
        } else if (EntityTypes.HOGLIN.equals(type) || EntityTypes.ZOGLIN.equals(type)) {
            return 1.4f;
        } else if (EntityTypes.COW.equals(type)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 1.4f : 1.3f;
        } else if (EntityTypes.STRIDER.equals(type)) {
            return 1.7f;
        } else if (EntityTypes.CREEPER.equals(type)) {
            return 1.7f;
        } else if (EntityTypes.DONKEY.equals(type)) {
            return 1.5f;
        } else if (packetEntity instanceof TrackedEntityGuardian packetEntityGuardian) {
            return packetEntityGuardian.isElder ? 1.9975f : 0.85f;
        } else if (EntityTypes.ENDERMAN.equals(type) || EntityTypes.WARDEN.equals(type)) {
            return 3.5f;
        } else if (EntityTypes.ENDERMITE.equals(type) || EntityTypes.COD.equals(type)) {
            return 0.5f;
        } else if (EntityTypes.END_CRYSTAL.equals(type)) {
            return 3.5f;
        } else if (EntityTypes.ENDER_DRAGON.equals(type)) {
            return 8f;
        } else if (EntityTypes.FIREBALL.equals(type)) {
            return 1f;
        } else if (EntityTypes.FOX.equals(type)) {
            return 0.7f;
        } else if (EntityTypes.GHAST.equals(type)) {
            return 4f;
        } else if (EntityTypes.GIANT.equals(type)) {
            return 12f;
        } else if (EntityTypes.GUARDIAN.equals(type)) {
            return 0.85f;
        } else if (EntityTypes.HORSE.equals(type)) {
            return 1.6f;
        } else if (EntityTypes.IRON_GOLEM.equals(type)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 2.7f : 2.9f;
        } else if (EntityTypes.CREAKING.equals(type)) {
            return 2.7f;
        } else if (EntityTypes.LLAMA.equals(type) || EntityTypes.TRADER_LLAMA.equals(type)) {
            return 1.87f;
        } else if (EntityTypes.TROPICAL_FISH.equals(type)) {
            return 0.4f;
        } else if (EntityTypes.MAGMA_CUBE.equals(type)) {
            if (packetEntity instanceof TrackedEntitySizeable sizeable) {
                float size = sizeable.size;
                return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_20_5)
                        ? 0.52f * size : player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)
                        ? 2.04f * (0.255f * size)
                        : 0.51000005f * size;
            }

            return 0.7f;
        } else if (EntityTypes.isTypeInstanceOf(type, EntityTypes.MINECART_ABSTRACT)) {
            return 0.7f;
        } else if (EntityTypes.MULE.equals(type)) {
            return 1.6f;
        } else if (EntityTypes.MOOSHROOM.equals(type)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 1.4f : 1.3f;
        } else if (EntityTypes.OCELOT.equals(type)) {
            return 0.7f;
        } else if (EntityTypes.PANDA.equals(type)) {
            return 1.25f;
        } else if (EntityTypes.PHANTOM.equals(type)) {
            if (packetEntity instanceof TrackedEntitySizeable sizeable) {
                return 0.5f + sizeable.size * 0.1f;
            }

            return 1.8f;
        } else if (EntityTypes.PLAYER.equals(type)) {
            return 1.81f;
        } else if (EntityTypes.POLAR_BEAR.equals(type)) {
            return 1.4f;
        } else if (EntityTypes.PUFFERFISH.equals(type)) {
            return 0.7f;
        } else if (EntityTypes.RABBIT.equals(type)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 0.5f : 0.7f;
        } else if (EntityTypes.RAVAGER.equals(type)) {
            return 2.2f;
        } else if (EntityTypes.SALMON.equals(type)) {
            return 0.4f;
        } else if (EntityTypes.SHEEP.equals(type) || EntityTypes.GOAT.equals(type)) {
            return 1.3f;
        } else if (EntityTypes.SHULKER.equals(type)) {
            return 2f;
        } else if (EntityTypes.SILVERFISH.equals(type)) {
            return 0.3f;
        } else if (EntityTypes.SKELETON.equals(type)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 1.99f : 1.95f;
        } else if (EntityTypes.SKELETON_HORSE.equals(type)) {
            return 1.6f;
        } else if (EntityTypes.SLIME.equals(type)) {
            if (packetEntity instanceof TrackedEntitySizeable sizeable) {
                float size = sizeable.size;
                return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_20_5)
                        ? 0.52f * size : player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)
                        ? 2.04f * (0.255f * size)
                        : 0.51000005f * size;
            }

            return 0.3125f;
        } else if (EntityTypes.SMALL_FIREBALL.equals(type)) {
            return 0.3125f;
        } else if (EntityTypes.SNOW_GOLEM.equals(type)) {
            return 1.9f;
        } else if (EntityTypes.STRAY.equals(type)) {
            return 1.99f;
        } else if (EntityTypes.TURTLE.equals(type)) {
            return 0.4f;
        } else if (EntityTypes.WITHER.equals(type)) {
            return 3.5f;
        } else if (EntityTypes.WITHER_SKELETON.equals(type)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 2.4f : 2.535f;
        } else if (EntityTypes.WOLF.equals(type)) {
            return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? 0.85f : 0.8f;
        } else if (EntityTypes.ZOMBIE_HORSE.equals(type)) {
            return 1.6f;
        } else if (EntityTypes.TADPOLE.equals(type)) {
            return 0.3f;
        } else if (EntityTypes.SNIFFER.equals(type)) {
            return 1.75f;
        } else if (EntityTypes.CAMEL.equals(type)) {
            return 2.375f;
        } else if (EntityTypes.BREEZE.equals(type)) {
            return 1.77f;
        } else if (EntityTypes.BOGGED.equals(type)) {
            return 1.99f;
        } else if (EntityTypes.WIND_CHARGE.equals(type)) {
            return 0.3125f;
        } else if (EntityTypes.ARMOR_STAND.equals(type)) {
            return 1.975F;
        } else if (EntityTypes.FALLING_BLOCK.equals(type)) {
            return 0.98F;
        } else if (EntityTypes.VILLAGER.equals(type) && player.getClientVersion().isOlderThan(ClientVersion.V_1_9)) {
            return 1.8F;
        } else if (EntityTypes.FIREWORK_ROCKET.equals(type)) {
            return 0.25F;
        }
        return 1.95f;
    }
}
