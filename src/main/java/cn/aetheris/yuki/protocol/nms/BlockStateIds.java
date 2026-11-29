package cn.aetheris.yuki.protocol.nms;

import org.bukkit.block.Block;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 与版本无关的“方块 → 全局方块状态 id”换算。
 *
 * <p>1.13+ 需要 {@code Block#getBlockData()} / {@code BlockData#getAsString(boolean)}
 * 这些 Bukkit 类型；直接 import 会让插件在 1.8-1.12 上加载失败
 * （{@code NoClassDefFoundError: org/bukkit/block/data/BlockData}），
 * 因此这里全部走反射，并把缓存键换成 {@code String}，避免出现 BlockData 类型签名。</p>
 *
 * <p>1.12 及以下使用 {@code (type.getId() << 4) | (data & 0xF)}，与 1.8 协议一致。</p>
 */
public final class BlockStateIds {

    private static final Map<String, Integer> ID_CACHE = new ConcurrentHashMap<>();

    private static final Map<Class<?>, Method> BLOCK_DATA_METHOD = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> AS_STRING_METHOD = new ConcurrentHashMap<>();

    /** {@code Block#getBlockData()} 是否存在；一旦确认为 false 就不再重复探测。 */
    private static volatile Boolean blockDataAvailable;

    private BlockStateIds() {
    }

    /**
     * 计算方块在指定客户端协议下的全局状态 id。
     *
     * @param block        目标方块
     * @param clientVersion 客户端版本（{@code ServerVersion#toClientVersion()}）
     */
    public static int idFor(Block block, com.github.retrooper.packetevents.protocol.player.ClientVersion clientVersion) {
        String blockDataString = blockDataString(block);
        if (blockDataString != null) {
            Integer cached = ID_CACHE.get(blockDataString);
            if (cached != null) {
                return cached;
            }
            try {
                int id = com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState
                        .getByString(clientVersion, blockDataString)
                        .getGlobalId();
                ID_CACHE.put(blockDataString, id);
                return id;
            } catch (Throwable ignored) {
                // 未知的方块状态字符串（例如服务端与 PE 的映射表不同步），回退到旧算法
            }
        }
        return legacyId(block);
    }

    /** 1.8-1.12 的经典编码：方块 id 左移 4 位，低 4 位是 metadata。 */
    @SuppressWarnings("deprecation")
    public static int legacyId(Block block) {
        return (block.getType().getId() << 4) | (block.getData() & 0xF);
    }

    /**
     * 返回 {@code BlockData#getAsString(false)} 的结果；1.12 及以下返回 {@code null}。
     */
    private static String blockDataString(Block block) {
        if (Boolean.FALSE.equals(blockDataAvailable)) {
            return null;
        }
        try {
            Method getBlockData = BLOCK_DATA_METHOD.computeIfAbsent(block.getClass(), type -> {
                try {
                    return type.getMethod("getBlockData");
                } catch (Throwable ignored) {
                    return null;
                }
            });
            if (getBlockData == null) {
                blockDataAvailable = Boolean.FALSE;
                return null;
            }
            Object blockData = getBlockData.invoke(block);
            blockDataAvailable = Boolean.TRUE;
            if (blockData == null) {
                return null;
            }
            Method asString = AS_STRING_METHOD.computeIfAbsent(blockData.getClass(), type -> {
                try {
                    return type.getMethod("getAsString", boolean.class);
                } catch (Throwable ignored) {
                    return null;
                }
            });
            if (asString == null) {
                return null;
            }
            Object value = asString.invoke(blockData, false);
            return value instanceof String ? (String) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
