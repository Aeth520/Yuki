package cn.aeth520.yuki.player;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.api.PlayerAPI;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.player.packet.PacketTransactionOrder;
import cn.aeth520.yuki.check.player.packet.processor.PacketActions;
import cn.aeth520.yuki.check.util.exempts.Exemptions;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.check.util.handler.PayloadValidator;
import cn.aeth520.yuki.check.util.processor.clickprocessor.ClickTracker;
import cn.aeth520.yuki.check.util.processor.rotateprocessor.RotationTracker;
import cn.aeth520.yuki.core.plugin.init.HookInit;
import cn.aeth520.yuki.state.block.PendingPlace;
import cn.aeth520.yuki.state.block.SupportBlock;
import cn.aeth520.yuki.state.movement.EntitySnapshot;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.state.movement.VehicleFrame;
import cn.aeth520.yuki.state.movement.VelocityUpdate;
import cn.aeth520.yuki.state.player.PacketState;
import cn.aeth520.yuki.state.player.AimSample;
import cn.aeth520.yuki.state.util.Pair;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.entity.TrackedEntityHappyGhast;
import cn.aeth520.yuki.entity.TrackedEntitySelf;
import cn.aeth520.yuki.entity.tag.SyncedTags;
import cn.aeth520.yuki.runtime.CheckIndex;
import cn.aeth520.yuki.runtime.LastInstances;
import cn.aeth520.yuki.runtime.Penalties;
import cn.aeth520.yuki.runtime.SetbackTeleports;
import cn.aeth520.yuki.pipeline.bukkit.AttackInterceptor;
import cn.aeth520.yuki.pipeline.packets.PacketDispatch;
import cn.aeth520.yuki.math.Maths;
import cn.aeth520.yuki.math.TrigMath;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.motion.MotionRunner;
import cn.aeth520.yuki.motion.PointThreeEstimator;
import cn.aeth520.yuki.motion.UncertaintyWindow;
import cn.aeth520.yuki.protocol.nms.BlockProperties;
import cn.aeth520.yuki.protocol.nms.Collisions;
import cn.aeth520.yuki.protocol.nms.GetBoundingBox;
import cn.aeth520.yuki.protocol.nms.PaperSupport;
import cn.aeth520.yuki.util.change.PlayerBlockHistory;
import cn.aeth520.yuki.util.enums.FluidTag;
import cn.aeth520.yuki.util.enums.InventoryDesyncStatus;
import cn.aeth520.yuki.util.enums.Pose;
import cn.aeth520.yuki.util.client.*;
import cn.aeth520.yuki.util.lists.EvictingList;
import cn.aeth520.yuki.util.location.PacketLocation;
import cn.aeth520.yuki.util.materials.Materials;
import cn.aeth520.yuki.util.message.Colors;
import cn.aeth520.yuki.util.message.Logs;
import cn.aeth520.yuki.util.time.Timestamps;
import cn.aeth520.yuki.util.update.BlockBreak;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.netty.channel.ChannelHelper;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemEquippable;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.protocol.world.dimension.DimensionType;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.packet.PacketTracker;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import io.netty.channel.Channel;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import lombok.Setter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Getter
@Setter
public class PlayerSession implements PlayerAPI {
    // ~~~ Identity ~~~
    public final UUID uuid;
    public final User user;

    public final Queue<Pair<Short, Long>> transactionsSent = new ConcurrentLinkedQueue<>();
    // ~~~ Session resources ~~~
    public final CheckIndex checkIndex;
    public final Penalties penalties;
    public final MotionRunner motionRunner;
    public final SyncedTags tagIndex;
    public final PacketActions packetActions;
    public final Set<Short> didWeSendThatTrans = ConcurrentHashMap.newKeySet();
    public final RotationTracker rotationTracker;
    public final AtomicInteger lastTransactionSent = new AtomicInteger(0);
    public final AtomicInteger lastTransactionReceived = new AtomicInteger(0);
    public final ClickTracker clickTracker;
    public final long joinTime = System.currentTimeMillis();
    public final UncertaintyWindow uncertaintyWindow;
    public final VehicleFrame vehicleFrame = new VehicleFrame();
    public final ClientWorld clientWorld;
    public final ClientEntities clientEntities;
    public final LatencyTransactionQueue latencyTransactions = new LatencyTransactionQueue(this);
    public final PointThreeEstimator pointThreeEstimator;
    public final TrigMath trig = new TrigMath(this);
    public final PacketState packetState = new PacketState();
    public final AtomicInteger cancelledPackets = new AtomicInteger(0);

    public final double[][] possibleEyeHeights = new double[3][];
    public final Queue<PendingPlace> placeUseItemPackets = new LinkedBlockingQueue<>();
    public final Queue<BlockBreak> queuedBreaks = new LinkedBlockingQueue<>();
    public final PlayerBlockHistory blockHistory = new PlayerBlockHistory();
    public final ArrayDeque<AimSample> pendingRotations = new ArrayDeque<>();
    public final ArrayDeque<Movement> movementThisTick = new ArrayDeque<>(8);
    public final List<Movement> finalMovementsThisTick = new ObjectArrayList<>();
    public final LongSet visitedBlocks = new LongOpenHashSet();
    private final List<Integer> sensitivity = new EvictingList<>(14);
    private final List<Long> longTermPingList = new LinkedList<>();
    private final List<Long> pingList = new LinkedList<>();
    private final AtomicInteger transactionIDCounter = new AtomicInteger(0);

