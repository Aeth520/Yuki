package cn.aeth520.yuki.core.plugin.hooks;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.block.collision.BlockShapes;
import cn.aeth520.yuki.block.collision.BlockHitboxes;
import cn.aeth520.yuki.block.collision.RaycastShapes;
import cn.aeth520.yuki.block.collision.shape.OffsetShape;
import cn.aeth520.yuki.block.place.BlockPlaceResult;
import cn.aeth520.yuki.check.misc.visual.MetaDataIndex;
import cn.aeth520.yuki.runtime.AbstractHook;
import cn.aeth520.yuki.math.LegacyFastMath;
import cn.aeth520.yuki.math.OptifineFastMath;
import cn.aeth520.yuki.math.VanillaMath;
import cn.aeth520.yuki.protocol.nms.NmsBridge;
import cn.aeth520.yuki.protocol.nms.PaperSupport;
import cn.aeth520.yuki.util.inventory.menu.MenuType;

import org.bukkit.Bukkit;

public final class RegistryHook extends AbstractHook {
    @Override
    public void hook() {
        BlockShapes.register();
        BlockHitboxes.register();
        OffsetShape.register();
        RaycastShapes.register();
        BlockPlaceResult.register();
        MetaDataIndex.register();
        LegacyFastMath.register();
        OptifineFastMath.register();
        VanillaMath.register();
        PaperSupport.register();
        MenuType.register();
        Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), NmsBridge::register, 10L);
        super.enabled = true;
    }

    @Override
    public void unhook() {
        super.enabled = false;

    }
}
