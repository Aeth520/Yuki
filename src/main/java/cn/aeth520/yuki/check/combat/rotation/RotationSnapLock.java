package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.vec.Vec2f;
import cn.aeth520.yuki.util.lists.EvictingList;
import cn.aeth520.yuki.util.trace.RayUtils;
import cn.aeth520.yuki.util.update.RotationUpdate;

import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;

import java.util.List;

/**
 * Rotation locked onto a target through a single large snap.
 */
@CheckData(
        name = "RotationSnapLock",
        type = CheckType.AIM,
        configName = "RotationSnapLock",
        description = "Rotation locked onto a target through a single large snap",
        decay = 0.95,
        experimental = true
)
public final class RotationSnapLock extends Check implements RotationCheck {
    private final List<Double> stack = new EvictingList<>(3);
    private boolean lastIsNoRotation = false;
    private double lastHash = 0;
    private float snapBuffer = 0;
    private int ticksToReset = 0;

    public RotationSnapLock(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        if (rotationUpdate.isCinematicLocked()) {
            stack.clear();
            snapBuffer = 0;
            return;
        }
        if (player.hasAttackedSince(800L)) {
            if (player.getTarget() != null && player.getTarget().getType() == EntityTypes.PLAYER) {
                if (rotationUpdate.getDelta().getY() == 0 && rotationUpdate.getDelta().getX() == 0) {
                    if (!lastIsNoRotation) stack.add(0.0);
                    check();
                    lastIsNoRotation = true;
                } else {
                    Vec2f delta = rotationUpdate.getDelta();
                    stack.add(RayUtils.scaleVal(delta.getX(), 2));
                    check();
                    lastIsNoRotation = false;
                }
            }
        }
    }

    private void check() {
        if (isExempt(ExemptType.RESPAWN, ExemptType.TELEPORT)) {
            stack.clear();
        }
        // Skip only near-360 wraps. The threshold must stay high: a lower bound would discard
        // the large delta frames a snap aim produces, which is exactly what this check looks for
        if (player.getRotateProcessor().getDeltaYaw() > 170 || player.getRotateProcessor().getDeltaPitch() > 170) {
            return;
        }
        if (stack.size() != 3) return;
        double hash = stack.get(0) + stack.get(1) + stack.get(2);
        if (hash == lastHash) return;
        double centre = stack.get(1);
        boolean hugeRotation = centre > 35;
        if (hugeRotation && centre != 360.0f) {
            double compare = 110;
            boolean invalid = (stack.get(0) < compare && stack.get(2) < compare)

                    || MathUtil.getMax(stack) > 70 && MathUtil.getMin(stack) < compare && MathUtil.getDistinct(stack) != 3;
            if (invalid) {
                float localVl = (centre > 160) ? 3 : (centre < 60) ? 1 : 2;
                snapBuffer += localVl;
                if (snapBuffer >= 8) {
                    if (alert(("(" + centre + "/" + RayUtils.scaleVal(stack.get(0) + stack.get(2), 2) + ")"))) {
                        player.mitigateDamage();
                    }
                }
            } else {
                decayBufferOrViolations();
            }
        } else {
            ticksToReset++;
            if (ticksToReset >= 2500) {
                ticksToReset = 0;
                snapBuffer = 0;
            }
        }
        lastHash = hash;
    }
}
