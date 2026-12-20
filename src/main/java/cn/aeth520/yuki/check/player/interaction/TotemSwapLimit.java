package cn.aeth520.yuki.check.player.interaction;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.player.PlayerSession;

import org.jetbrains.annotations.NotNull;

@CheckData(
        name = "TotemSwapLimit",
        type = CheckType.AUTOTOTEM,
        configName = "TotemSwapLimit",
        description = "Totem swap beyond the inventory slot limit",
        decay = 0.54
)
public class TotemSwapLimit extends InventoryCheck {

    public TotemSwapLimit(@NotNull PlayerSession player) {
        super(player);
    }
}
