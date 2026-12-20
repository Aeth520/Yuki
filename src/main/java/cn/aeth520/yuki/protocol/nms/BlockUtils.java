package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.core.plugin.init.HookInit;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.netty.channel.ChannelHelper;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

public class BlockUtils {

    public static void refreshBlocksAroundPlayer(PlayerSession data, Location location) {
        Bukkit.getScheduler().runTask(Yuki.getInstance(), () -> {
            Location loc = location.clone();
            World world = loc.getWorld();
            if (world == null) return;

            int radius = 3;
            int px = loc.getBlockX();
            int py = loc.getBlockY();
            int pz = loc.getBlockZ();
            int maxY = world.getMaxHeight() - 1;

            boolean isNewVersion = Yuki.getInstance().getPacketEventsManager()
                    .getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_13);
            com.github.retrooper.packetevents.protocol.player.ClientVersion clientVersion =
                    Yuki.getInstance().getPacketEventsManager().getServerVersion().toClientVersion();

            int minChunkX = (px - radius) >> 4;
            int maxChunkX = (px + radius) >> 4;
            int minChunkZ = (pz - radius) >> 4;
            int maxChunkZ = (pz + radius) >> 4;

            for (int cx = minChunkX; cx <= maxChunkX; cx++) {
                for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                    if (!world.isChunkLoaded(cx, cz)) {
                        world.loadChunk(cx, cz);
                    }
                }
            }
            for (int x = px - radius; x <= px + radius; x++) {
                for (int z = pz - radius; z <= pz + radius; z++) {
                    if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;

                    for (int y = Math.max(0, py - radius); y <= Math.min(maxY, py + radius); y++) {
                        Block block = world.getBlockAt(x, y, z);
                        Vector3i position = new Vector3i(x, y, z);

                        try {
                            WrapperPlayServerBlockChange blockChange;

                            if (isNewVersion) {
                                blockChange = new WrapperPlayServerBlockChange(
                                        position,
                                        BlockStateIds.idFor(block, clientVersion)
                                );
                            } else {
                                int combined = (block.getType().getId() << 4) | (block.getData() & 0xF);
                                blockChange = new WrapperPlayServerBlockChange(position, combined);
                            }
                            ChannelHelper.runInEventLoop(data.user.getChannel(), () -> HookInit.getPacketEventsHook().sendPacket(data.getUser(), blockChange));
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
        });
    }

    public static void refreshBlocksAroundPlayer(PlayerSession data, Vector3i location, World world) {
        refreshBlocksAroundPlayer(data, new Location(world, location.x, location.y, location.z));
    }
}