    public Exemptions exemptions;
    // ~~~ Movement & physics state ~~~
    public long lastTransSent = 0;
    public long lastTransReceived = 0;
    public double lastWasClimbing = 0;
    public boolean canSwimHop = false;
    public int riptideSpinAttackTicks = 0;
    public int powderSnowFrozenTicks = 0;
    public boolean hasGravity = true;
    public boolean playerEntityHasGravity = true;
    public double gravity;
    public float friction;
    public double speed;
    public Vector3d filterMojangStupidityOnMojangStupidity = new Vector3d();
    public double x;
    public double y;
    public double z;
    public double lastX;
    public double lastY;
    public double lastZ;
    public float yaw;
    public float pitch;
    public float lastYaw;
    public float lastPitch;
    public float lastTickYaw;
    public float lastTickPitch;
    public boolean serverOnGround;
    public boolean onGround;
    public boolean lastOnGround;
    public boolean isSneaking;
    public boolean wasSneaking;
    public float sneakOffset;
    public boolean isSprinting;
    public boolean lastSprinting;
    public boolean isFlying;
    public boolean canFly;
    public boolean wasFlying;
    public boolean isSwimming;
    public boolean wasSwimming;
    public boolean isClimbing;
    public boolean isGliding;
    public boolean wasGliding;
    public boolean isRiptidePose = false;
    public boolean isVoid;
    public int entityID;
    public boolean isSentRotate;
    public volatile boolean punish;
    public volatile boolean cancelCommand;
    @Nullable
    public volatile Player bukkitPlayer;
    public int lastServerChangeSlot;

    public Vec3d clientVelocity = new Vec3d();
    public Pose pose = Pose.STANDING;
    public Pose lastPose = Pose.STANDING;
    public int vehicleTicks;
    public boolean isInBed = false;
    public boolean lastInBed = false;
    public volatile long transactionPing = 0;
    public long lastBlockDig;
    public int windchargeAttackTick;
    public int respawnTick;
    public MovementFrame predictedVelocity = new MovementFrame(new Vec3d(), MovementFrame.FrameKind.Normal);
    public int food = 20;
    public long cancelledBlockTicks;
    public float depthStriderLevel;
    public float sneakingSpeedMultiplier = 0.3f;
    public float flySpeed;
    public Vec3d actualMovement = new Vec3d();

    public boolean clientClaimsLastOnGround;

    public boolean wasTouchingWater = false;
    public boolean wasWasTouchingWater = false;
    public boolean wasTouchingLava = false;

    public boolean slightlyTouchingLava = false;

    public boolean slightlyTouchingWater = false;
    public boolean wasEyeInWater = false;
    public FluidTag fluidOnEyes;
    public Vec3d stuckSpeedMultiplier = new Vec3d(1, 1, 1);

    public boolean lastSprintingForSpeed;
    public boolean worldChange;
    public boolean respawn;
    public boolean verticalCollision;
    public boolean clientControlledVerticalCollision;
    public double fallDistance;
    public double preMoveY = Double.NaN;
    public boolean isInPowderSnow;
    public boolean wasInPowderSnow;
    public boolean digging;

    public boolean skippedTickInActualMovement = false;
    public boolean placing;
    public FireworkTracker fireworkTracker;
    public CuboidShape boundingBox = GetBoundingBox.getBoundingBoxFromPosAndSizeRaw(x, y, z, 0.6f, 1.8f);

    public boolean isSlowMovement = false;
    public boolean isAttacking;
    public boolean basicDigging;
    public boolean finishDigging;
    public boolean dropItem;
    public boolean fireworkBoost;
    public int fireworkBoostTicks;

    public int movementPackets = 0;
    public VelocityUpdate firstBreadKB = null;
    public VelocityUpdate likelyKB = null;
    public VelocityUpdate firstBreadExplosion = null;
    public VelocityUpdate likelyExplosions = null;
    public int minAttackSlow = 0;
    public int maxAttackSlow = 0;
    public boolean softHorizontalCollision;
    public GameMode gamemode;
    public DimensionType dimensionType;
    public boolean horizontalCollision;
    public Vector3d bedPosition;
    public long lastBlockPlaceUseItem = 0;
    public long lastBlockBreak = 0;

    public boolean couldSkipTick = false;
    public SupportBlock supportBlock = new SupportBlock(null, false);

    public LastInstances lastInstances;
    public int totalFlyingPacketsSent;

    public Vec3d baseTickAddition = new Vec3d();
    public Vec3d baseTickWaterPushing = new Vec3d();
    public Vec3d startTickClientVel = new Vec3d();
    public long lastAttack = 0;
    public @Nullable String worldName;
    public int totalMovePacketsSent;
    public boolean serverOpenedInventoryThisTick;

    public volatile boolean noModifyPacketPermission = false;
    public volatile boolean noSetbackPermission = false;
    public boolean wasLastPredictionCompleteChecked;
    public boolean isJumping;
    public boolean lastJumping;
    @Setter
    @Getter
    public long lastFlying;

