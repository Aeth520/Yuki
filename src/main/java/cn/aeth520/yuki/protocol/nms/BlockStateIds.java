package cn.aeth520.yuki.protocol.nms;

import org.bukkit.block.Block;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Version-independent "block to global block state id" conversion.
 *
 * <p>1.13+ requires the Bukkit types {@code Block#getBlockData()} / {@code BlockData#getAsString(boolean)};
 * importing them makes the plugin fail to load on 1.8-1.12
 * ({@code NoClassDefFoundError: org/bukkit/block/data/BlockData}),
 * so everything here goes through reflection and the cache keys are {@code String}, keeping any
 * BlockData type signature out of this class.</p>
 *
 * <p>1.12 and below use {@code (type.getId() << 4) | (data & 0xF)}, matching the 1.8 protocol.</p>
 */
public final class BlockStateIds {
    private static final Map<String, Integer> ID_CACHE = new ConcurrentHashMap<>();

    private static final Map<Class<?>, Method> BLOCK_DATA_METHOD = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> AS_STRING_METHOD = new ConcurrentHashMap<>();

    /** Whether {@code Block#getBlockData()} exists; a confirmed false stops further probing. */
    private static volatile Boolean blockDataAvailable;

    private BlockStateIds() {
    }

    /**
     * Computes the global state id of a block under the given client protocol.
     *
     * @param block         the target block
     * @param clientVersion client version ({@code ServerVersion#toClientVersion()})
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
                // Unknown block state string (server and PE mapping tables out of sync, for example): fall back to the legacy formula
            }
        }
        return legacyId(block);
    }

    /** Classic 1.8-1.12 encoding: block id shifted left by 4, low 4 bits hold the metadata. */
    @SuppressWarnings("deprecation")
    public static int legacyId(Block block) {
        return (block.getType().getId() << 4) | (block.getData() & 0xF);
    }

    /**
     * Returns the result of {@code BlockData#getAsString(false)}; returns {@code null} on 1.12 and below.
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
