package cn.aeth520.yuki.block.place;

import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.update.BlockPlace;

public interface BlockPlaceFactory {
    void applyBlockPlaceToWorld(PlayerData player, BlockPlace place);
}
