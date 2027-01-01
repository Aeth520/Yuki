package cn.aeth520.yuki.util.client;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.state.block.ShulkerState;
import cn.aeth520.yuki.state.movement.EntitySnapshot;
import cn.aeth520.yuki.entity.*;
import cn.aeth520.yuki.entity.attribute.ValuedAttribute;
import cn.aeth520.yuki.pipeline.packets.dragon.PacketEntityEnderDragon;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.BoundingBoxSize;
import cn.aeth520.yuki.protocol.nms.EntityDataIndex;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.attribute.Attribute;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.potion.PotionType;
import com.github.retrooper.packetevents.protocol.potion.PotionTypes;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.protocol.world.Direction;
import com.github.retrooper.packetevents.resources.ResourceLocation;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateAttributes;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.floats.FloatList;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArraySet;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import lombok.Getter;

import java.util.*;

public final class ClientEntities {
    public static final UUID SPRINTING_MODIFIER_UUID = UUID.fromString("662A6B8D-DA3E-4C1C-8813-96EA6097278D");
    public static final UUID SNOW_MODIFIER_UUID = UUID.fromString("1eaf83ff-7207-4596-b37a-d7a07b3ec4ce");

    public final Int2ObjectOpenHashMap<TrackedEntity> entityMap = new Int2ObjectOpenHashMap<>(40, 0.7f);
    public final IntArraySet entitiesRemovedThisTick = new IntArraySet();
    public final Int2ObjectOpenHashMap<EntitySnapshot> serverPositionsMap = new Int2ObjectOpenHashMap<>(40, 0.7f);
    public final Object2ObjectOpenHashMap<UUID, UserProfile> profiles = new Object2ObjectOpenHashMap<>();
    private final PlayerSession player;
    public Integer serverPlayerVehicle = null;
    public boolean hasSprintingAttributeEnabled = false;
    // 在带加速效果的属性更新到达前再次冲刺，客户端可能仍处于有/无加速的任一状态
    private boolean isSprintingAttributeUnknown;
    private boolean wasSpeedUpdated;
    private boolean didUpdateHaveBonus;
    // 客户端可能在事务响应与属性更新落地的间隙完成 tick，这些是更新前可能仍在生效的速度
    private final FloatList speedsBeforeUpdate = new FloatArrayList();
    // 供 getPossiblePlayerSpeeds 复用
    private final FloatList possibleSpeeds = new FloatArrayList();
    public EntitySnapshot selfTrackedEntity;
    @Getter
    public TrackedEntitySelf self;

    public ClientEntities(PlayerSession player) {
        this.player = player;
        this.self = new TrackedEntitySelf(player);
        this.selfTrackedEntity = new EntitySnapshot(0, 0, 0, 0, 0, EntityTypes.PLAYER, player.lastTransactionSent.get());
    }

    public int getPacketEntityID(TrackedEntity entity) {
        for (Map.Entry<Integer, TrackedEntity> entry : entityMap.int2ObjectEntrySet()) {
            if (entry.getValue() == entity) {
                return entry.getKey();
            }
        }
        return Integer.MIN_VALUE;
    }

    public void tick() {
        this.self.setPositionRaw(player, new CuboidShape(player.x, player.y, player.z, player.x, player.y, player.z));
        for (TrackedEntity vehicle : entityMap.values()) {
            for (TrackedEntity passenger : vehicle.passengers) {
                tickPassenger(vehicle, passenger);
            }
        }
    }

    public void removeEntity(int entityID) {
        TrackedEntity entity = entityMap.remove(entityID);
        if (entity == null) return;

        if (entity instanceof PacketEntityEnderDragon dragon) {
            for (int i = 1; i < dragon.getParts().size() + 1; i++) {
                entityMap.remove(entityID + i);
            }
        }

        for (TrackedEntity passenger : new ArrayList<>(entity.passengers)) {
            passenger.eject();
        }
    }

