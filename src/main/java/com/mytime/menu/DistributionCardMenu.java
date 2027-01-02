package com.mytime.menu;

import com.mytime.ModMenus;
import com.mytime.block.PipeBlockEntity;
import com.mytime.item.DistributionCardItem;
import com.mytime.util.DistributionCardData;
import com.mytime.util.DistributionMode;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Menu for choosing the distribution mode stored on a distribution card.
 * The card can be held in a player's hand or installed in a duct's distribution slot.
 */
public class DistributionCardMenu extends AbstractContainerMenu {
    @Nullable
    private final InteractionHand hand;
    @Nullable
    private final BlockPos pipePos;
    private final Inventory playerInventory;
    private final SimpleContainerData data = new SimpleContainerData(1);

    /** Network constructor: {@code fromPipe} picks between hand and duct-slot sources. */
    public DistributionCardMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, readSource(buffer));
    }

    private DistributionCardMenu(int containerId, Inventory playerInventory, Source source) {
        this(containerId, playerInventory, source.hand, source.pipePos);
    }

    private record Source(@Nullable InteractionHand hand, @Nullable BlockPos pipePos) {
    }

    private static Source readSource(RegistryFriendlyByteBuf buffer) {
        if (buffer.readBoolean()) {
            return new Source(null, buffer.readBlockPos());
        }
        return new Source(buffer.readEnum(InteractionHand.class), null);
    }

    public DistributionCardMenu(int containerId, Inventory playerInventory, InteractionHand hand) {
        this(containerId, playerInventory, hand, null);
    }

    public DistributionCardMenu(int containerId, Inventory playerInventory, BlockPos pipePos) {
        this(containerId, playerInventory, null, pipePos);
    }

    private DistributionCardMenu(int containerId, Inventory playerInventory,
                                 @Nullable InteractionHand hand, @Nullable BlockPos pipePos) {
        super(ModMenus.DISTRIBUTION_CARD.get(), containerId);
        this.playerInventory = playerInventory;
        this.hand = hand;
        this.pipePos = pipePos;
        this.addDataSlots(this.data);
        this.data.set(0, currentModeId());
    }

    private int currentModeId() {
        return DistributionCardData.getMode(getCard(playerInventory.player)).id();
    }

    public ItemStack getCard(Player player) {
        if (pipePos != null) {
            if (player.level().getBlockEntity(pipePos) instanceof PipeBlockEntity pipe) {
                ItemStack stack = pipe.getInventory().getStackInSlot(PipeBlockEntity.DISTRIBUTION_SLOT);
                return stack.getItem() instanceof DistributionCardItem ? stack : ItemStack.EMPTY;
            }
            return ItemStack.EMPTY;
        }
        if (hand == null) {
            return ItemStack.EMPTY;
        }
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
        if (pipePos != null) {
            if (player.level().getBlockEntity(pipePos) instanceof PipeBlockEntity pipe) {
                pipe.getInventory().setStackInSlot(PipeBlockEntity.DISTRIBUTION_SLOT, card);
            }
        } else if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.getInventory().setChanged();
        }
        data.set(0, buttonId);
        this.broadcastChanges();
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        if (pipePos != null) {
            if (player.level().isClientSide) {
                return true;
            }
            return player.level().getBlockEntity(pipePos) instanceof PipeBlockEntity pipe
                    && player.distanceToSqr(pipePos.getX() + 0.5D, pipePos.getY() + 0.5D, pipePos.getZ() + 0.5D) <= 64.0D
                    && !getCard(player).isEmpty();
        }
        return !getCard(player).isEmpty();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
