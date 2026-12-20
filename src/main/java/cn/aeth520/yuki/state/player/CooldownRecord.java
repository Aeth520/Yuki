package cn.aeth520.yuki.state.player;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@AllArgsConstructor
@Getter
@Setter
public class CooldownRecord {
    int ticksRemaining;
    int transaction;

    public void tick() {
        ticksRemaining--;
    }
}
