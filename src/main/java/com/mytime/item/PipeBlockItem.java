package com.mytime.item;

import com.mytime.block.PipeTier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Locale;

public final class PipeBlockItem extends BlockItem {
    private final PipeTier tier;

    public PipeBlockItem(Block block, PipeTier tier, Properties properties) {
        super(block, properties);
        this.tier = tier;
    }

    public PipeTier getTier() {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.mytime.pipe.channels").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.mytime.pipe.rates", format(tier.energyPerTick()), format(tier.itemsPerTick()),
                format(tier.fluidPerTick()), format(tier.chemicalPerTick())).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.mytime.pipe.usage").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    private static String format(long value) {
        if (value >= 1_000_000_000_000_000_000L) {
            return String.format(Locale.ROOT, "%.1fE", value / 1.0E18D);
        }
        if (value >= 1_000_000_000_000_000L) {
            return String.format(Locale.ROOT, "%.1fP", value / 1.0E15D);
        }
        if (value >= 1_000_000_000_000L) {
            return String.format(Locale.ROOT, "%.1fT", value / 1.0E12D);
        }
        if (value >= 1_000_000_000L) {
            return String.format(Locale.ROOT, "%.1fG", value / 1.0E9D);
        }
        if (value >= 1_000_000L) {
            return String.format(Locale.ROOT, "%.1fM", value / 1.0E6D);
        }
        if (value >= 1_000L) {
            return String.format(Locale.ROOT, "%.1fK", value / 1.0E3D);
        }
        return Long.toString(value);
    }
}
