package cn.aeth520.yuki.check.impl.player.autototem;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.player.PlayerData;
import org.jetbrains.annotations.NotNull;

@CheckData(
        name = "AutoTotemA (Limit)",
        configName = "AutoTotemA",
        decay = 0.54,
        type = CheckType.AUTOTOTEM
)
public class AutoTotemA extends InventoryCheck {


    public AutoTotemA(@NotNull PlayerData player) {
        super(player);
    }
}
