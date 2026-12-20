package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;

public final class GetBoundingBox {
    public static CuboidShape getCollisionBoxForPlayer(PlayerSession player, double centerX, double centerY, double centerZ) {
        if (player.inVehicle()) {
            return getPacketEntityBoundingBox(player, centerX, centerY, centerZ, player.clientEntities.self.getRiding());
        }

        return getPlayerBoundingBox(player, centerX, centerY, centerZ);
    }

    public static CuboidShape getPacketEntityBoundingBox(PlayerSession player, double centerX, double minY, double centerZ, TrackedEntity entity) {
        float width = BoundingBoxSize.getWidth(player, entity);
        float height = BoundingBoxSize.getHeight(player, entity);
        return getBoundingBoxFromPosAndSize(entity, centerX, minY, centerZ, width, height);
    }

    public static CuboidShape getPlayerBoundingBox(PlayerSession player, double centerX, double minY, double centerZ) {
        float width = player.pose.width;
        float height = player.pose.height;
        return getBoundingBoxFromPosAndSize(player, centerX, minY, centerZ, width, height);
    }

    public static CuboidShape getBoundingBoxFromPosAndSize(PlayerSession player, double centerX, double minY, double centerZ, float width, float height) {
        return getBoundingBoxFromPosAndSize(player.clientEntities.self, centerX, minY, centerZ, width, height);
    }

    public static CuboidShape getBoundingBoxFromPosAndSize(TrackedEntity entity, double centerX, double minY, double centerZ, float width, float height) {
        final float scale = (float) entity.getAttributeValue(Attributes.SCALE);
        return getBoundingBoxFromPosAndSizeRaw(centerX, minY, centerZ, width * scale, height * scale);
    }

    public static CuboidShape getBoundingBoxFromPosAndSizeRaw(double centerX, double minY, double centerZ, float width, float height) {
        double minX = centerX - (width / 2f);
        double maxX = centerX + (width / 2f);
        double maxY = minY + height;
        double minZ = centerZ - (width / 2f);
        double maxZ = centerZ + (width / 2f);

        return new CuboidShape(minX, minY, minZ, maxX, maxY, maxZ, false);
    }

    public static double[] getEntityDimensions(PlayerSession player, TrackedEntity entity) {
        final float scale = (float) entity.getAttributeValue(Attributes.SCALE);
        final float width = BoundingBoxSize.getWidth(player, entity) * scale;
        final float height = BoundingBoxSize.getHeight(player, entity) * scale;
        return new double[]{width, height, width};
    }

    public static void expandBoundingBoxByEntityDimensions(CuboidShape box, PlayerSession player, TrackedEntity entity) {
        double[] dimensions = getEntityDimensions(player, entity);
        double halfWidth = dimensions[0] / 2.0;
        double height = dimensions[1];
        double halfDepth = dimensions[2] / 2.0;

        box.minX -= halfWidth;
        box.minY -= 0;
        box.minZ -= halfDepth;
        box.maxX += halfWidth;
        box.maxY += height;
        box.maxZ += halfDepth;
    }
}
