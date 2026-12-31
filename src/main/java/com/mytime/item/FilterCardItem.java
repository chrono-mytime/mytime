package com.mytime.item;

import com.mytime.menu.FilterCardMenu;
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

/** Filter card: right-click to open its 5x8 marking grid; supports item and tag marks. */
public final class FilterCardItem extends Item {
    public FilterCardItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            MenuProvider provider = new MenuProvider() {
                @Override
                public Component getDisplayName() {
                    return Component.translatable("container.mytime.filter_card");
                }

                @Override
                public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player p) {
                    return new FilterCardMenu(containerId, inventory, hand);
                }
            };
            serverPlayer.openMenu(provider, buffer -> buffer.writeEnum(hand));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.mytime.filter_card").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.mytime.filter_card_capacity",
                com.mytime.util.FilterCardData.markCount(stack), com.mytime.util.FilterCardData.CAPACITY)
                .withStyle(ChatFormatting.DARK_GRAY));
        List<String> tags = com.mytime.util.FilterCardData.getTags(stack);
        if (!tags.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.mytime.filter_card_tags", String.join(", ", tags))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
