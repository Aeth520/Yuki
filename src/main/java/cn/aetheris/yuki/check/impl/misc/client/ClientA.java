package cn.aetheris.yuki.check.impl.misc.client;

import cn.aetheris.yuki.api.enums.CheckType;
import cn.aetheris.yuki.check.Check;
import cn.aetheris.yuki.check.CheckData;
import cn.aetheris.yuki.check.type.PacketCheck;
import cn.aetheris.yuki.player.PlayerData;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;

import java.util.Map;
import java.util.StringJoiner;

@CheckData(name = "ClientA (Payload)", configName = "ClientA", type = CheckType.CLIENT, description = "Sent Invalid Payload While Player Joined")
public final class ClientA extends Check implements PacketCheck {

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

    public ClientA(PlayerData player) {
        super(player);
    }

    @Override

    public void onPacketReceive(PacketReceiveEvent event) {
        // 品牌通过 PLUGIN_MESSAGE(minecraft:brand) 传递, 加入时只发一次;
        // 不加过滤会在每个包上重复累积 joiner(内存无限增长)并刷 flag
        if (event.getPacketType() != PacketType.Play.Client.PLUGIN_MESSAGE) return;

        // 局部变量, 避免实例字段跨包累积
        final StringJoiner joiner = new StringJoiner(" ");
        String brand = player.getBrand();

        if (BRAND_MAP.containsKey(brand)) {
            joiner.add(BRAND_MAP.get(brand));
        }

        if ("geyser".equals(brand)) {
            joiner.add("SpoofedGeyser");
        } else if (brand.contains("lunarclient:aV4exCC")) {
            joiner.add("LunarClient");
        }

        if ("原版".equals(brand)) {
            if (shouldCheckMeteor) {
                joiner.add("Meteor");
            } else {
                alert("Meteor?");
            }
        }

        if (joiner.length() > 0 && flagAndAlert("Type= " + joiner)) {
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