    public OptionalInt getSlowFallingAmplifier() {
        return player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_12_2) ? OptionalInt.empty() : getPotionLevelForPlayer(PotionTypes.SLOW_FALLING);
    }

    public OptionalInt getPotionLevelForPlayer(PotionType type) {
        return getEntityInControl().getPotionEffectLevel(type);
    }

    public boolean hasPotionEffect(PotionType type) {
        return getEntityInControl().hasPotionEffect(type);
    }

    public TrackedEntity getEntityInControl() {
        return self.getRiding() != null ? self.getRiding() : self;
    }

    // 客户端只有在自行切换冲刺状态时才下发这个属性，服务端改冲刺不会
    public void setSprintingAttribute(boolean enabled) {
        final boolean isChange = isSprintingAttributeUnknown || hasSprintingAttributeEnabled != enabled;
        final boolean didServerChangeSprinting = player.lastSprinting != player.lastSprintingForSpeed;
        // 尚未落地的属性更新也可能覆盖它
        final boolean isUpdateDifferent = !speedsBeforeUpdate.isEmpty() && didUpdateHaveBonus != enabled;
        isSprintingAttributeUnknown = isChange && didServerChangeSprinting || isUpdateDifferent;
        hasSprintingAttributeEnabled = enabled;
    }

    public void removeSprintingAttribute() {
        isSprintingAttributeUnknown = false;
        hasSprintingAttributeEnabled = false;
    }

    public void tickSprintingAttribute() {
        if (player.isSprinting != player.lastSprinting) {
            setSprintingAttribute(player.isSprinting);
        } else if (player.isSprinting != player.lastSprintingForSpeed) {
            // 服务端改了冲刺，客户端保留原属性；只有收到无加速的属性更新才能确定
            if (hasSprintingAttributeEnabled != player.isSprinting) {
                isSprintingAttributeUnknown = true;
            } else if (wasSpeedUpdated && !player.isSprinting) {
                isSprintingAttributeUnknown = false;
            }
        }
        wasSpeedUpdated = false;
    }

    public void confirmSpeedUpdate() {
        speedsBeforeUpdate.clear();
    }

    public float getPlayerSpeed(boolean sprinting) {
        // 直接乘 1.3 或 1.3f 会损失精度，必须按原版加 0.3 倍
        final double speed = self.getAttributeValue(Attributes.MOVEMENT_SPEED);
        return (float) (sprinting ? speed + speed * 0.3F : speed);
    }

    // 仅在下次调用前有效
    public FloatList getPossiblePlayerSpeeds() {
        possibleSpeeds.clear();
        possibleSpeeds.addAll(speedsBeforeUpdate);
        addPossibleSpeed(getPlayerSpeed(hasSprintingAttributeEnabled));
        if (isSprintingAttributeUnknown) addPossibleSpeed(getPlayerSpeed(!hasSprintingAttributeEnabled));
        return possibleSpeeds;
    }

    private void addPossibleSpeed(float speed) {
        if (!possibleSpeeds.contains(speed)) possibleSpeeds.add(speed);
    }

    public void updateAttributes(int entityID, List<WrapperPlayServerUpdateAttributes.Property> objects) {
        if (entityID == player.entityID) {
            for (WrapperPlayServerUpdateAttributes.Property snapshotWrapper : objects) {
                final Attribute attribute = snapshotWrapper.getAttribute();
                if (attribute != Attributes.MOVEMENT_SPEED) continue;

                boolean found = false;
                List<WrapperPlayServerUpdateAttributes.PropertyModifier> modifiers = snapshotWrapper.getModifiers();
                for (WrapperPlayServerUpdateAttributes.PropertyModifier modifier : modifiers) {
                    final ResourceLocation name = modifier.getName();
                    if (name.getKey().equals(SPRINTING_MODIFIER_UUID.toString()) || name.getKey().equals("sprinting")) {
                        found = true;
                        break;
                    }
                }

                final FloatList speeds = getPossiblePlayerSpeeds();
                speedsBeforeUpdate.clear();
                speedsBeforeUpdate.addAll(speeds);
                hasSprintingAttributeEnabled = found;
                isSprintingAttributeUnknown = found != player.isSprinting;
                wasSpeedUpdated = true;
                didUpdateHaveBonus = found;
                break;
            }
        }

        TrackedEntity entity = player.clientEntities.getEntity(entityID);
        if (entity == null) return;

        for (WrapperPlayServerUpdateAttributes.Property snapshotWrapper : objects) {
            Attribute attribute = snapshotWrapper.getAttribute();
            if (attribute == null)
                continue;

            if (attribute == Attributes.HORSE_JUMP_STRENGTH) {
                attribute = Attributes.JUMP_STRENGTH;
            }

            final Optional<ValuedAttribute> valuedAttribute = entity.getAttribute(attribute);
            if (valuedAttribute.isEmpty()) {
                continue;
            }

            valuedAttribute.get().with(snapshotWrapper);
        }
    }

    private void tickPassenger(TrackedEntity riding, TrackedEntity passenger) {
        if (riding == null || passenger == null) {
            return;
        }

        passenger.setPositionRaw(player, riding.getPossibleLocationBoxes().offset(0, BoundingBoxSize.getMyRidingOffset(riding) + BoundingBoxSize.getPassengerRidingOffset(player, passenger), 0));

        for (TrackedEntity passengerPassenger : riding.passengers) {
            tickPassenger(passenger, passengerPassenger);
        }
    }

    public void addEntity(int entityID, UUID uuid, EntityType entityType, Vector3d position, float xRot, int data) {
        if (entityType == EntityTypes.ITEM) return;

        TrackedEntity packetEntity;
        if (EntityTypes.HAPPY_GHAST.equals(entityType)) {
            packetEntity = new TrackedEntityHappyGhast(player, uuid, entityType, position.getX(), position.getY(), position.getZ(), xRot);
        } else if (EntityTypes.CAMEL.equals(entityType)) {
            packetEntity = new TrackedEntityCamel(player, uuid, entityType, position.getX(), position.getY(), position.getZ(), xRot);
        } else if (EntityTypes.isTypeInstanceOf(entityType, EntityTypes.ABSTRACT_HORSE)) {
            packetEntity = new TrackedEntityHorse(player, uuid, entityType, position.getX(), position.getY(), position.getZ(), xRot);
        } else if (entityType == EntityTypes.SLIME || entityType == EntityTypes.MAGMA_CUBE || entityType == EntityTypes.PHANTOM) {
            packetEntity = new TrackedEntitySizeable(player, uuid, entityType, position.getX(), position.getY(), position.getZ());
        } else if (EntityTypes.PIG.equals(entityType)) {
            packetEntity = new TrackedEntityRideable(player, uuid, entityType, position.getX(), position.getY(), position.getZ());
        } else if (EntityTypes.SHULKER.equals(entityType)) {
            packetEntity = new TrackedEntityShulker(player, uuid, entityType, position.getX(), position.getY(), position.getZ());
        } else if (EntityTypes.STRIDER.equals(entityType)) {
            packetEntity = new TrackedEntityStrider(player, uuid, entityType, position.getX(), position.getY(), position.getZ());
        } else if (EntityTypes.isTypeInstanceOf(entityType, EntityTypes.BOAT) || EntityTypes.CHICKEN.equals(entityType)) {
            packetEntity = new TrackedEntityTrackYaw(player, uuid, entityType, position.getX(), position.getY(), position.getZ(), xRot);
        } else if (EntityTypes.FISHING_BOBBER.equals(entityType)) {
            packetEntity = new TrackedEntityHook(player, uuid, entityType, position.getX(), position.getY(), position.getZ(), data);
        } else if (EntityTypes.ENDER_DRAGON.equals(entityType)) {
            packetEntity = new PacketEntityEnderDragon(player, uuid, entityID, position.getX(), position.getY(), position.getZ());
        } else if (
                EntityTypes.isTypeInstanceOf(entityType, EntityTypes.ABSTRACT_ARROW)
                        || EntityTypes.FIREWORK_ROCKET.equals(entityType)
                        || EntityTypes.BLOCK_DISPLAY.equals(entityType)
                        || EntityTypes.TEXT_DISPLAY.equals(entityType)
                        || EntityTypes.LIGHTNING_BOLT.equals(entityType)
                        || EntityTypes.EXPERIENCE_BOTTLE.equals(entityType)
                        || EntityTypes.EXPERIENCE_ORB.equals(entityType)
        ) {
            packetEntity = new TrackedEntityUnHittable(player, uuid, entityType, position.getX(), position.getY(), position.getZ());
        } else if (EntityTypes.ARMOR_STAND.equals(entityType)) {
            packetEntity = new TrackedEntityArmorStand(player, uuid, entityType, position.getX(), position.getY(), position.getZ(), data);
        } else if (EntityTypes.PAINTING.equals(entityType)) {
            packetEntity = new TrackedEntityPainting(player, uuid, position.x, position.y, position.z, Direction.values()[data]);
        } else if (EntityTypes.GUARDIAN.equals(entityType)) {
            packetEntity = new TrackedEntityGuardian(player, uuid, entityType, position.x, position.y, position.z, false);
        } else if (EntityTypes.ELDER_GUARDIAN.equals(entityType)) {
            packetEntity = new TrackedEntityGuardian(player, uuid, entityType, position.x, position.y, position.z, true);
        } else {
            packetEntity = new TrackedEntity(player, uuid, entityType, position.getX(), position.getY(), position.getZ());
        }

        entityMap.put(entityID, packetEntity);
    }

    public TrackedEntity getEntity(int entityID) {
        if (entityID == player.entityID) {
            return self;
        }
        return entityMap.get(entityID);
    }

    public EntitySnapshot getTrackedEntity(int id) {
        if (id == player.entityID) {
            return selfTrackedEntity;
        }
        return serverPositionsMap.get(id);
    }

    public void updateEntityMetadata(int entityID, List<EntityData<?>> watchableObjects) {
        TrackedEntity entity = player.clientEntities.getEntity(entityID);
        if (entity == null) return;

        if (entity.isAgeable) {
            int id;
            if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_8_8)) {
                id = 12;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_9_4)) {
                id = 11;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_13_2)) {
                id = 12;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_14_4)) {
                id = 14;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_16_5)) {
                id = 15;
            } else {
                id = 16;
            }

            EntityData<?> ageableObject = EntityDataIndex.getIndex(watchableObjects, id);
            if (ageableObject != null) {
                Object value = ageableObject.getValue();

                if (value instanceof Boolean) {
                    entity.isBaby = (boolean) value;
                } else if (value instanceof Byte) {
                    entity.isBaby = ((Byte) value) < 0;
                }
            }
        }

        if (entity instanceof TrackedEntitySizeable sizeable) {
            int id;
            if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_8_8)) {
                id = 16;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_9_4)) {
                id = 11;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_13_2)) {
                id = 12;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_14_4)) {
                id = 14;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_16_5)) {
                id = 15;
            } else {
                id = 16;
            }

            EntityData<?> sizeObject = EntityDataIndex.getIndex(watchableObjects, id);
            if (sizeObject != null) {
                Object value = sizeObject.getValue();
                if (value instanceof Integer) {
                    sizeable.size = Math.max((int) value, 1);
                } else if (value instanceof Byte) {
                    sizeable.size = Math.max((byte) value, 1);
                }
            }
        }

        if (entity instanceof TrackedEntityShulker shulker) {
            int id;

            if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_9_4)) {
                id = 11;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_13_2)) {
                id = 12;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_14_4)) {
                id = 14;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_16_5)) {
                id = 15;
            } else {
                id = 16;
            }

            EntityData<?> shulkerAttached = EntityDataIndex.getIndex(watchableObjects, id);

            if (shulkerAttached != null) {
                shulker.facing = BlockFace.valueOf(shulkerAttached.getValue().toString().toUpperCase());
            }

            EntityData<?> height = EntityDataIndex.getIndex(watchableObjects, id + 2);
            if (height != null) {
                if ((byte) height.getValue() == 0) {
                    ShulkerState data = new ShulkerState(shulker, player.lastTransactionSent.get(), true);
                    player.clientWorld.openShulkerBoxes.remove(data);
                    player.clientWorld.openShulkerBoxes.add(data);
                } else {
                    ShulkerState data = new ShulkerState(shulker, player.lastTransactionSent.get(), false);
                    player.clientWorld.openShulkerBoxes.remove(data);
                    player.clientWorld.openShulkerBoxes.add(data);
                }
            }
        }

        if (entity instanceof TrackedEntityRideable rideable) {
            int offset = 0;
            if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_8_8)) {
                if (entity.type == EntityTypes.PIG) {
                    EntityData<?> pigSaddle = EntityDataIndex.getIndex(watchableObjects, 16);
                    if (pigSaddle != null) {
                        rideable.hasSaddle = ((byte) pigSaddle.getValue()) != 0;
                    }
                }
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_9_4)) {
                offset = 5;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_13_2)) {
                offset = 4;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_14_4)) {
                offset = 2;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_16_5)) {
                offset = 1;
            }

            if (entity.type == EntityTypes.PIG) {
                if (Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_21_5))
                    offset = 1;

                EntityData<?> pigSaddle = EntityDataIndex.getIndex(watchableObjects, 17 - offset);
                if (pigSaddle != null) {
                    rideable.hasSaddle = (boolean) pigSaddle.getValue();
                }

                EntityData<?> pigBoost = EntityDataIndex.getIndex(watchableObjects, 18 - offset);
                if (pigBoost != null) {
                    rideable.boostTimeMax = (int) pigBoost.getValue();
                    rideable.currentBoostTime = 0;
                }
            } else if (entity instanceof TrackedEntityStrider) {
                EntityData<?> striderBoost = EntityDataIndex.getIndex(watchableObjects, 17 - offset);
                if (striderBoost != null) {
                    rideable.boostTimeMax = (int) striderBoost.getValue();
                    rideable.currentBoostTime = 0;
                }

                EntityData<?> striderShaking = EntityDataIndex.getIndex(watchableObjects, 18 - offset);
                if (striderShaking != null) {
                    ((TrackedEntityStrider) rideable).isShaking = (boolean) striderShaking.getValue();
                }

                EntityData<?> striderSaddle = EntityDataIndex.getIndex(watchableObjects, 19 - offset);
                if (striderSaddle != null) {
                    rideable.hasSaddle = (boolean) striderSaddle.getValue();
                }
            }
        }

        if (entity instanceof TrackedEntityHorse horse) {
            if (Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_9_4)) {
                int offset = 0;

                if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_9_4)) {
                    offset = 5;
                } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_13_2)) {
                    offset = 4;
                } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_14_4)) {
                    offset = 2;
                } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_16_5)) {
                    offset = 1;
                }

                EntityData<?> horseByte = EntityDataIndex.getIndex(watchableObjects, 17 - offset);
                if (horseByte != null) {
                    byte info = (byte) horseByte.getValue();

                    horse.isTame = (info & 0x02) != 0;
                    horse.hasSaddle = (info & 0x04) != 0;
                    horse.isRearing = (info & 0x20) != 0;
                }

                if (Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_20)) {
                    if (entity instanceof TrackedEntityCamel camel) {
                        EntityData<?> entityData = EntityDataIndex.getIndex(watchableObjects, 18);
                        if (entityData != null) {
                            camel.dashing = (boolean) entityData.getValue();
                        }
                    }
                }

            } else {
                EntityData<?> horseByte = EntityDataIndex.getIndex(watchableObjects, 16);
                if (horseByte != null) {
                    int info = (int) horseByte.getValue();

                    horse.isTame = (info & 0x02) != 0;

                    horse.hasSaddle = (info & 0x04) != 0;

                    horse.isRearing = (info & 0x40) != 0;
                }
            }
        }

        if (Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_9_4)) {
            EntityData<?> gravity = EntityDataIndex.getIndex(watchableObjects, 5);

            if (gravity != null) {
                Object gravityObject = gravity.getValue();

                if (gravityObject instanceof Boolean) {

                    entity.hasGravity = !((Boolean) gravityObject);
                }
            }
        }

        if (entity.type == EntityTypes.FIREWORK_ROCKET) {
            int offset = 0;
            if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_12_2)) {
                offset = 2;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_16_5)) {
                offset = 1;
            }

            EntityData<?> fireworkWatchableObject = EntityDataIndex.getIndex(watchableObjects, 9 - offset);
            if (fireworkWatchableObject == null) return;

            if (fireworkWatchableObject.getValue() instanceof Integer) {
                int attachedEntityID = (Integer) fireworkWatchableObject.getValue();
                if (attachedEntityID == player.entityID) {
                    player.fireworkTracker.addNewFirework(entityID);
                }
            } else {
                Optional<Integer> attachedEntityID = (Optional<Integer>) fireworkWatchableObject.getValue();

                if (attachedEntityID.isPresent() && attachedEntityID.get().equals(player.entityID)) {
                    player.fireworkTracker.addNewFirework(entityID);
                }
            }
        }

        if (entity instanceof TrackedEntityHook hook) {
            int index;
            if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_9_4)) {
                index = 5;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_14_4)) {
                index = 6;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_16_5)) {
                index = 7;
            } else {
                index = 8;
            }

            EntityData<?> hookWatchableObject = EntityDataIndex.getIndex(watchableObjects, index);
            if (hookWatchableObject == null) return;

            Integer attachedEntityID = (Integer) hookWatchableObject.getValue();
            hook.attached = attachedEntityID - 1;
        }

        if (entity instanceof TrackedEntityArmorStand) {
            int index;
            if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_9_4)) {
                index = 10;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_13_2)) {
                index = 11;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_14_4)) {
                index = 13;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_16_5)) {
                index = 14;
            } else {
                index = 15;
            }

            EntityData<?> armorStandByte = EntityDataIndex.getIndex(watchableObjects, index);
            if (armorStandByte != null) {
                byte info = (Byte) armorStandByte.getValue();

                entity.isBaby = (info & 0x01) != 0;
                ((TrackedEntityArmorStand) entity).isMarker = (info & 0x10) != 0;
            }
        }

        if (entity instanceof TrackedEntityGuardian && Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThan(ServerVersion.V_1_11)) {
            int index;
            int isElderlyBitMask;
            if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThan(ServerVersion.V_1_9)) {
                index = 16;
                isElderlyBitMask = 0x04;
            } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThan(ServerVersion.V_1_10)) {
                index = 11;
                isElderlyBitMask = 0x04;
            } else {
                index = 12;
                isElderlyBitMask = 0x04;
            }

            EntityData<?> guardianByte = EntityDataIndex.getIndex(watchableObjects, index);
            if (guardianByte != null) {
                int info = (Integer) guardianByte.getValue();
                ((TrackedEntityGuardian) entity).isElder = (info & isElderlyBitMask) != 0;
            }
        }
    }

    public void updateEntityEquipment(int entityId, List<Equipment> equipment) {
        TrackedEntity entity = player.clientEntities.getEntity(entityId);
        if (entity == null || !entity.trackEntityEquipment) return;

        for (Equipment equipmentItem : equipment) {
            entity.setItemBySlot(equipmentItem.getSlot(), equipmentItem.getItem());
        }
    }

}
