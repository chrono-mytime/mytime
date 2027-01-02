package com.mytime.item;

import com.mytime.menu.DistributionCardMenu;
import com.mytime.util.DistributionCardData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Duct distribution card: install it in a duct's distribution slot, then hold it and
 * SHIFT + right-click air to choose Random / Nearest / Farthest / Round robin.
 */
public final class DistributionCardItem extends Item {
    public DistributionCardItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!player.isSecondaryUseActive()) {
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            MenuProvider provider = new MenuProvider() {
                @Override
                public Component getDisplayName() {
                    return Component.translatable("container.mytime.distribution_card");
                }

                @Override
                public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player p) {
                    return new DistributionCardMenu(containerId, inventory, hand);
                }
            };
            serverPlayer.openMenu(provider, buffer -> {
                buffer.writeBoolean(false);
                buffer.writeEnum(hand);
            });
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.mytime.distribution_mode",
                DistributionCardData.getMode(stack).displayName()).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.mytime.distribution_card").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
