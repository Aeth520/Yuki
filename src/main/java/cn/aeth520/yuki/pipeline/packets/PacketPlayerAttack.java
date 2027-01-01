package cn.aeth520.yuki.pipeline.packets;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.player.packet.PacketEntityExistence;
import cn.aeth520.yuki.core.plugin.init.HookInit;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.entity.TrackedEntityHorse;
import cn.aeth520.yuki.pipeline.packets.abstracts.SessionPacketBridge;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.NmsBridge;
import cn.aeth520.yuki.util.hook.MythicMobsReflect;

import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.enchantment.type.EnchantmentTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;

public class PacketPlayerAttack extends SessionPacketBridge {
    public PacketPlayerAttack() {
        super(PacketListenerPriority.LOWEST);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity interact = new WrapperPlayClientInteractEntity(event);
            final PlayerSession player = getData(event.getUser());

            if (player == null) return;

            if (!player.clientEntities.entityMap.containsKey(interact.getEntityId()) && !player.clientEntities.serverPositionsMap.containsKey(interact.getEntityId())

                    && (!player.clientEntities.entitiesRemovedThisTick.contains(interact.getEntityId()) || player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14))) {
                final PacketEntityExistence badPacketsN = player.checkIndex.getCheck(PacketEntityExistence.class);
                if (badPacketsN.buffer++ > 2) {
                    if (badPacketsN.reportViolation("(DSync?)\ne= " + interact.getEntityId() + "\nserver= false")) {
                        player.mitigateDamage();
                        event.setCancelled(true);
                        player.onPacketCancel();
                    }
                } else {
                    badPacketsN.decayBufferOrViolations();
                }
                return;
            }

            if (interact.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                if (PluginLoader.INSTANCE.getPluginSettings().isMitigateUseItem()) {
                    NmsBridge.resetItemUsage(player.bukkitPlayer);
                }
                player.totalFlyingPacketsSent = 0;
                player.isAttacking = true;
                player.lastAttack = event.getTimestamp();
                player.dropItem = false;
                TrackedEntity entity = player.clientEntities.getEntity(interact.getEntityId());
                if (entity == null) {
                    return;
                }
                player.target = entity;
                player.lastTarget = player.target;
                org.bukkit.inventory.ItemStack main = SpigotConversionUtil.toBukkitItemStack(player.getInventory().getItemInHand(InteractionHand.MAIN_HAND));
                org.bukkit.inventory.ItemStack off = SpigotConversionUtil.toBukkitItemStack(player.getInventory().getItemInHand(InteractionHand.OFF_HAND));

                org.bukkit.inventory.ItemStack mythicItem = null;

                if (HookInit.getMythicMobsHook().isEnabled()) {
                    if (MythicMobsReflect.isMythicItem(main)) {
                        mythicItem = main;
                    }

                    if (off != null && MythicMobsReflect.isMythicItem(off)) {
                        mythicItem = off;
                    }

                    if (mythicItem != null && !isStackable(mythicItem)) {
                        player.setSinceMythicMobItemAttackTicks(0);
                    }
                }

                if (player.clientEntities.self.getAttributeValue(Attributes.ATTACK_DAMAGE) <= 0) return;

                ItemStack heldItem = player.getInventory().getHeldItem();

                // 客户端攻击 Interaction 实体后不会进入减速阶段
                if (entity.type != EntityTypes.INTERACTION
                        && (!entity.isLivingEntity
                        || entity.type == EntityTypes.PLAYER
                        || entity.type == EntityTypes.PAINTING
                        || entity.type == EntityTypes.ENDER_DRAGON
                        && player.getClientVersion().isOlderThan(ClientVersion.V_1_21_2))) {
                    int knockBackLevel = player.getClientVersion().isOlderThan(ClientVersion.V_1_21) && heldItem != null
                            ? heldItem.getEnchantmentLevel(EnchantmentTypes.KNOCKBACK, Yuki.getInstance().getPacketEngine().getServerVersion().toClientVersion())
                            : 0;
                    final boolean hasNegativeKB = knockBackLevel < 0;

                    final boolean isLegacyPlayer = player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8);

                    final boolean noCooldown = isLegacyPlayer || Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThan(ServerVersion.V_1_9);
                    if (!isLegacyPlayer) {
                        knockBackLevel = Math.max(knockBackLevel, 0);
                    }

                    if ((player.lastSprinting && !hasNegativeKB && noCooldown) || knockBackLevel > 0) {
                        player.minAttackSlow++;
                        player.maxAttackSlow++;

                        if (knockBackLevel == 0) {
                            player.maxAttackSlow = player.minAttackSlow = 1;
                        }
                    } else if (!isLegacyPlayer && player.lastSprinting) {
                        if (player.maxAttackSlow > 0
                                && Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_9)
                                && player.clientEntities.self.getAttributeValue(Attributes.ATTACK_SPEED) < 16) {
                            return;
                        }

                        player.maxAttackSlow++;
                    }
                }
            } else if (interact.getAction() == WrapperPlayClientInteractEntity.InteractAction.INTERACT) {

                if (player.clientEntities.getEntity(interact.getEntityId()) instanceof TrackedEntityHorse
                        && player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_13)) {
                    player.packetState.horseInteractCausedForcedRotation = true;
                }
            }
        }
    }

    public boolean isStackable(org.bukkit.inventory.ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return true;
        }
        return item.getMaxStackSize() > 1;
    }
}
