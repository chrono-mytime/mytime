package com.mytime.menu;

import com.mytime.ModMenus;
import com.mytime.item.DistributionCardItem;
import com.mytime.util.DistributionCardData;
import com.mytime.util.DistributionMode;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Menu for choosing the distribution mode stored on a held distribution card. */
public class DistributionCardMenu extends AbstractContainerMenu {
    private final Inventory playerInventory;
    private final InteractionHand hand;
    private final SimpleContainerData data = new SimpleContainerData(1);

    public DistributionCardMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, buffer.readEnum(InteractionHand.class));
    }

    public DistributionCardMenu(int containerId, Inventory playerInventory, InteractionHand hand) {
        super(ModMenus.DISTRIBUTION_CARD.get(), containerId);
        this.playerInventory = playerInventory;
        this.hand = hand;
        this.addDataSlots(this.data);
        this.data.set(0, currentModeId());
    }

    private int currentModeId() {
        return DistributionCardData.getMode(getCard(playerInventory.player)).id();
    }

    public ItemStack getCard(Player player) {
        ItemStack stack = player.getItemInHand(hand);
        return stack.getItem() instanceof DistributionCardItem ? stack : ItemStack.EMPTY;
    }

    public DistributionMode getMode() {
        return DistributionMode.byId(data.get(0));
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId < 0 || buttonId >= DistributionMode.values().length) {
            return false;
        }
        ItemStack card = getCard(player);
        if (card.isEmpty()) {
            return false;
        }
        DistributionCardData.setMode(card, DistributionMode.byId(buttonId));
        data.set(0, buttonId);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.getInventory().setChanged();
        }
        this.broadcastChanges();
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return !getCard(player).isEmpty();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
