package cn.aeth520.yuki.core.plugin.hooks;

import org.bukkit.Bukkit;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.impl.misc.visual.manager.MetaDataManager;
import cn.aeth520.yuki.functionality.AbstractHook;
import cn.aeth520.yuki.block.place.BlockPlaceResult;
import cn.aeth520.yuki.block.collision.CollisionData;
import cn.aeth520.yuki.block.collision.HitboxData;
import cn.aeth520.yuki.block.collision.RaycastData;
import cn.aeth520.yuki.block.collision.datatypes.OffsetCollisionBox;
import cn.aeth520.yuki.util.inventory.menu.MenuType;
import cn.aeth520.yuki.math.LegacyFastMath;
import cn.aeth520.yuki.math.OptifineFastMath;
import cn.aeth520.yuki.math.VanillaMath;
import cn.aeth520.yuki.protocol.nms.NMSUtils;
import cn.aeth520.yuki.protocol.nms.PaperUtils;

public final class RegistryHook extends AbstractHook {
    @Override
    public void hook() {
        CollisionData.register();
        HitboxData.register();
        OffsetCollisionBox.register();
        RaycastData.register();
        BlockPlaceResult.register();
        MetaDataManager.register();
        LegacyFastMath.register();
        OptifineFastMath.register();
        VanillaMath.register();
        PaperUtils.register();
        MenuType.register();
        Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), NMSUtils::register, 10L);
        super.enabled = true;
    }

    @Override
    public void unhook() {
        super.enabled = false;

    }
}
