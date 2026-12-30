package com.mytime.item;

import com.mytime.block.EnergyStorageTier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public final class EnergyStorageBlockItem extends BlockItem {
    private final EnergyStorageTier tier;

    public EnergyStorageBlockItem(Block block, EnergyStorageTier tier, Properties properties) {
        super(block, properties);
        this.tier = tier;
    }

    public EnergyStorageTier getTier() {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        NumberFormat format = NumberFormat.getIntegerInstance(Locale.ROOT);
        tooltip.add(Component.translatable("tooltip.mytime.energy_storage.tier", tier.tier()).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.mytime.energy_storage.capacity", format.format(tier.baseCapacity()))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.mytime.energy_storage.transfer", format.format(tier.baseTransferLimit()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.mytime.energy_storage.slots", 6)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.mytime.energy_storage.charge_rate", format.format(tier.baseChargeRatePerSlot()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.mytime.energy_storage.sides").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.mytime.energy_storage.link").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.mytime.energy_storage.int_limit").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}