package cn.aeth520.yuki.command.sub;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.combat.killaura.HitAccuracy;
import cn.aeth520.yuki.command.AbstractCommand;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.NmsBridge;
import cn.aeth520.yuki.protocol.nms.PaperSupport;

import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerHeldItemChange;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public final class Mitigate extends AbstractCommand {
    public static final Set<Entity> teleport_entity = new HashSet<>();
    private static final Map<String, MitigationType> TYPES;
    public static Set<Entity> violationMap = new HashSet<>();

    static {
        Map<String, MitigationType> types = new LinkedHashMap<>();

        types.put("damage", (data, sender, target, args) -> {
            data.mitigateDamage();
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.mitigate.types.damage.message"));
        });

        types.put("resetitem", (data, sender, target, args) -> {
            NmsBridge.resetItemUsage(target);
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.mitigate.types.reset-item.message"));
        });

        MitigationType knockbackAction = (data, sender, target, args) -> {
            double x = PluginLoader.INSTANCE.getPluginSettings().getConfig().getDoubleElse("function.knock-back.x", 0.75);
            double y = PluginLoader.INSTANCE.getPluginSettings().getConfig().getDoubleElse("function.knock-back.y", 0.5);
            double z = PluginLoader.INSTANCE.getPluginSettings().getConfig().getDoubleElse("function.knock-back.z", 0.75);
            target.setVelocity(new Vector(x, y, z));
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.mitigate.types.knock-back.message"));
        };
        types.put("knockback", knockbackAction);
        types.put("kb", knockbackAction);

        types.put("rotate", (data, sender, target, args) -> {
            data.randomiseAim(target, target.getLocation());
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.mitigate.types.rotate.message"));
        });

        types.put("shuffle", (data, sender, target, args) -> {
            int randomSlot = ThreadLocalRandom.current().nextInt(9);

            WrapperPlayServerHeldItemChange slotPacket = new WrapperPlayServerHeldItemChange(randomSlot);
            data.user.writePacket(slotPacket);

            data.packetState.lastSlotSelected = randomSlot;
            data.getInventory().inventory.selected = randomSlot;
            data.getInventory().requiresRefresh = true;
            data.packetState.setSlowedByUsingItem(false);

            if (data.bukkitPlayer != null) {
                data.bukkitPlayer.updateInventory();
                data.bukkitPlayer.getInventory().setHeldItemSlot(randomSlot);
            }

            NmsBridge.resetItemUsage(target);
            data.user.flushPackets();

            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.mitigate.types.shuffle.message").replace("%slot%", String.valueOf(randomSlot)));
        });

        types.put("food", (data, sender, target, args) -> {
            int original = target.getFoodLevel();
            target.setFoodLevel(0);
            Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), () -> {
                if (target.isOnline()) {
                    target.setFoodLevel(original);
                }
            }, 20L);
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.mitigate.types.food.message"));
        });

        types.put("resync", (data, sender, target, args) -> {
            data.resyncPose();
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.mitigate.types.resync.message"));
        });
        types.put("killaura", (data, sender, target, args) -> {
            if (data.target == null) return;

            TrackedEntity targetEntity = data.getTarget();
            if (targetEntity == null || targetEntity.isDead || targetEntity.getType() != EntityTypes.PLAYER) {
                sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.mitigate.types.killaura.not-target"));
                return;
            }

            Player targetPlayer = Bukkit.getPlayer(targetEntity.getUuid());
            Location originalLoc;
            if (targetPlayer != null) {
                originalLoc = targetPlayer.getLocation().clone();
            } else {
                originalLoc = null;
            }

            Vector direction = target.getLocation().getDirection().normalize();
            Location behindLoc = target.getLocation().add(direction.multiply(-1.5));

            behindLoc.setY(target.getLocation().getY() + 0.85);
            behindLoc.setYaw(target.getLocation().getYaw());

            PaperSupport.teleport(targetPlayer, behindLoc);
            teleport_entity.add(targetPlayer);
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(targetPlayer, "commands.mitigate.types.killaura.message").replace("%target%", target.getName()));

            Bukkit.getScheduler().runTaskLater(Yuki.getInstance(), () -> {
                if (teleport_entity.contains(targetPlayer)) {
                    PaperSupport.teleport(targetPlayer, originalLoc);
                    sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(targetPlayer, "commands.mitigate.types.killaura.pull-back").replace("%target%", target.getName()));
                    teleport_entity.remove(targetPlayer);
                    if (violationMap.contains(targetPlayer)) {
                        Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
                            if (data.getCheckIndex().getCheck(HitAccuracy.class) != null) {
                                data.getCheckIndex().getCheck(HitAccuracy.class).reportViolation("impossible attack?");
                                violationMap.remove(targetPlayer);
                                sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(targetPlayer, "commands.mitigate.types.killaura.attacked").replace("%target%", target.getName()));
                            }
                        });
                    }
                }
            }, PluginLoader.INSTANCE.getPluginSettings().getConfig().getIntElse("commands.mitigate.types.killaura.tick", 10));
        });
        TYPES = Collections.unmodifiableMap(types);
    }

    public Mitigate() {
        super("mitigate", "yuki.commands.mitigate", false);
    }

    @Override
    public List<String> tabCompleter(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            String partial = args[0].toLowerCase();
            List<String> list = new ArrayList<>();
            for (Player player : Bukkit.getOnlinePlayers()) {
                String name = player.getName();
                if (name.toLowerCase().startsWith(partial)) {
                    list.add(name);
                }
            }
            return list;
        } else if (args.length == 2) {
            String partial = args[1].toLowerCase();
            List<String> list = new ArrayList<>();
            for (String type : TYPES.keySet()) {
                if (type.startsWith(partial)) {
                    if (sender.hasPermission("yuki.commands.mitigate." + type)) {
                        list.add(type);
                    }
                }
            }
            return list;
        }
        return Collections.emptyList();
    }

    @Override
    public void execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
        if (args.length < 1) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("commands.mitigate.usage"));
            return;
        }

        String playerName = args[0];
        Player target = Bukkit.getPlayer(playerName);
        if (target == null) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("not-found").replace("%player%", playerName));
            return;
        }

        if (target == sender) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("not-my-self"));
            return;
        }

        PlayerSession data = PluginLoader.INSTANCE.getSessionRegistry().getPlayer(target);
        if (data == null) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "not-data-user"));
            return;
        }

        String typeName = (args.length >= 2) ? args[1].toLowerCase() : PluginLoader.INSTANCE.getPluginSettings().getConfig().getStringElse("commands.mitigate.default-type", "damage");

        MitigationType mitigation = TYPES.get(typeName);
        if (mitigation == null) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("commands.mitigate.invalid-type").replace("%type%", typeName));
            return;
        }

        if (!sender.hasPermission("yuki.commands.mitigate." + typeName)) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("no-permission"));
            return;
        }

        mitigation.execute(data, sender, target, args);
    }

    @FunctionalInterface
    private interface MitigationType {
        void execute(PlayerSession data, CommandSender sender, Player target, String[] args);
    }
}
