package cn.aetheris.yuki.check.impl.movement.noslow;

import cn.aetheris.yuki.PluginLoader;
import cn.aetheris.yuki.api.enums.CheckType;
import cn.aetheris.yuki.check.Check;
import cn.aetheris.yuki.check.CheckData;
import cn.aetheris.yuki.check.type.PostPredictionCheck;
import cn.aetheris.yuki.check.util.exempts.types.ExemptType;
import cn.aetheris.yuki.player.PlayerData;
import cn.aetheris.yuki.util.update.PredictionComplete;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;

@CheckData(name = "NoSlowD (Blocking)", type = CheckType.NOSLOW, configName = "NoSlowD", setback = 8, description = "Invalid Blocking", experimental = true)
public final class NoSlowD extends Check implements PostPredictionCheck {

    public boolean didSlotChangeLastTick;
    private boolean flaggedLastTick = false;
    private long lastFlag;

    public NoSlowD(PlayerData player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(final PredictionComplete predictionComplete) {
        if (!predictionComplete.isChecked()) return;

        if (!player.packetStateData.isSlowedByUsingItem()) {
            flaggedLastTick = false;
            return;
        }

        // 吃完食物时客户端不发送 RELEASE_USE_ITEM, slowedByUsingItem 靠元数据(transaction 延迟)清除,
        // 而 sprint 在吃完的同 tick 自动恢复 → 竞态窗口内 sprint+use 同真必误判。
        // 本检查基于 sprint 状态(Blocking), 食物减速由速度分析类检查覆盖, 这里豁免食物。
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
                    if (flagAndAlertWithSetback("")) {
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
            rewardBufferAndVL();
            flaggedLastTick = false;
        }
    }
}