    public volatile boolean bypass = false;
    public int sinceWeaponShootTicks;
    private boolean forceStuckSpeed = true;
    public boolean lagging;
    public long lastFlyingDelay;
    public long lastDelayedFlyingPacket;
    public TrackedEntity target;
    public TrackedEntity lastTarget;
    public String teamName;
    public int moveTick;
    public boolean moving;
    public boolean inWeb;
    public boolean position, lastPosition, lastLastPosition;
    @Getter
    @Setter
    public PacketLocation locationData = new PacketLocation(0.0, 0.0, 0.0);
    @Getter
    @Setter
    public PacketLocation lastLocationData = new PacketLocation(0.0, 0.0, 0.0);
    public boolean rotate, lastRotate, lastLastRotate;
    public double deltaX;
    public double deltaY;
    public double deltaZ;
    public double lastDeltaX;
    public double lastDeltaY;
    public double lastDeltaZ;
    public double deltaXZ;
    public double lastDeltaXZ;
    public double acceleration;
    public double lastAcceleration;
    @Setter
    @Getter
    public int standTicks;
    public long lastDelayedMovePacket;
    public double vehicleX;
    public double vehicleY;
    public double vehicleZ;
    public double lastVehicleX;
    public double lastVehicleY;
    public double lastVehicleZ;
    public double vehicleDeltaX;
    public double vehicleDeltaY;
    public double vehicleDeltaZ;
    public double vehicleDeltaXZ;
    private boolean forceSlowMovement = true;
    public int sinceBukkitCancelMovementTicks;
    public int sinceMythicMobTicks;
    public int sinceMythicMobItemAttackTicks;
    public int sinceBreweryPushTicks;
    public int sinceGSitActionTick;
    public int sinceRiptideSpinTick;
    public int sinceMyPitActionTick;
    public int sinceChangeGamemodeTick;
    public int elytraTicks;
    public int outRidingTicks;
    public boolean hasInventoryOpen;
    public long lastInventoryOpen;
    public InventoryDesyncStatus inventoryDesyncStatus;
    public int velocitySinceTick;
    private long tranDelay;
    private long lastTranDelay;
    private long firstAttackTime = -1;
    private boolean isSkipTimeOut;
    private int wrappingTransactionCounter = -32768;
    private int transactionSkip;
    private int transactionJoinWaitTime;
    private volatile long lastTransactionPing = 0;
    @Getter
    private volatile int averagePing;
    @Setter
    @Getter
    private int currentSlot;
    private volatile long lastTransactionTime = System.nanoTime();
    private volatile PacketTracker viaPacketTracker;
    @Getter
    private volatile long playerClockAtLeast = System.nanoTime();

    private boolean debugPacketCancel = false;
    private int spamThreshold = 100;
    private int maxTransactionTime = 60;
    @Getter
    @Setter
    private boolean experimentalChecks = false;
    private volatile @Nullable UserConnection viaUserConnection;

    private boolean asyncTransactionSend = false;

