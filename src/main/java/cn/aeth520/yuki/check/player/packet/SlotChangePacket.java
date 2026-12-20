package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import org.bukkit.Bukkit;

import java.util.ArrayDeque;

/**
 * Invalid slot change packet sent.
 */
@CheckData(
        name = "SlotChangePacket",
        type = CheckType.BADPACKETS,
        configName = "SlotChangePacket",
        description = "Invalid slot change packet sent",
        decay = 0.755,
        setback = 4
)
public final class SlotChangePacket extends Check implements PostPredictionCheck {
    private final ArrayDeque<String> flags = new ArrayDeque<>();
    private boolean setback;

    public SlotChangePacket(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.HELD_ITEM_CHANGE) {
            if (player.packetActions.isAttacking()
                    || player.packetActions.isRightClicking()
                    || player.packetActions.isOpeningInventory()
                    || player.packetActions.isReleasing()
                    || player.packetActions.isSprinting()
            ) {
                String verbose = "attacking= " + player.packetActions.isAttacking()
                        + "\nrightClicking= " + player.packetActions.isRightClicking()
                        + "\nopeningInventory= " + player.packetActions.isOpeningInventory()
                        + "\nreleasing= " + player.packetActions.isReleasing()
                        + "\nsprinting= " + player.packetActions.isSprinting();
                if (buffer++ > 5) {
                    if (player.canSkipTicksPreVia() && flags.add(verbose) && reportViolation(verbose)) {
                        if (player.packetActions.isRightClicking()) {
                            setback = true;
                            Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), () -> {
                                resetPlayerUseItem(player.bukkitPlayer);
                                player.mitigateDamage();
                            }, 5L);
                        }
                    }
                } else {
                    decayBufferOrViolations();
                }
            }
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!player.canSkipTicksPreVia()) {
            if (setback) {
                setback = false;
                applySetbackIfOverThreshold();
                resetPlayerUseItem(player.bukkitPlayer);
                player.mitigateDamage();
                shuffleAboveSetbackVL();
            }
            return;
        }

        if (player.isTickingReliablyFor(3)) {
            for (String verbose : flags) {
                if (reportViolation(verbose) && setback) {
                    setback = false;
                    applySetbackIfOverThreshold();
                }
            }
        }

        setback = false;
        flags.clear();
    }
}
