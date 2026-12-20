package cn.aeth520.yuki.block.place;

import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockPlace;

public interface BlockPlaceFactory {
    void applyBlockPlaceToWorld(PlayerSession player, BlockPlace place);
}
