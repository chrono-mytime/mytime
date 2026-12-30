package com.mytime.item;

import com.mytime.block.GeneratorTier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

public final class GeneratorBlockItem extends BlockItem {
    private final GeneratorTier tier;

    public GeneratorBlockItem(Block block, GeneratorTier tier, Properties properties) {
        super(block, properties);
        this.tier = tier;
    }

    public GeneratorTier getTier() {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.mytime.generator.rate", tier.generationPerTick(), tier.energyPerSecond())
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.mytime.generator.capacity", tier.baseCapacity())
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.mytime.generator.upgrades").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.mytime.generator.fuel").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}