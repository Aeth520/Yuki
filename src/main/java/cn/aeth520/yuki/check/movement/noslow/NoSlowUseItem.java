package cn.aeth520.yuki.check.movement.noslow;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;

/**
 * Invalid Blocking.
 */
@CheckData(
        name = "NoSlowUseItem",
        type = CheckType.NOSLOW,
        configName = "NoSlowUseItem",
        description = "Invalid Blocking",
        setback = 8,
        experimental = true
)
public final class NoSlowUseItem extends Check implements PostPredictionCheck {
    public boolean didSlotChangeLastTick;
    private boolean flaggedLastTick = false;
    private long lastFlag;

    public NoSlowUseItem(PlayerData player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!predictionComplete.isChecked()) return;

        if (!player.packetStateData.isSlowedByUsingItem()) {
            flaggedLastTick = false;
            return;
        }

        // A client sends no RELEASE_USE_ITEM when food is finished, so slowedByUsingItem is cleared
        // from metadata instead (delayed by a transaction), while sprinting resumes on the same tick
        // the food completes. In that race window sprint and use are both true and a flag would be a
        // false positive. This check keys on the sprint state (blocking) and food slowdown is covered
        // by the speed-analysis checks, so edible items are exempt here.
        final ItemStack useItem = player.getInventory().getItemInHand(player.packetStateData.eatingHand);
        if (useItem == null || useItem.getType().hasAttribute(ItemTypes.ItemAttribute.EDIBLE)
                || useItem.getType() == ItemTypes.POTION
                || useItem.getType() == ItemTypes.MILK_BUCKET
                || useItem.getType() == ItemTypes.HONEY_BOTTLE) {
            return;
        }

        if (isExempt(ExemptType.SWIMMING, ExemptType.VEHICLE_SWITCH, ExemptType.INVALID_GAMEMODE,
                ExemptType.TELEPORT, ExemptType.FLYING, ExemptType.ELYTRA_FLYING,
                ExemptType.JOIN, ExemptType.LAGGING, ExemptType.MOVE_LAGGING)) {
            return;
        }

        if ((player.isSprinting || player.lastSprinting) && player.isMoving()) {
            if (time() - lastFlag < 400L) {
                return;
            }
            if (flaggedLastTick) {
                if (buffer++ > 3) {
                    if (reportAndSetback("")) {
                        shuffleAboveSetbackVL();
                        resetPlayerUseItem(player.getBukkitPlayer());
                        buffer = 0.0;
                    }
                }
                if (PluginLoader.INSTANCE.getConfigManager().isMitigateNoSlowChangeSlot()) {
                    resetPlayerUseItem(player.getBukkitPlayer());
                }
            }
            lastFlag = time();
            flaggedLastTick = true;
        } else {
            decayBufferOrViolations();
            flaggedLastTick = false;
        }
    }
}
