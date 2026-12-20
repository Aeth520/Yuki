package cn.aeth520.yuki.check.player.interaction;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockBreakCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockBreak;

import com.github.retrooper.packetevents.protocol.world.states.type.StateType;
import com.github.retrooper.packetevents.util.Vector3i;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;

/**
 * Interaction packets sent faster than the client tick allows.
 */
@CheckData(
        name = "InteractRate",
        type = CheckType.INTERACT,
        configName = "InteractRate",
        description = "Interaction packets sent faster than the client tick allows",
        decay = 0.8,
        experimental = true
)
public final class InteractRate extends Check implements BlockBreakCheck {
    public InteractRate(PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockBreak(BlockBreak blockBreak) {
        if (blockBreak.isCancelled()) {
            return;
        }

        final Vector3i position = blockBreak.position;
        final double x = position.getX(), y = position.getY(), z = position.getZ();
        final StateType type = player.getClientWorld().getBlockType(x, y, z);

        if (type.getMaterialType().name().contains("BED") && !type.getMaterialType().name().equalsIgnoreCase("BEDROCK")) {
            if (player.getY() < y) return;

            final Player bukkitPlayer = player.getBukkitPlayer();
            if (bukkitPlayer == null) return;

            final Location blockLoc = new Location(bukkitPlayer.getWorld(), x, y, z);

            Bukkit.getScheduler().runTask(Yuki.getInstance(), () -> {
                BlockFace direction = getDirection(blockLoc);
                if (direction == null) return;

                List<Material> blocks = getAdjacentBlocks(blockLoc, direction);
                boolean invalid = false;
                if (blocks != null) {
                    invalid = checkBlocks(blocks);
                }
                if (invalid && reportViolation("(#1)\nd= " + direction + "\nb=" + blocks)) {
                    blockBreak.cancel();
                }
            });
        }
    }

    private BlockFace getDirection(Location blockLoc) {
        // Location.add mutates the receiver in place, so each probe must clone before
        // offsetting; otherwise the coordinates keep drifting for every later check
        if (blockLoc.clone().add(0.0, 0.0, 1.0).getBlock().getType().toString().contains("BED")) return BlockFace.SOUTH;
        if (blockLoc.clone().add(-1.0, 0.0, 0.0).getBlock().getType().toString().contains("BED")) return BlockFace.WEST;
        if (blockLoc.clone().add(0.0, 0.0, -1.0).getBlock().getType().toString().contains("BED")) return BlockFace.NORTH;
        if (blockLoc.clone().add(1.0, 0.0, 0.0).getBlock().getType().toString().contains("BED")) return BlockFace.EAST;

        return null;
    }

    private List<Material> getAdjacentBlocks(Location blockLoc, BlockFace direction) {
        return switch (direction) {
            case SOUTH -> Arrays.asList(
                    blockLoc.clone().add(0.0, -1.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, -1.0, 1.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 0.0, -1.0).getBlock().getType(),
                    blockLoc.clone().add(-1.0, 0.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(1.0, 0.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(-1.0, 0.0, 1.0).getBlock().getType(),
                    blockLoc.clone().add(1.0, 0.0, 1.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 0.0, 2.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 1.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 1.0, 1.0).getBlock().getType()
            );
            case NORTH -> Arrays.asList(
                    blockLoc.clone().add(0.0, -1.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, -1.0, -1.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 0.0, 1.0).getBlock().getType(),
                    blockLoc.clone().add(-1.0, 0.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(1.0, 0.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(-1.0, 0.0, -1.0).getBlock().getType(),
                    blockLoc.clone().add(1.0, 0.0, -1.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 0.0, -2.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 1.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 1.0, -1.0).getBlock().getType()
            );
            case EAST -> Arrays.asList(
                    blockLoc.clone().add(0.0, -1.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(1.0, -1.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(-1.0, 0.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 0.0, 1.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 0.0, -1.0).getBlock().getType(),
                    blockLoc.clone().add(1.0, 0.0, 1.0).getBlock().getType(),
                    blockLoc.clone().add(1.0, 0.0, -1.0).getBlock().getType(),
                    blockLoc.clone().add(2.0, 0.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 1.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(1.0, 1.0, 0.0).getBlock().getType()
            );
            case WEST -> Arrays.asList(
                    blockLoc.clone().add(0.0, -1.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(-1.0, -1.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(1.0, 0.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 0.0, 1.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 0.0, -1.0).getBlock().getType(),
                    blockLoc.clone().add(-1.0, 0.0, 1.0).getBlock().getType(),
                    blockLoc.clone().add(-1.0, 0.0, -1.0).getBlock().getType(),
                    blockLoc.clone().add(-2.0, 0.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(0.0, 1.0, 0.0).getBlock().getType(),
                    blockLoc.clone().add(-1.0, 1.0, 0.0).getBlock().getType()
            );
            default -> null;
        };
    }

    private boolean checkBlocks(List<Material> blocks) {
        boolean allSolid = blocks.stream().allMatch(Material::isSolid);
        boolean allOccluding = blocks.stream().allMatch(Material::isOccluding);
        boolean allGlassOrPane = blocks.stream().allMatch(block -> block.name().contains("GLASS") || block.name().contains("PANE"));

        return !(allSolid && allOccluding || allGlassOrPane);
    }
}
