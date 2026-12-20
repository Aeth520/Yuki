package cn.aeth520.yuki.util.client;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PositionCheck;
import cn.aeth520.yuki.state.player.CooldownRecord;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PositionUpdate;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemUseCooldown;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.resources.ResourceLocation;

import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Compensates the attack cooldown for the player latency.
 */
@CheckData(
        utilityClass = true,
        description = "Compensates the attack cooldown for the player latency"
)
public final class CooldownTimeline extends Check implements PositionCheck {
    private final ConcurrentHashMap<ResourceLocation, CooldownRecord> itemCooldownMap = new ConcurrentHashMap<>();

    public CooldownTimeline(PlayerSession playerSession) {
        super(playerSession);
    }

    @Override
    public void onPositionUpdate(PositionUpdate positionUpdate) {
        for (Iterator<Map.Entry<ResourceLocation, CooldownRecord>> it = itemCooldownMap.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<ResourceLocation, CooldownRecord> entry = it.next();

            if (entry.getValue().getTransaction() < player.lastTransactionReceived.get()) {
                entry.getValue().tick();
            }

            if (entry.getValue().getTicksRemaining() <= 0) it.remove();
        }
    }

    public boolean hasItem(ItemStack item) {
        if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_21_2)) {
            ItemUseCooldown cooldown = item.getComponentOr(ComponentTypes.USE_COOLDOWN, null);
            if (cooldown != null) {
                final Optional<ResourceLocation> cooldownGroup = cooldown.getCooldownGroup();

                if (cooldownGroup.isPresent()) {
                    return itemCooldownMap.containsKey(cooldownGroup.get());
                }
            }
        }

        return itemCooldownMap.containsKey(item.getType().getName());
    }

    public void addCooldown(ResourceLocation location, int cooldown, int transaction) {
        if (cooldown == 0) {
            removeCooldown(location);
            return;
        }

        itemCooldownMap.put(location, new CooldownRecord(cooldown, transaction));
    }

    public void removeCooldown(ResourceLocation location) {
        itemCooldownMap.remove(location);
    }
}
