package cn.aeth520.yuki.api.events;

import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.api.PlayerAPI;
import cn.aeth520.yuki.api.enums.CheckType;

import lombok.Getter;

/**
 * Fired when a check flags a violation.
 * Inherits {@link Reaction} from {@link YukiCancellableEvent} for granular control.
 */
@Getter
public class FlagEvent extends YukiCancellableEvent {
    private final PlayerAPI player;
    private final AbstractCheck check;

    public FlagEvent(PlayerAPI player, AbstractCheck check) {
        this.player = player;
        this.check = check;
    }

    public double getViolations() {
        return check.getViolations();
    }

    public CheckType getCheckType() {
        return check.getCheckType();
    }

    public boolean isSetback() {
        return check.getViolations() > check.getSetbackThreshold();
    }
}
