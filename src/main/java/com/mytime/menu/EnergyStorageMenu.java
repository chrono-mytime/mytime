package com.mytime.menu;

import com.mytime.ModMenus;
import com.mytime.block.EnergyStorageBlockEntity;
import com.mytime.util.GuiData;
import com.mytime.util.SideConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

public class EnergyStorageMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = EnergyStorageBlockEntity.SLOT_COUNT;
    public static final int PLAYER_INV_START = MACHINE_SLOTS;
    public static final int PLAYER_INV_END = PLAYER_INV_START + 36;

    @Nullable
    private final EnergyStorageBlockEntity blockEntity;
    private final BlockPos pos;
    private final ContainerData data;

    /** Client-side constructor invoked through IMenuTypeExtension. */
    public EnergyStorageMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, buffer.readBlockPos());
    }

    private EnergyStorageMenu(int containerId, Inventory playerInventory, BlockPos pos) {
        super(ModMenus.ENERGY_STORAGE.get(), containerId);
        this.pos = pos;
        this.blockEntity = null;
        this.data = new SimpleContainerData(EnergyStorageBlockEntity.DATA_COUNT);
        this.addMachineAndPlayerSlots(playerInventory, new ItemStackHandler(EnergyStorageBlockEntity.SLOT_COUNT));
        this.addDataSlots(this.data);
    }

    /** Server-side constructor. */
    public EnergyStorageMenu(int containerId, Inventory playerInventory, EnergyStorageBlockEntity blockEntity) {
        super(ModMenus.ENERGY_STORAGE.get(), containerId);
        this.pos = blockEntity.getBlockPos();
        this.blockEntity = blockEntity;
        this.data = blockEntity.getContainerData();
        this.addMachineAndPlayerSlots(playerInventory, blockEntity.getInventory());
        this.addDataSlots(this.data);
    }

    private void addMachineAndPlayerSlots(Inventory playerInventory, IItemHandler machine) {
        // 0..5: six charging slots (2 columns x 3 rows)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 2; col++) {
                int slotIndex = row * 2 + col;
                this.addSlot(new ChargingSlot(machine, slotIndex, 32 + col * 18, 34 + row * 18));
            }
        }
        // 6..37: 32 stackable upgrade slots (capacity & speed), 2 rows x 16 columns
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 16; col++) {
                int machineSlot = EnergyStorageBlockEntity.UPGRADE_START + row * 16 + col;
                this.addSlot(new UpgradeSlot(machine, machineSlot, 6 + col * 18, 102 + row * 18));
            }
        }

        // Player inventory (3 x 9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 69 + col * 18, 146 + row * 18));
            }
        }
        // Hotbar (1 x 9)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 69 + col * 18, 204));
        }
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        boolean rejectedUpgrade = slotId >= EnergyStorageBlockEntity.UPGRADE_START && slotId < MACHINE_SLOTS
                && clickType == ClickType.PICKUP && !this.getCarried().isEmpty()
                && !EnergyStorageBlockEntity.isStorageUpgrade(this.getCarried());
        super.clicked(slotId, button, clickType, player);
        if (rejectedUpgrade && !player.level().isClientSide) {
            player.displayClientMessage(Component.translatable("message.mytime.upgrade_not_accepted"), true);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        if (blockEntity != null) {
            return blockEntity.stillValid(player);
        }
        return player.level().getBlockEntity(pos) instanceof EnergyStorageBlockEntity cell && cell.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < MACHINE_SLOTS) {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (EnergyStorageBlockEntity.isStorageUpgrade(stack)) {
            if (!this.moveItemStackTo(stack, EnergyStorageBlockEntity.UPGRADE_START, MACHINE_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        } else if (EnergyStorageBlockEntity.isChargeable(stack)) {
            if (!this.moveItemStackTo(stack, 0, EnergyStorageBlockEntity.CHARGE_SLOTS, false)) {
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

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (SideConfig.isSideButton(buttonId) && blockEntity != null) {
            return blockEntity.handleSideButton(buttonId);
        }
        return false;
    }

    // ---------------------------------------------------------------------
    // Synchronized data accessors
    // ---------------------------------------------------------------------

    public long getEnergy() {
        return GuiData.join(data.get(EnergyStorageBlockEntity.DATA_ENERGY_LOW), data.get(EnergyStorageBlockEntity.DATA_ENERGY_HIGH));
    }

    public long getCapacity() {
        return GuiData.join(data.get(EnergyStorageBlockEntity.DATA_CAPACITY_LOW), data.get(EnergyStorageBlockEntity.DATA_CAPACITY_HIGH));
    }

    public long getOwnEnergy() {
        return GuiData.join(data.get(EnergyStorageBlockEntity.DATA_OWN_ENERGY_LOW), data.get(EnergyStorageBlockEntity.DATA_OWN_ENERGY_HIGH));
    }

    public long getOwnCapacity() {
        return GuiData.join(data.get(EnergyStorageBlockEntity.DATA_OWN_CAPACITY_LOW), data.get(EnergyStorageBlockEntity.DATA_OWN_CAPACITY_HIGH));
    }

    public int getTransferLimit() {
        return data.get(EnergyStorageBlockEntity.DATA_TRANSFER_LIMIT);
    }

    public int getChargeRate() {
        return data.get(EnergyStorageBlockEntity.DATA_CHARGE_RATE);
    }

    public boolean isActive() {
        return data.get(EnergyStorageBlockEntity.DATA_ACTIVE) != 0;
    }

    public int getTier() {
        return Math.max(1, data.get(EnergyStorageBlockEntity.DATA_TIER));
    }

    public int getCapacityUpgrades() {
        return data.get(EnergyStorageBlockEntity.DATA_CAPACITY_UPGRADES);
    }

    public int getSpeedUpgrades() {
        return data.get(EnergyStorageBlockEntity.DATA_SPEED_UPGRADES);
    }

    public int getTotalUpgrades() {
        return data.get(EnergyStorageBlockEntity.DATA_TOTAL_UPGRADES);
    }

    public int getLinkedCount() {
        return Math.max(1, data.get(EnergyStorageBlockEntity.DATA_LINKED));
    }

    /** 0 = energy, 1 = items (fluid is not used by the storage). */
    public int getSideMask(int channel) {
        return switch (channel) {
            case SideConfig.CHANNEL_ENERGY -> data.get(EnergyStorageBlockEntity.DATA_SIDE_ENERGY);
            case SideConfig.CHANNEL_ITEM -> data.get(EnergyStorageBlockEntity.DATA_SIDE_ITEM);
            default -> 0;
        };
    }

    private static final class ChargingSlot extends SlotItemHandler {
        private ChargingSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return EnergyStorageBlockEntity.isChargeable(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return 1;
        }
    }

    private static final class UpgradeSlot extends SlotItemHandler {
        private UpgradeSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return EnergyStorageBlockEntity.isStorageUpgrade(stack);
        }
    }
}