package cn.aeth520.yuki.pipeline.bukkit;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.combat.killaura.AttackProtocolOrder;
import cn.aeth520.yuki.check.combat.reach.ReachRaytrace;
import cn.aeth520.yuki.command.sub.Mitigate;
import cn.aeth520.yuki.entity.attribute.ValuedAttribute;
import cn.aeth520.yuki.pipeline.bukkit.abstracts.SessionEventBridge;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.message.Logs;
import cn.aeth520.yuki.util.trace.AABB;
import cn.aeth520.yuki.util.trace.EntityVisibility;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class AttackInterceptor extends SessionEventBridge {
    public static final Set<String> user = ConcurrentHashMap.newKeySet();

    private static volatile List<String> cachedBlacklistRaw = List.of();
    private static volatile Set<Material> cachedBlacklist = Set.of();
    private static final Set<String> warnedInvalid = ConcurrentHashMap.newKeySet();

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerAttack(EntityDamageByEntityEvent event) {
        Entity damagerEntity = event.getDamager();
        Entity target = event.getEntity();

        if (damagerEntity instanceof Player damager) {
            PlayerSession data = getData(damager);

            wallHack(damager, target);

            postCheck(data);

            reduceDamage(damager, data, event);
        }

        if (Mitigate.teleport_entity.contains(target) && event.getDamager() instanceof Player) {
            Mitigate.violationMap.add(target);
            event.setCancelled(true);
        }
    }

    private void wallHack(Player damager, Entity target) {
        Bukkit.getScheduler().runTask(Yuki.getInstance(), () -> {
            boolean isVisible = EntityVisibility.isEntityVisible(damager.getWorld(),
                    damager.getEyeLocation(),
                    AABB.of(target),
                    parseMaterials(
                            PluginLoader.INSTANCE.getPluginSettings()
                                    .getConfig()
                                    .getStringList("Reach.ray-trace-blacklist")
                    )
            );

            if (!isVisible) {
                Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
                    PlayerSession data = getData(damager);
                    ReachRaytrace check = data.getCheckIndex().getCheck(ReachRaytrace.class);
                    if (check != null) {
                        if (check.reportViolation("target= " + target.getName() + "\nloc= " + damager.getEyeLocation().clone())) {
                            data.mitigateDamage();

                            Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), (Runnable) data::mitigateDamage, 40L);
                        }
                    }
                });
            }
        });
    }

    private void postCheck(PlayerSession data) {
        Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
            if (data != null) {
                AttackProtocolOrder orderCheck = data.getCheckIndex().getCheck(AttackProtocolOrder.class);
                if (orderCheck != null) {
                    double diff = Math.abs(System.currentTimeMillis() - data.getLastFlying());

                    if (data.getClientVersion().isOlderThan(ClientVersion.V_1_9)
                            && diff <= 3 && (System.currentTimeMillis() - data.getTranDelay()) < 60
                            && data.getTransactionPing() < 300) {
                        if (orderCheck.buffer++ > 6) {
                            if (orderCheck.reportViolation("(Order)\ndiff= " + diff)) {
                                if (orderCheck.getViolations() > 4) {
                                    data.mitigateDamage();
                                }
                            }
                        } else {
                            orderCheck.decayBufferOrViolations();
                        }
                    }
                }
            }
        });
    }

    private void reduceDamage(Player damager, PlayerSession data, EntityDamageByEntityEvent event) {
        if (user.contains(damager.getName()) && !event.isCancelled()) {
            double originalDamage = event.getDamage();
            double newDamage = calculateDamage(originalDamage, data);
            event.setDamage(newDamage);

            Logs.mitigate("&b" + damager.getName() + " &7has been reduced damage " +
                    String.format("%.2f", originalDamage) + " -> " +
                    String.format("%.2f", newDamage) + " &7(&b" +
                    event.getEntity().getName() + "&7)");

            user.remove(damager.getName());
        }

        if (event.isCancelled()) {
            if (data != null) {
                data.lastAttack = System.currentTimeMillis();
                if (data.isAttacking) {
                    data.isAttacking = false;
                }
            }
        }
    }

    private double calculateDamage(double gotDamage, PlayerSession data) {
        String type = PluginLoader.INSTANCE.getPluginSettings().getConfig()
                .getStringElse("mitigates.attack.reduce-type", "Dynamic").toLowerCase();

        return switch (type) {
            case "dynamic" -> mathDamage(gotDamage, data);
            case "fixed" -> calculateFixedDamage(gotDamage);
            case "attackspeed" -> calculateSpeedBasedDamage(gotDamage, data);
            case "random" -> calculateRandomDamage(gotDamage);
            case "strict" -> calculateStrictDamage(gotDamage);
            default -> gotDamage;
        };
    }

    /**
     * 严格档：直接按固定比例削减伤害，不做动态补偿。
     */
    private double calculateStrictDamage(double gotDamage) {
        return gotDamage * 0.2;
    }

    private double calculateSpeedBasedDamage(double damage, PlayerSession data) {
        ValuedAttribute attackSpeed = data.getClientEntities().getSelf()
                .getAttribute(Attributes.MOVEMENT_SPEED).orElse(null);
        if (attackSpeed == null) return damage;

        double value = attackSpeed.get();
        double mitigationFactor = Math.min((value - 4) * 0.1, 0.3);
        return Math.max(damage - (damage * mitigationFactor), 0.5);
    }

    private double calculateRandomDamage(double damage) {
        double randomFactor = Math.random() * 0.4 + 0.2;
        return Math.max(damage * randomFactor, 0.5);
    }

    private double mathDamage(double damage, PlayerSession player) {
        double needDamage = switch ((int) damage) {
            case 11 -> 10;
            case 10 -> 8.5;
            case 9 -> 6.5;
            case 8 -> 5.5;
            case 7 -> 4.5;
            case 6 -> 3.5;
            case 5 -> 2.5;
            case 4 -> 1.5;
            case 3 -> 1.0;
            case 2 -> 0.5;
            default -> damage >= 12 ? 10 : 0.3;
        };

        needDamage *= (Math.random() * 0.3 + 0.2);
        needDamage = Math.max(needDamage, 0.5);

        if ((player.firstBreadKB != null && player.firstBreadKB.isSetback) ||
                (player.firstBreadExplosion != null && player.firstBreadExplosion.isSetback)) {
            needDamage = Math.max(damage - 1.5, 0.5);
        }

        return Math.max(damage - needDamage, 0.5);
    }

    private double calculateFixedDamage(double damage) {
        double mitigationPercentage = PluginLoader.INSTANCE.getPluginSettings().getConfig()
                .getDoubleElse("mitigates.attack.damage", 50);
        mitigationPercentage = Math.max(1, Math.min(99, mitigationPercentage));

        return Math.max(damage * (mitigationPercentage / 100.0), 0.5);
    }

    private Set<Material> parseMaterials(List<String> names) {
        // Cache the parsed result: this runs from wallHack on every attack, so re-reading the config
        // and resolving the enums on each call is wasted work.
        List<String> snapshot = List.copyOf(names);
        if (snapshot.equals(cachedBlacklistRaw)) {
            return cachedBlacklist;
        }

        Set<Material> set = new HashSet<>();
        for (String name : names) {
            Material material = parseEnum(Material.class, name, "material");
            if (material != null) {
                set.add(material);
            }
        }
        cachedBlacklistRaw = snapshot;
        cachedBlacklist = set;
        return set;
    }

    private <T extends Enum<T>> T parseEnum(Class<T> enumClass, String name, String typeName) {
        try {
            return Enum.valueOf(enumClass, name.toUpperCase());
        } catch (IllegalArgumentException e) {
            // Old/new material names coexist in the config on purpose (see AGENT.md rule 5):
            // a name the running server version does not know is simply skipped. Keep the
            // note on the debug channel only so normal consoles stay clean.
            if (warnedInvalid.add(typeName + ":" + name.toUpperCase())) {
                Logs.debug("Invalid " + typeName + " | " + name);
            }
            return null;
        }
    }
}
