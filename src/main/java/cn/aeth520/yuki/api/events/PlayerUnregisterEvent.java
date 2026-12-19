package cn.aeth520.yuki.api.events;

import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.api.PlayerAPI;

import lombok.Getter;

/**
 * Fired when a player is unregistered from the anticheat system.
 */
@Getter
public class PlayerUnregisterEvent extends YukiCancellableEvent {
    private final PlayerAPI player;

    public PlayerUnregisterEvent(PlayerAPI player) {
        this.player = player;
    }

    @Override
    public AbstractCheck getCheck() {
        return null;
    }
}
