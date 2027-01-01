package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.state.block.SupportBlock;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.entity.TrackedEntityHorse;
import cn.aeth520.yuki.entity.TrackedEntityStrider;
import cn.aeth520.yuki.math.Maths;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.materials.Materials;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.enchantment.type.EnchantmentTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.defaulttags.BlockTags;
import com.github.retrooper.packetevents.protocol.world.states.type.StateType;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3i;

public final class BlockProperties {
    public static double getEffectiveGravity(PlayerSession player, double deltaMovementY) {
        TrackedEntity entity = player.inVehicle() ? player.clientEntities.self.getRiding() : player.clientEntities.self;
        double gravity = entity.getAttributeValue(Attributes.GRAVITY);

        if (deltaMovementY <= 0.0 && player.clientEntities.getSlowFallingAmplifier().isPresent()) {
            return player.getClientVersion().isOlderThan(ClientVersion.V_1_20_5) ? 0.01 : Math.min(gravity, 0.01);
        }

        return gravity;
    }

    public static float getFrictionInfluencedSpeed(float f, PlayerSession player) {
        return getFrictionInfluencedSpeed(f, player, (float) player.speed);
    }

    public static float getFrictionInfluencedSpeed(float f, PlayerSession player, float movementSpeed) {
        if (player.lastOnGround) {
            return (float) (movementSpeed * (0.21600002f / (f * f * f)));
        }

        if (player.inVehicle()) {
            if (player.clientEntities.self.getRiding().type == EntityTypes.PIG || player.clientEntities.self.getRiding() instanceof TrackedEntityHorse) {
                return (float) (player.speed * 0.1f);
            }

            if (player.clientEntities.self.getRiding() instanceof TrackedEntityStrider strider) {
                if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_20)) {
                    return (float) player.speed * 0.1f;
                }

                return (float) strider.getAttributeValue(Attributes.MOVEMENT_SPEED) * (strider.isShaking ? 0.66F : 1.0F) * 0.1f;
            }
        }

        if (player.isFlying) {
            return player.flySpeed * 20 * (player.isSprinting ? 0.1f : 0.05f);
        }

        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_19_4)) {
            return player.isSprinting ? 0.025999999F : 0.02f;
        }

        return player.lastSprintingForSpeed ? (float) ((double) 0.02f + 0.005999999865889549D) : 0.02f;
    }

    public static StateType getOnPos(PlayerSession player, SupportBlock supportBlock, Vector3d playerPos) {
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_19_4)) {
            return BlockProperties.getOnBlock(player, playerPos.getX(), playerPos.getY(), playerPos.getZ());
        }

        Vector3i pos = getOnPos(player, playerPos, supportBlock, 0.2F);
        return player.clientWorld.getBlockType(pos.x, pos.y, pos.z);
    }

    public static float getFriction(PlayerSession player, SupportBlock supportBlock, Vector3d playerPos) {
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_19_4)) {
            double searchBelowAmount = 0.5000001;

            if (player.getClientVersion().isOlderThan(ClientVersion.V_1_15))
                searchBelowAmount = 1;

            StateType type = player.clientWorld.getBlockType(playerPos.getX(), playerPos.getY() - searchBelowAmount, playerPos.getZ());
            return getMaterialFriction(player, type);
        }

        StateType underPlayer = getBlockPosBelowThatAffectsMyMovement(player, supportBlock, playerPos);
        return getMaterialFriction(player, underPlayer);
    }

    public static float getBlockSpeedFactor(PlayerSession player, SupportBlock supportBlock, Vector3d playerPos) {
        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_15)) return 1.0f;
        if (player.isGliding || player.isFlying) return 1.0f;

        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_19_4)) {
            return getBlockSpeedFactorLegacy(player, playerPos);
        }

        WrappedBlockState inBlock = player.clientWorld.getBlock(playerPos.getX(), playerPos.getY(), playerPos.getZ());
        float inBlockSpeedFactor = getBlockSpeedFactor(player, inBlock.getType());
        if (inBlockSpeedFactor != 1.0f || inBlock.getType() == StateTypes.WATER || inBlock.getType() == StateTypes.BUBBLE_COLUMN) {
            return getModernVelocityMultiplier(player, inBlockSpeedFactor);
        }

        StateType underPlayer = getBlockPosBelowThatAffectsMyMovement(player, supportBlock, playerPos);
        return getModernVelocityMultiplier(player, getBlockSpeedFactor(player, underPlayer));
    }

    public static boolean onHoneyBlock(PlayerSession player, SupportBlock supportBlock, Vector3d playerPos) {
        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_15)) return false;

        StateType inBlock = player.clientWorld.getBlockType(playerPos.getX(), playerPos.getY(), playerPos.getZ());
        return inBlock == StateTypes.HONEY_BLOCK || getBlockPosBelowThatAffectsMyMovement(player, supportBlock, playerPos) == StateTypes.HONEY_BLOCK;
    }

    private static StateType getBlockPosBelowThatAffectsMyMovement(PlayerSession player, SupportBlock supportBlock, Vector3d playerPos) {
        Vector3i pos = player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_19_4)
                ? new Vector3i(Maths.floor(playerPos.getX()), Maths.floor(playerPos.getY() - 0.5000001), Maths.floor(playerPos.getZ()))
                : getOnPos(player, playerPos, supportBlock, 0.500001F);
        return player.clientWorld.getBlockType(pos.x, pos.y, pos.z);
    }

    private static Vector3i getOnPos(PlayerSession player, Vector3d playerPos, SupportBlock supportBlock, float searchBelowPlayer) {
        Vector3i mainBlockPos = supportBlock.getBlockPos();
        if (mainBlockPos != null) {
            StateType stateType = player.clientWorld.getBlockType(mainBlockPos.x, mainBlockPos.y, mainBlockPos.z);

            boolean shouldReturn = (!((double) searchBelowPlayer <= 0.5D) || !BlockTags.FENCES.contains(stateType)) &&
                    !BlockTags.WALLS.contains(stateType) &&
                    !BlockTags.FENCE_GATES.contains(stateType);

            return shouldReturn ? mainBlockPos.withY(Maths.floor(playerPos.getY() - (double) searchBelowPlayer)) : mainBlockPos;
        } else {
            return new Vector3i(Maths.floor(playerPos.getX()), Maths.floor(playerPos.getY() - searchBelowPlayer), Maths.floor(playerPos.getZ()));
        }
    }

    public static float getMaterialFriction(PlayerSession player, StateType material) {
        float friction = 0.6f;

        if (material == StateTypes.ICE) friction = 0.98f;
        if (material == StateTypes.SLIME_BLOCK && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_8))
            friction = 0.8f;

        if (material == StateTypes.HONEY_BLOCK && player.getClientVersion().isOlderThan(ClientVersion.V_1_15))
            friction = 0.8f;
        if (material == StateTypes.PACKED_ICE) friction = 0.98f;
        if (material == StateTypes.FROSTED_ICE) friction = 0.98f;
        if (material == StateTypes.BLUE_ICE) {
            friction = 0.98f;
            if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13))
                friction = 0.989f;
        }

        return friction;
    }

    private static StateType getOnBlock(PlayerSession player, double x, double y, double z) {
        StateType blockBelow = player.clientWorld.getBlockType(Maths.floor(x), Maths.floor(y - 0.2F), Maths.floor(z));

        if (blockBelow.isAir()) {
            StateType deeperBlock = player.clientWorld.getBlockType(Maths.floor(x), Maths.floor(y - 1.2F), Maths.floor(z));

            if (Materials.isFence(deeperBlock) || Materials.isWall(deeperBlock) || Materials.isGate(deeperBlock)) {
                return deeperBlock;
            }
        }

        return blockBelow;
    }

    private static float getBlockSpeedFactorLegacy(PlayerSession player, Vector3d pos) {
        StateType block = player.clientWorld.getBlockType(pos.getX(), pos.getY(), pos.getZ());

        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_16) && player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_16_1)) {
            StateType onBlock = BlockProperties.getOnBlock(player, pos.getX(), pos.getY(), pos.getZ());
            if (onBlock == StateTypes.SOUL_SAND && player.getInventory().getBoots().getEnchantmentLevel(EnchantmentTypes.SOUL_SPEED, Yuki.getInstance().getPacketEngine().getServerVersion().toClientVersion()) > 0)
                return 1.0f;
        }

        float speed = getBlockSpeedFactor(player, block);
        if (speed != 1.0f || block == StateTypes.SOUL_SAND || block == StateTypes.WATER || block == StateTypes.BUBBLE_COLUMN)
            return speed;

        StateType deeperBlock = player.clientWorld.getBlockType(pos.getX(), pos.getY() - 0.5000001, pos.getZ());
        return getBlockSpeedFactor(player, deeperBlock);
    }

    private static float getBlockSpeedFactor(PlayerSession player, StateType type) {
        if (type == StateTypes.HONEY_BLOCK) return 0.4f;
        if (type == StateTypes.SOUL_SAND) {

            if (player.getClientVersion().isOlderThan(ClientVersion.V_1_21)
                    && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_16_2)
                    && player.getInventory().getBoots().getEnchantmentLevel(EnchantmentTypes.SOUL_SPEED, Yuki.getInstance().getPacketEngine().getServerVersion().toClientVersion()) > 0)
                return 1.0f;
            return 0.4f;
        }
        return 1.0f;
    }

    private static float getModernVelocityMultiplier(PlayerSession player, float blockSpeedFactor) {
        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_21)) return blockSpeedFactor;
        return (float) Maths.lerp((float) player.clientEntities.self.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY), blockSpeedFactor, 1.0F);
    }
}
