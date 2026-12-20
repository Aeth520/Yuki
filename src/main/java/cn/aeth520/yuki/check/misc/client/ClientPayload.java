package cn.aeth520.yuki.check.misc.client;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;

import java.util.Map;
import java.util.StringJoiner;

/**
 * Sent Invalid Payload While Player Joined.
 */
@CheckData(
        name = "ClientPayload",
        type = CheckType.CLIENT,
        configName = "ClientPayload",
        description = "Sent Invalid Payload While Player Joined"
)
public final class ClientPayload extends Check implements PacketCheck {
    private static final Map<String, String> BRAND_MAP = Map.ofEntries(
            Map.entry("sb123", "XinXin"),
            Map.entry("LMC", "LabyMod"),
            Map.entry("labymod3:main", "OldLabyMod"),
            Map.entry("Lunar-Client", "Lunar"),
            Map.entry("lunarclient:pelBWJH", "Lunar"),
            Map.entry("CB", "CheatBreaker"),
            Map.entry("PLC18", "PvPLounge"),
            Map.entry("Cracked Vape", "Cracked Vape"),
            Map.entry("fuck", "FuckClient"),
            Map.entry("Misplace", "MisPlacement"),
            Map.entry("Reach Mod", "Reach-Mod"),
            Map.entry("Synergy", "Synergy"),
            Map.entry("\u0007Synergy", "Invalid-Synergy"),
            Map.entry("utvIx", "ETB1"),
            Map.entry("NNfMC", "ETB2"),
            Map.entry("enjoytheban", "ETB3")
    );
    private boolean shouldCheckMeteor;

    public ClientPayload(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        // The brand arrives through PLUGIN_MESSAGE(minecraft:brand) and is sent once on join.
        // Without this filter, every packet would append to the joiner again (unbounded memory growth)
        // and re-trigger flags.
        if (event.getPacketType() != PacketType.Play.Client.PLUGIN_MESSAGE) return;

        // Local variable so accumulation cannot leak across packets through an instance field.
        final StringJoiner joiner = new StringJoiner(" ");
        String brand = player.getBrand();

        if (BRAND_MAP.containsKey(brand)) {
            joiner.add(BRAND_MAP.get(brand));
        }

        if (brand.contains("lunarclient:aV4exCC")) {
            joiner.add("LunarClient");
        }

        // Some Chinese launchers report the literal brand "原版" (vanilla) instead of "vanilla";
        // Meteor users behind them are indistinguishable, so only flag when the option is enabled.
        // This used to alert("Meteor?") in the disabled branch, which produced an alert for every
        // such player while the check was configured off.
        if (shouldCheckMeteor && "原版".equals(brand)) {
            joiner.add("Meteor");
        }

        if (joiner.length() > 0 && reportViolation("Type= " + joiner)) {
            event.setCancelled(true);
            kickPlayer();
        }
    }

    @Override
    public void reload() {
        super.reload();
        shouldCheckMeteor = getConfig().getBooleanElse(getConfigName() + ".check-for-meteor", false);
    }
}
