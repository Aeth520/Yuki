package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.core.tick.Tickable;
import cn.aeth520.yuki.core.tick.impl.BlockDataTick;
import cn.aeth520.yuki.core.tick.impl.DataTick;
import cn.aeth520.yuki.core.tick.impl.InventoryTick;
import cn.aeth520.yuki.core.tick.impl.ResetTick;

import java.util.LinkedHashMap;
import java.util.Map;
public final class TickManager {
    private final Map<Class<? extends Tickable>, Tickable> syncTick;
    private final Map<Class<? extends Tickable>, Tickable> asyncTick;
    public int currentTick;

    public TickManager() {
        syncTick = new LinkedHashMap<>();
        syncTick.put(ResetTick.class, new ResetTick());

        asyncTick = new LinkedHashMap<>();
        asyncTick.put(BlockDataTick.class, new BlockDataTick());
        asyncTick.put(DataTick.class, new DataTick());
        asyncTick.put(InventoryTick.class, new InventoryTick());
    }

    public void tickSync() {
        currentTick++;
        syncTick.values().forEach(Tickable::tick);
    }

    public void tickAsync() {
        asyncTick.values().forEach(Tickable::tick);
    }
}
