package com.mytime.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public final class TierUpgradeItem extends Item {
    private final int targetTier;

    public TierUpgradeItem(int targetTier, Properties properties) {
        super(properties);
        this.targetTier = targetTier;
    }

    public int getTargetTier() {
        return targetTier;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.mytime.tier_upgrade", targetTier - 1, targetTier).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.mytime.tier_upgrade_usage").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}