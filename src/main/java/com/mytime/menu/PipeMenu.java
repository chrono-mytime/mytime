package com.mytime.menu;

import com.mytime.ModMenus;
import com.mytime.block.PipeBlockEntity;
import com.mytime.item.DistributionCardItem;
import com.mytime.item.FilterCardItem;
import com.mytime.item.UpgradeItem;
import com.mytime.item.UpgradeType;
import com.mytime.util.GuiData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

public class PipeMenu extends AbstractContainerMenu {
    public static final int BUTTON_OPEN_DISTRIBUTION_CARD = 100;
    public static final int PLAYER_INV_START = PipeBlockEntity.SLOT_COUNT;
    public static final int PLAYER_INV_END = PLAYER_INV_START + 36;
    public static final int UPGRADE_SLOT_X = 20;
    public static final int UPGRADE_SLOT_Y = 44;
    public static final int FILTER_SLOT_X = 98;
    public static final int FILTER_SLOT_Y = 44;
    public static final int DISTRIBUTION_SLOT_X = 118;
    public static final int DISTRIBUTION_SLOT_Y = 44;
    public static final int PLAYER_INV_X = 59;
    public static final int PLAYER_INV_Y = 128;

    @Nullable
    private final PipeBlockEntity blockEntity;
    private final BlockPos pos;
    private final ContainerData data;

    public PipeMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, buffer.readBlockPos());
    }

    private PipeMenu(int containerId, Inventory playerInventory, BlockPos pos) {
        super(ModMenus.PIPE.get(), containerId);
        this.pos = pos;
        this.blockEntity = null;
        this.data = new SimpleContainerData(PipeBlockEntity.DATA_COUNT);
        this.addSlots(playerInventory, new ItemStackHandler(PipeBlockEntity.SLOT_COUNT));
        this.addDataSlots(this.data);
    }

    public PipeMenu(int containerId, Inventory playerInventory, PipeBlockEntity blockEntity) {
        super(ModMenus.PIPE.get(), containerId);
        this.pos = blockEntity.getBlockPos();
        this.blockEntity = blockEntity;
        this.data = blockEntity.getContainerData();
        this.addSlots(playerInventory, blockEntity.getInventory());
        this.addDataSlots(this.data);
    }

    private void addSlots(Inventory playerInventory, IItemHandler machine) {
        for (int i = 0; i < PipeBlockEntity.UPGRADE_SLOTS; i++) {
            this.addSlot(new SlotItemHandler(machine, i, UPGRADE_SLOT_X + i * 18, UPGRADE_SLOT_Y));
        }
        this.addSlot(new SlotItemHandler(machine, PipeBlockEntity.FILTER_SLOT, FILTER_SLOT_X, FILTER_SLOT_Y));
        this.addSlot(new SlotItemHandler(machine, PipeBlockEntity.DISTRIBUTION_SLOT, DISTRIBUTION_SLOT_X, DISTRIBUTION_SLOT_Y));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, PLAYER_INV_X + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, PLAYER_INV_X + col * 18, PLAYER_INV_Y + 58));
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId != BUTTON_OPEN_DISTRIBUTION_CARD) {
            return super.clickMenuButton(player, buttonId);
        }
        if (!(player instanceof ServerPlayer serverPlayer) || !stillValid(player)) {
            return false;
        }
        PipeBlockEntity pipe = resolvePipe(player);
        if (pipe == null) {
            return false;
        }
        ItemStack card = pipe.getInventory().getStackInSlot(PipeBlockEntity.DISTRIBUTION_SLOT);
        if (!(card.getItem() instanceof DistributionCardItem)) {
            return false;
        }
        BlockPos pipePos = pipe.getBlockPos();
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.translatable("container.mytime.distribution_card");
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player p) {
                return new DistributionCardMenu(containerId, inventory, pipePos);
            }
        };
        serverPlayer.openMenu(provider, buffer -> {
            buffer.writeBoolean(true);
            buffer.writeBlockPos(pipePos);
        });
        return true;
    }

    @Nullable
    private PipeBlockEntity resolvePipe(Player player) {
        if (blockEntity != null) {
            return blockEntity;
        }
        return player.level().getBlockEntity(pos) instanceof PipeBlockEntity pipe ? pipe : null;
    }

    @Override
    public boolean stillValid(Player player) {
        if (blockEntity != null) {
            return blockEntity.stillValid(player);
        }
        return player.level().getBlockEntity(pos) instanceof PipeBlockEntity pipe && pipe.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < PipeBlockEntity.SLOT_COUNT) {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof UpgradeItem upgrade && upgrade.getUpgradeType() == UpgradeType.SPEED) {
            if (!this.moveItemStackTo(stack, 0, PipeBlockEntity.UPGRADE_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof FilterCardItem) {
            if (!this.moveItemStackTo(stack, PipeBlockEntity.FILTER_SLOT, PipeBlockEntity.FILTER_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof DistributionCardItem) {
            if (!this.moveItemStackTo(stack, PipeBlockEntity.DISTRIBUTION_SLOT, PipeBlockEntity.DISTRIBUTION_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return original;
    }

    public int getTier() {
        return data.get(PipeBlockEntity.DATA_TIER);
    }

    public int getSpeedUpgrades() {
        return data.get(PipeBlockEntity.DATA_SPEED_UPGRADES);
    }

    public int getSideModeMask() {
        return data.get(PipeBlockEntity.DATA_SIDE_MODES);
    }

    public boolean isFilterActive() {
        return data.get(PipeBlockEntity.DATA_FILTER_ACTIVE) != 0;
    }

    /** Distribution mode ordinal, or -1 when no distribution card is installed in this duct. */
    public int getDistributionMode() {
        return data.get(PipeBlockEntity.DATA_DISTRIBUTION_MODE);
    }

    public int getSideMode(Direction dir) {
        return (getSideModeMask() >> (dir.ordinal() * 2)) & 3;
    }
}