    public PlayerSession(User user) {
        this.user = user;
        this.outRidingTicks = 300;
        this.dimensionType = user.getDimensionType();
        this.sinceWeaponShootTicks = 500;
        this.sinceMythicMobTicks = 500;
        this.sinceBukkitCancelMovementTicks = 500;
        this.sinceBreweryPushTicks = 100;
        this.sinceMythicMobItemAttackTicks = 500;
        this.sinceGSitActionTick = 500;
        this.sinceMyPitActionTick = 500;
        this.sinceChangeGamemodeTick = 200;
        this.elytraTicks = 300;
        this.respawnTick = 500;
        this.windchargeAttackTick = 200;
        this.sinceRiptideSpinTick = 200;
        this.fireworkBoostTicks = 200;
        this.uuid = user.getUUID();

        if (gamemode == null) {
            gamemode = GameMode.SURVIVAL;
        }

        boundingBox = GetBoundingBox.getBoundingBoxFromPosAndSizeRaw(x, y, z, 0.6f, 1.8f);

        fireworkTracker = new FireworkTracker(this);

        lastInstances = new LastInstances(this);
        exemptions = new Exemptions(this);
        clickTracker = new ClickTracker(this);
        packetActions = new PacketActions(this);
        checkIndex = new CheckIndex(this);
        rotationTracker = getCheckIndex().getRotationCheck(RotationTracker.class);
        penalties = new Penalties(this);
        motionRunner = new MotionRunner(this);
        tagIndex = new SyncedTags(this);

        clientWorld = new ClientWorld(this);
        clientEntities = new ClientEntities(this);
        uncertaintyWindow = new UncertaintyWindow(this);
        pointThreeEstimator = new PointThreeEstimator(this);

        if (getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14)) {
            final float scale = (float) clientEntities.getSelf().getAttributeValue(Attributes.SCALE);
            possibleEyeHeights[2] = new double[]{0.4 * scale, 1.62 * scale, 1.27 * scale};
            possibleEyeHeights[1] = new double[]{1.27 * scale, 1.62 * scale, 0.4 * scale};
            possibleEyeHeights[0] = new double[]{1.62 * scale, 1.27 * scale, 0.4 * scale};

        } else if (getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)) {
            possibleEyeHeights[2] = new double[]{0.4, 1.62, 1.54};
            possibleEyeHeights[1] = new double[]{1.54, 1.62, 0.4};
            possibleEyeHeights[0] = new double[]{1.62, 1.54, 0.4};
        } else {
            possibleEyeHeights[1] = new double[]{(double) (1.62f - 0.08f), (double) (1.62f)};
            possibleEyeHeights[0] = new double[]{(double) (1.62f), (double) (1.62f - 0.08f)};
        }
        onReload();
    }

    private static boolean isGlider(ItemStack stack, EquipmentSlot slot) {
        if (!stack.hasComponent(ComponentTypes.GLIDER) || stack.getDamageValue() >= (stack.getMaxDamage() - 1)) {
            return false;
        }

        Optional<ItemEquippable> equippable = stack.getComponent(ComponentTypes.EQUIPPABLE);
        return equippable.isPresent() && equippable.get().getSlot() == slot;
    }

    public void onPacketCancel() {
        if (spamThreshold != -1 && cancelledPackets.incrementAndGet() > spamThreshold && !isClientACUser()) {
            Logs.console("&c踢出玩家 &f" + getName() + " &c因为其发送了大量的数据包! &7(&b" + cancelledPackets + "&7)");
            disconnect(Component.translatable(PluginLoader.INSTANCE.getTranslations().i18nWithoutPrefix("kick.packet").replace("%pps%", cancelledPackets.incrementAndGet() + "")));
            cancelledPackets.set(0);
        }
    }

    public Set<MovementFrame> getPossibleVelocities() {
        Set<MovementFrame> set = new HashSet<>();

        if (firstBreadKB != null) {
            set.add(new MovementFrame(firstBreadKB.vector.clone(), MovementFrame.FrameKind.Knockback).returnNewModified(MovementFrame.FrameKind.FirstBreadKnockback));
        }

        if (likelyKB != null) {
            set.add(new MovementFrame(likelyKB.vector.clone(), MovementFrame.FrameKind.Knockback));
        }

        set.addAll(getPossibleVelocitiesMinusKnockback());
        return set;
    }

    public Set<MovementFrame> getPossibleVelocitiesMinusKnockback() {
        Set<MovementFrame> possibleMovements = new HashSet<>();
        possibleMovements.add(new MovementFrame(clientVelocity, MovementFrame.FrameKind.Normal));

        if (canSwimHop && !onGround) {
            possibleMovements.add(new MovementFrame(clientVelocity.clone().setY(0.3f), MovementFrame.FrameKind.Swimhop));
        }

        if (riptideSpinAttackTicks >= 0 && Collections.max(uncertaintyWindow.riptideEntities) > 0) {
            possibleMovements.add(new MovementFrame(clientVelocity.clone().multiply(-0.2), MovementFrame.FrameKind.Trident));
        }

        if (lastWasClimbing != 0) {
            possibleMovements.add(new MovementFrame(clientVelocity.clone().setY(lastWasClimbing + baseTickAddition.getY()), MovementFrame.FrameKind.Climbable));
        }

        for (MovementFrame data : new HashSet<>(possibleMovements)) {
            for (BlockFace direction : uncertaintyWindow.slimePistonBounces) {
                if (direction.getModX() != 0) {
                    possibleMovements.add(data.returnNewModified(data.vector.clone().setX(direction.getModX()), MovementFrame.FrameKind.SlimePistonBounce));
                } else if (direction.getModY() != 0) {
                    possibleMovements.add(data.returnNewModified(data.vector.clone().setY(direction.getModY()), MovementFrame.FrameKind.SlimePistonBounce));
                } else if (direction.getModZ() != 0) {
                    possibleMovements.add(data.returnNewModified(data.vector.clone().setZ(direction.getModZ()), MovementFrame.FrameKind.SlimePistonBounce));
                }
            }
        }

        return possibleMovements;
    }

    public void baseTickAddWaterPushing(Vec3d vector) {
        baseTickWaterPushing.add(vector);
    }

    public void baseTickAddVector(Vec3d vector) {
        clientVelocity.add(vector);
    }

    public void trackBaseTickAddition(Vec3d vector) {
        baseTickAddition.add(vector);
    }

    public boolean addTransactionResponse(short id) {
        if (!transactionsSent.isEmpty() && id > transactionsSent.peek().first() && !Timestamps.hasExpired(joinTime, transactionJoinWaitTime)) {

            if (transactionsSent.peek() != null) {
                getCheckIndex().getCheck(PacketTransactionOrder.class).startFlag("sent= " + id + "\nactually= " + transactionsSent.peek().first(), transactionsSent.size());
            }
        }
        Pair<Short, Long> data = null;
        boolean hasID = false;
        int skipped = 0;
        for (Pair<Short, Long> iterator : transactionsSent) {
            if (iterator.first() == id) {
                hasID = true;
                break;
            }
            skipped++;
        }

        if (hasID) {
            if (viaPacketTracker != null)
                viaPacketTracker.setIntervalPackets(viaPacketTracker.getIntervalPackets() - 1);

            if (skipped > transactionSkip && !Timestamps.hasExpired(joinTime, transactionJoinWaitTime))

                getCheckIndex().getCheck(PacketTransactionOrder.class).startFlag("skipped= " + skipped, skipped);

            do {
                data = transactionsSent.poll();
                if (data == null)
                    break;

                lastTransactionReceived.incrementAndGet();
                lastTransReceived = System.currentTimeMillis();
                lastTransactionPing = transactionPing;
                transactionPing = (System.nanoTime() - data.second());
                playerClockAtLeast = data.second();
                averagePing = (averagePing * 4 + getKeepAlivePing()) / 5;
            } while (data.first() != id);

            long now = System.currentTimeMillis();
            PacketDispatch.handleQueuedPlaces(this, false, 0, 0, now);
            PacketDispatch.handleQueuedBreaks(this, false, 0, 0, now);
            latencyTransactions.handleNettySyncTransaction(lastTransactionReceived.get());
        }

        return data != null;
    }

    public void sendTransaction() {
        sendTransaction(asyncTransactionSend);
    }

    public void sendTransaction(boolean async) {
        if (user.getEncoderState() != ConnectionState.PLAY) return;

        long currentTime = System.nanoTime();

        if (bypass && (currentTime - getPlayerClockAtLeast()) > 15e9) {
            return;
        }

        final TransactionStrategy strategy;

        if (!Timestamps.hasExpired(joinTime, 5)) {
            strategy = TransactionStrategy.resolve(PluginLoader.INSTANCE.getPluginSettings()
                    .getConfig().getStringElse("function.transaction.type", TransactionStrategy.DEFAULT.id()));
        } else {
            strategy = TransactionStrategy.DEFAULT;
        }

        short transactionID = getTransactionID(strategy);

        lastTransactionTime = currentTime;

        try {
            PacketWrapper<?> packet = createPacket(transactionID);

            if (async) {
                ChannelHelper.runInEventLoop(user.getChannel(), () -> {
                    addTransactionSend(transactionID);
                    user.writePacket(packet);
                });
            } else {
                addTransactionSend(transactionID);
                user.writePacket(packet);
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * 事务 ID 生成策略。
     *
     * <p>不同服务端/客户端组合对 ping 包回传的 ID 处理方式不同，所以这里提供三种生成方式。
     * 配置值按「机制」命名；历史配置里按第三方实现命名的取值仍然接受，映射见
     * {@link #LEGACY_ALIASES}，避免升级后配置失效。</p>
     */
    public enum TransactionStrategy {
        /** 负值递减：ID 从 0 向 -32767 递减，回传时可用于计算 RTT。 */
        SIGNED_DESCENDING("signed-descending"),
        /** 有符号回绕计数：从 -32768 起递增并回绕，兼容把 ID 当作有符号短整型直接回显的实现。 */
        WRAPPING_COUNTER("wrapping-counter"),
        /** 随机化：静止时用随机正整数，移动时固定为 1，避免被客户端预测。 */
        RANDOMIZED("randomized");

        /** 未配置或取值无法识别时使用的策略。 */
        public static final TransactionStrategy DEFAULT = SIGNED_DESCENDING;

        /** 历史配置取值到当前策略的映射，仅用于向后兼容。 */
        private static final Map<String, TransactionStrategy> LEGACY_ALIASES = Map.of(
                "grimac", SIGNED_DESCENDING,
                "verus", WRAPPING_COUNTER,
                "intave", RANDOMIZED);

        private final String id;

        TransactionStrategy(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        /**
         * 解析配置值：先按机制名匹配，再回落到历史别名，都不匹配时用默认策略。
         */
        public static TransactionStrategy resolve(String raw) {
            if (raw == null) return DEFAULT;

            String normalized = raw.trim().toLowerCase();
            for (TransactionStrategy strategy : values()) {
                if (strategy.id.equals(normalized)) return strategy;
            }
            return LEGACY_ALIASES.getOrDefault(normalized, DEFAULT);
        }
    }

    private short getTransactionID(TransactionStrategy strategy) {
        switch (strategy) {
            case WRAPPING_COUNTER:
                isSkipTimeOut = false;
                short counterID = (short) wrappingTransactionCounter;
                wrappingTransactionCounter = (wrappingTransactionCounter + 1) % 32767;
                return counterID;
            case RANDOMIZED:
                isSkipTimeOut = true;
                return moving ? (short) 1 : (short) (ThreadLocalRandom.current().nextInt(32767) + 1);
            case SIGNED_DESCENDING:
            default:
                isSkipTimeOut = false;
                return (short) (-1 * (transactionIDCounter.getAndIncrement() & 0x7FFF));
        }
    }

    private PacketWrapper<?> createPacket(short transactionID) {
        if (Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_17)) {
            return new WrapperPlayServerPing(transactionID);
        } else {
            return new WrapperPlayServerWindowConfirmation((byte) 0, transactionID, false);
        }
    }

    public void addTransactionSend(short id) {
        didWeSendThatTrans.add(id);
    }

    public boolean isEyeInFluid(FluidTag tag) {
        return this.fluidOnEyes == tag;
    }

    public double getEyeHeight() {
        if (getClientVersion().isOlderThan(ClientVersion.V_1_8)) return 1.62f - sneakOffset;
        return getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) ? pose.eyeHeight
                : isSneaking ? 1.54f : 1.62f;
    }

    public void timedOut() {
        disconnect(Component.translatable(PluginLoader.INSTANCE.getTranslations().i18nWithoutPrefix("kick.timed-out")));
    }

    public float getMaxUpStep() {
        final TrackedEntitySelf self = clientEntities.self;
        final TrackedEntity riding = self.getRiding();
        if (riding == null) {
            if (isSneaking && !lastOnGround && getClientVersion().isOlderThan(ClientVersion.V_1_8)) return 0f;
            return (float) self.getAttributeValue(Attributes.STEP_HEIGHT);
        }

        if (riding.isBoat) {
            return 0f;
        }

        float value = (float) riding.getAttributeValue(Attributes.STEP_HEIGHT);
        if (riding.isHappyGhast) {
            return ((TrackedEntityHappyGhast) riding).isControllingPassenger() ? Math.max(value, 1.0F) : value;
        }

        return value;
    }

    public void pollData() {

        if (lastTransSent != 0 && lastTransSent + 80 < System.currentTimeMillis()) {
            sendTransaction(true);
        }
        if ((System.nanoTime() - getPlayerClockAtLeast()) > PluginLoader.INSTANCE.getPluginSettings().getMaxPingTransaction() * 1e9) {
            if (!isSkipTimeOut) {
                timedOut();
            }
        }

        if (PluginLoader.INSTANCE.getSessionRegistry().exemptUsers.contains(user)) {
            PluginLoader.INSTANCE.getSessionRegistry().remove(user);
        }

        if (viaPacketTracker == null && HookInit.getViaPluginHook().isEnabled() && uuid != null) {
            UserConnection connection = Via.getManager().getConnectionManager().getConnectedClient(uuid);
            viaPacketTracker = connection != null ? connection.getPacketTracker() : null;
            this.viaUserConnection = connection;
        }

        if (uuid != null && this.bukkitPlayer == null) {
            this.bukkitPlayer = Bukkit.getPlayer(uuid);
            updatePermissions();
        }
    }

    public void disconnect(Component reason) {
        final Player player = getBukkitPlayer();
        if (player == null || !player.isOnline()) {
            return;
        }
        String textReason;
        if (reason instanceof TranslatableComponent translatableComponent) {
            textReason = translatableComponent.key();
        } else {
            textReason = LegacyComponentSerializer.legacySection().serialize(reason);
        }
        Logs.console("Disconnecting " + user.getProfile().getName() + " for " + Colors.stripColor(textReason));
        try {
            user.sendPacket(new WrapperPlayServerDisconnect(reason));
        } catch (Exception ignored) {
            Yuki.getInstance().getLogger().warning("Failed to send disconnect packet to disconnect " + user.getProfile().getName() + "! Disconnecting anyways.");
        }
        user.closeConnection();
        Bukkit.getScheduler().runTask(Yuki.getInstance(), () -> {
            player.kickPlayer(textReason);
        });
        PluginLoader.INSTANCE.getSessionRegistry().onDisconnect(user);
    }

    public void updateVelocityMovementSkipping() {
        if (!couldSkipTick) {
            couldSkipTick = pointThreeEstimator.determineCanSkipTick(BlockProperties.getFrictionInfluencedSpeed((float) (speed * (isSprinting ? 1.3 : 1)), this), getPossibleVelocitiesMinusKnockback());
        }

        Set<MovementFrame> knockback = new HashSet<>();
        if (firstBreadKB != null) knockback.add(new MovementFrame(firstBreadKB.vector, MovementFrame.FrameKind.Knockback));
        if (likelyKB != null) knockback.add(new MovementFrame(likelyKB.vector, MovementFrame.FrameKind.Knockback));

        boolean kbPointThree = pointThreeEstimator.determineCanSkipTick(BlockProperties.getFrictionInfluencedSpeed((float) (speed * (isSprinting ? 1.3 : 1)), this), knockback);
        checkIndex.getKnockback().setPointThree(kbPointThree);

        Set<MovementFrame> explosion = new HashSet<>();
        if (firstBreadExplosion != null)
            explosion.add(new MovementFrame(firstBreadExplosion.vector, MovementFrame.FrameKind.Explosion));
        if (likelyExplosions != null)
            explosion.add(new MovementFrame(likelyExplosions.vector, MovementFrame.FrameKind.Explosion));

        boolean explosionPointThree = pointThreeEstimator.determineCanSkipTick(BlockProperties.getFrictionInfluencedSpeed((float) (speed * (isSprinting ? 1.3 : 1)), this), explosion);
        checkIndex.getExplosion().setPointThree(explosionPointThree);

        if (kbPointThree || explosionPointThree) {
            uncertaintyWindow.lastPointThree.reset();
        }
    }

    public boolean isPointThree() {
        return getClientVersion().isOlderThan(ClientVersion.V_1_18_2);
    }

    public double getMovementThreshold() {
        return isPointThree() ? 0.03 : 0.0002;
    }

    public ClientVersion getClientVersion() {
        return Objects.requireNonNullElseGet(user.getClientVersion(), () -> ClientVersion.getById(Yuki.getInstance().getPacketEngine().getServerVersion().getProtocolVersion()));
    }

    public boolean isTickingReliablyFor(int ticks) {

        return !canSkipTicks() || (inVehicle()
                || !uncertaintyWindow.lastPointThree.hasOccurredSince(ticks))
                && !uncertaintyWindow.lastVehicleSwitch.hasOccurredSince(1);
    }

    @Override
    public void updatePermissions() {
        if (bukkitPlayer == null) return;
        this.noModifyPacketPermission = bukkitPlayer.hasPermission("yuki.exempt.modifypacket");
        this.noSetbackPermission = bukkitPlayer.hasPermission("yuki.exempt.setback");

        Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
            for (AbstractCheck check : getCheckIndex().allChecks.values()) {
                if (check instanceof Check) {
                    ((Check) check).updateExempted();
                }
            }
        });
    }

    public boolean inVehicle() {
        return clientEntities.self.inVehicle();
    }

    public ClientInventory getInventory() {
        return checkIndex.getInventory();
    }

    @Override
    public int getTransactionPing() {
        return Maths.floor(transactionPing / 1e6);
    }

    public double[] getPossibleEyeHeights() {
        if (this.getClientVersion().isOlderThan(ClientVersion.V_1_9)) {
            return this.isSneaking ? this.possibleEyeHeights[1] : this.possibleEyeHeights[0];
        } else {
            return switch (pose) {
                case FALL_FLYING,
                     SPIN_ATTACK,
                     SWIMMING ->
                        this.possibleEyeHeights[2];
                case NINE_CROUCHING, CROUCHING ->
                        this.possibleEyeHeights[1];
                default ->
                        this.possibleEyeHeights[0];
            };
        }
    }

    @Override
    public int getCps() {
        return clickTracker.getCps();
    }

    public int getLastTransactionPing() {
        return Maths.floor(lastTransactionPing / 1e6);
    }

    @Override
    public int getKeepAlivePing() {
        if (bukkitPlayer == null) return -1;
        return PacketEvents.getAPI().getPlayerManager().getPing(bukkitPlayer);
    }

    @Override
    public int getLastCps() {
        return clickTracker.getLastCps();
    }

    public boolean wouldCollisionResultFlagGroundSpoof(double inputY, double collisionY) {
        boolean verticalCollision = inputY != collisionY;
        boolean calculatedOnGround = verticalCollision && inputY < 0.0D;

        if (exemptOnGround()) return false;

        if (inputY == -CuboidShape.COLLISION_EPSILON && collisionY > -CuboidShape.COLLISION_EPSILON && collisionY <= 0)
            return false;

        return calculatedOnGround != onGround;
    }

    public boolean exemptOnGround() {
        return inVehicle()
                || Collections.max(uncertaintyWindow.pistonX) != 0
                || Collections.max(uncertaintyWindow.pistonY) != 0
                || Collections.max(uncertaintyWindow.pistonZ) != 0
                || uncertaintyWindow.isStepMovement
                || isFlying
                || canFly
                || uncertaintyWindow.isSteppingNearShulker
                || uncertaintyWindow.isSteppingOnFence
                || clientEntities.getSelf().isDead
                || isInBed
                || lastInBed
                || uncertaintyWindow.lastFlyingStatusChange.hasOccurredSince(30)
                || uncertaintyWindow.lastHardCollidingLerpingEntity.hasOccurredSince(3)
                || uncertaintyWindow.isOrWasNearGlitchyBlock;
    }

    public SetbackTeleports getSetbackTeleports() {
        return checkIndex.getSetbacks();
    }

    public void handleMountVehicle(int vehicleID) {
        clientEntities.serverPlayerVehicle = vehicleID;
        EntitySnapshot data = clientEntities.getTrackedEntity(vehicleID);

        if (data != null) {
            if (Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_9) && getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)) {
                if (EntityTypes.isTypeInstanceOf(data.getEntityType(), EntityTypes.BOAT) ||
                        EntityTypes.isTypeInstanceOf(data.getEntityType(), EntityTypes.ABSTRACT_HORSE) ||
                        data.getEntityType() == EntityTypes.PIG ||
                        data.getEntityType() == EntityTypes.STRIDER ||
                        data.getEntityType() == EntityTypes.CAMEL ||
                        data.getEntityType() == EntityTypes.HAPPY_GHAST) {

                    user.writePacket(new WrapperPlayServerEntityVelocity(vehicleID, new Vector3d()));
                }
            }
        }

        sendTransaction();

        latencyTransactions.addRealTimeTask(lastTransactionSent.get(), () -> this.vehicleFrame.wasVehicleSwitch = true);
    }

    public int getRidingVehicleId() {
        return clientEntities.getPacketEntityID(clientEntities.self.getRiding());
    }

    public void handleDismountVehicle(PacketSendEvent event) {
        EntityType entityType = getVehicleType();

        sendTransaction();

        clientEntities.serverPlayerVehicle = null;
        event.getTasksAfterSend().add(() -> {
            if (inVehicle()) {
                int ridingId = getRidingVehicleId();
                EntitySnapshot data = clientEntities.serverPositionsMap.get(ridingId);
                if (data != null) {
                    user.writePacket(new WrapperPlayServerEntityTeleport(ridingId, new Vector3d(data.getX(), data.getY(), data.getZ()), data.getYaw(), data.getPitch(), false));
                }
            }
        });

        latencyTransactions.addRealTimeTask(lastTransactionSent.get(), () -> {
            this.vehicleFrame.wasVehicleSwitch = true;

            if (getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_14) ||
                    (getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_5)
                            && EntityTypes.MINECART == entityType)) {
                clientEntities.removeSprintingAttribute();
            }
        });
    }

    public boolean canGlide() {
        if (getClientVersion().isOlderThan(ClientVersion.V_1_21_2)
                || Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThan(ServerVersion.V_1_21_2)) {
            final ItemStack chestPlate = getInventory().getChestplate();
            return chestPlate.getType() == ItemTypes.ELYTRA && chestPlate.getDamageValue() < chestPlate.getMaxDamage() - 1;
        }

        final ClientInventory inventory = getInventory();

        return isGlider(inventory.getHelmet(), EquipmentSlot.CHEST_PLATE)
                || isGlider(inventory.getChestplate(), EquipmentSlot.LEGGINGS)
                || isGlider(inventory.getLeggings(), EquipmentSlot.BOOTS)
                || isGlider(inventory.getBoots(), EquipmentSlot.OFF_HAND);
    }

    public void resyncPose() {
        if (getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14) && bukkitPlayer != null) {
            bukkitPlayer.setSneaking(!bukkitPlayer.isSneaking());
        }
    }

    public boolean canUseGameMasterBlocks() {

        return getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_10) || (gamemode == GameMode.CREATIVE && clientEntities.self.opLevel >= 2);
    }

    public boolean isInWaterOrRain() {
        return clientWorld.isRaining || Collisions.hasMaterial(this, boundingBox.copy().expand(0.1f), (block) -> Materials.isWater(ClientWorld.blockVersion, block.first()));
    }

    @Contract(pure = true)
    public boolean supportsEndTick() {
        return supportsEndTickPreVia() && Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_21_2);
    }

    @Contract(pure = true)
    public boolean supportsEndTickPreVia() {
        return getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_2);
    }

    @Contract(pure = true)
    public boolean canSkipTicks() {
        return getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) && !supportsEndTick();
    }

    @Contract(pure = true)
    public boolean canSkipTicksPreVia() {
        return getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) && !supportsEndTickPreVia();
    }

    @Override
    public void runSafely(Runnable runnable) {
        ChannelHelper.runInEventLoop(this.user.getChannel(), runnable);
    }

    @Override
    public int getLastTransactionReceived() {
        return lastTransactionReceived.get();
    }

    @Override
    public int getLastTransactionSent() {
        return lastTransactionSent.get();
    }

    @Override
    public void addRealTimeTask(int transaction, Runnable runnable) {
        latencyTransactions.addRealTimeTask(transaction, runnable);
    }

    @Override
    public String getName() {
        return user.getName();
    }

    @Override
    public UUID getUniqueId() {
        return user.getProfile().getUUID();
    }

    @Override
    public String getBrand() {
        return getCheckIndex().getCheck(PayloadValidator.class).getBrand();
    }

    @Override
    public @Nullable String getBukkitWorldName() {
        return bukkitPlayer != null ? bukkitPlayer.getWorld().getName() : null;
    }

    @Override
    public @Nullable UUID getBukkitWorldUID() {
        return bukkitPlayer != null ? bukkitPlayer.getWorld().getUID() : null;
    }

    @Override
    public String getVersionName() {
        return getClientVersion().getReleaseName();
    }

    @Override
    public double getHorizontalSensitivity() {
        return rotationTracker.getSensitivityX();
    }

    @Override
    public double getVerticalSensitivity() {
        return rotationTracker.getSensitivityY();
    }

    @Override
    public boolean isTeleporting() {
        return packetState.lastPacketWasTeleport;
    }

    @Override
    public boolean isVanillaMath() {
        return trig.isVanillaMath();
    }

    @Override
    public Collection<? extends AbstractCheck> getChecks() {
        return getCheckIndex().allChecks.values();
    }

    public void runNettyTaskInMs(Runnable runnable, int ms) throws IllegalStateException {
        final Player bukkitPlayer = Bukkit.getPlayer(user.getName());

        if (bukkitPlayer == null) {
            return;
        }

        final Channel channel = (Channel) PacketEvents.getAPI().getPlayerManager().getChannel(bukkitPlayer);

        if (!channel.isRegistered()) {
            channel.eventLoop().register(channel);
        }

        if (!channel.eventLoop().inEventLoop()) {
            channel.eventLoop().execute(() -> channel.eventLoop().schedule(runnable, ms, TimeUnit.MILLISECONDS));
        } else {
            channel.eventLoop().schedule(runnable, ms, TimeUnit.MILLISECONDS);
        }
    }

    public void onReload() {
        forceStuckSpeed = PluginLoader.INSTANCE.getPluginSettings().getConfig().getBooleanElse("function.force-mitigate-types.stuck-move", true);
        forceSlowMovement = PluginLoader.INSTANCE.getPluginSettings().getConfig().getBooleanElse("function.force-mitigate-types.slow-move", true);
        spamThreshold = PluginLoader.INSTANCE.getPluginSettings().getConfig().getIntElse("function.limit.packet", 100);
        transactionSkip = PluginLoader.INSTANCE.getPluginSettings().getConfig().getIntElse("PacketTransactionOrder.skips", 0);
        transactionJoinWaitTime = PluginLoader.INSTANCE.getPluginSettings().getConfig().getIntElse("PacketTransactionOrder.join-time", 5);
        asyncTransactionSend = PluginLoader.INSTANCE.getPluginSettings().getConfig().getBooleanElse("function.transaction.netty", false);
    }

    public long elapsedMS(long now, long time) {
        return (long) ((double) (now - time) / 1000000.0);
    }

    @Override
    public boolean isMoveLagging() {
        long now = System.currentTimeMillis();
        return now - lastDelayedMovePacket < 220L || packetState.lastPacketWasTeleport;
    }

    @Override
    public boolean isFlyingLagging() {
        return exemptions.isExempt(ExemptType.NFPGAY) ? !Timestamps.elapsed(lastDelayedFlyingPacket, 250L) && !moving : !Timestamps.elapsed(lastDelayedFlyingPacket, 250L);
    }

    @Override
    public double getTPS() {
        if (bukkitPlayer == null) {
            return 0;
        }
        return PaperSupport.getTPS();
    }

    @Override
    public String getChannel() {
        return getCheckIndex().getCheck(PayloadValidator.class).getChannel();
    }

    public void randomiseAim(Player player, Location location) {
        location.clone().setPitch((float) Math.max(-90, ThreadLocalRandom.current().nextInt(90)));
        location.clone().setYaw((float) Math.max(-180, ThreadLocalRandom.current().nextInt(180)));
        PaperSupport.teleport(player, location);
        locationData.setPitch(location.getPitch());
        locationData.setYaw(location.getYaw());
        locationData.setX(location.getX());
        locationData.setY(location.getY());
        locationData.setZ(location.getZ());
        setYaw(location.getYaw());
        setPitch(location.getPitch());
    }

    @Override
    public boolean isClientACUser() {
        return false;
    }

    @Override
    public void mitigateDamage(String name) {
        if (!AttackInterceptor.user.contains(name) && PluginLoader.INSTANCE.getPluginSettings().isMitigateReduceDamage()) {
            AttackInterceptor.user.add(name);
        }
    }

    public void mitigateDamage() {
        final String name = getName();
        if (!AttackInterceptor.user.contains(name) && PluginLoader.INSTANCE.getPluginSettings().isMitigateReduceDamage()) {
            AttackInterceptor.user.add(name);
        }
    }

    public boolean hasAttackedSince(long time) {
        return System.currentTimeMillis() - lastAttack < time;
    }

    public boolean hasBlockPlaceSince(long time) {
        return System.currentTimeMillis() - lastBlockPlaceUseItem < time;
    }

    @Override
    public void addRealTimeTaskAsync(int transaction, Runnable runnable) {
        latencyTransactions.addRealTimeTaskAsync(transaction, runnable);
    }

    @Override
    public int calculateSensitivity() {
        if (Maths.getDistinct(getSensitivity()) != getSensitivity().size()) {
            final Set<Integer> prev = new HashSet<>();
            for (int i : getSensitivity()) {
                if (prev.contains(i / 5)) {
                    return i;
                } else prev.add(i / 5);
            }
        }

        return -1;
    }

    public TrackedEntity getVehicle() {
        return clientEntities.self.riding;
    }

    public EntityType getVehicleType() {
        return inVehicle() ? getVehicle().type : null;
    }

    public void addMovementThisTick(Movement movement) {
        if (this.movementThisTick.size() >= 100) {
            Movement firstMovement = this.movementThisTick.removeFirst();
            Movement secondMovement = this.movementThisTick.removeFirst();
            Movement mergedMovement = new Movement(firstMovement.from(), secondMovement.to(), false);
            this.movementThisTick.addFirst(mergedMovement);
        }

        this.movementThisTick.add(movement);
    }

    public int getViaTranslatedClientBlockID(int blockStateId) {
        if (this.viaUserConnection == null) {
            return blockStateId;
        }

        final ProtocolVersion clientVersion = this.viaUserConnection.getProtocolInfo().protocolVersion();
        final ProtocolVersion serverVersion = this.viaUserConnection.getProtocolInfo().serverProtocolVersion();

        final List<ProtocolPathEntry> protocolPath = Via.getManager().getProtocolManager().getProtocolPath(clientVersion, serverVersion);
        if (protocolPath == null) {
            return blockStateId;
        }

        for (int i = protocolPath.size() - 1; i >= 0; i--) {
            final Protocol<?, ?, ?, ?> protocol = protocolPath.get(i).protocol();
            if (protocol.getMappingData() != null && protocol.getMappingData().getBlockStateMappings() != null) {
                blockStateId = protocol.getMappingData().getNewBlockStateId(blockStateId);
            }
        }

        return blockStateId;
    }

    public record Movement(Vector3d from, Vector3d to, boolean axisIndependant) {
    }

}
