package cn.aeth520.yuki.check.combat.clicker;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.graphing.GraphRenderer;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;

import java.util.ArrayList;
import java.util.List;

/**
 * Negative or zero click intervals produced by an impossible clock reading.
 */
@CheckData(
        name = "ClickerNegativeInterval",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerNegativeInterval",
        description = "Negative or zero click intervals produced by an impossible clock reading"
)
public final class ClickerNegativeInterval extends Check implements PacketCheck {
    final List<Double> cpsSamples;
    final boolean unSupportClient = player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9);
    double cps;
    int ticks;
    int vl;

    public ClickerNegativeInterval(PlayerSession player) {
        super(player);
        cpsSamples = new ArrayList<>();
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.ANIMATION) {
            if (!isExempt(ExemptType.INTERACT) && !unSupportClient) {
                cps++;
            } else {
                buffer = 0;
                cps = 0;
            }
        } else if (isFlying(event.getPacketType())) {
            if (++ticks == 20) {
                if (cps > 9) {
                    cpsSamples.add(cps);
                    if (cpsSamples.size() == 10) {
                        final GraphRenderer.GraphResult results = GraphRenderer.getGraph(cpsSamples);

                        int negatives = results.negatives();
                        double average = cpsSamples.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);

                        double deltaCps = Math.abs(average - cps);

                        if (negatives == 1 && deltaCps <= 1) {
                            if (++vl > 2) {
                                if (buffer++ > 3) {
                                    reportViolation("vl= " + vl
                                            + "\ndc= " + deltaCps
                                            + "\na=" + average
                                            + "\nc=" + cps);
                                }
                            } else {
                                vl = 0;
                                decayBufferOrViolations();
                                this.cpsSamples.clear();
                            }
                        }
                        this.ticks = 0;
                        this.cps = 0;
                    }
                }
            }
        }
    }
}
