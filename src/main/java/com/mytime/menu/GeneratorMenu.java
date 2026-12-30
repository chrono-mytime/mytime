package com.mytime.menu;

import com.mytime.ModMenus;
import com.mytime.block.GeneratorBlockEntity;
import com.mytime.item.UpgradeItem;
import com.mytime.util.GeneratorFuels;
import com.mytime.util.GuiData;
import com.mytime.util.SideConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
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

public class GeneratorMenu extends AbstractContainerMenu {
    public static final int PLAYER_INV_START = GeneratorBlockEntity.SLOT_COUNT;
    public static final int PLAYER_INV_END = PLAYER_INV_START + 36;

    @Nullable
    private final GeneratorBlockEntity blockEntity;
    private final BlockPos pos;
    private final ContainerData data;

    /** Client-side constructor invoked through IMenuTypeExtension. */
    public GeneratorMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, buffer.readBlockPos());
    }

    private GeneratorMenu(int containerId, Inventory playerInventory, BlockPos pos) {
        super(ModMenus.GENERATOR.get(), containerId);
        this.pos = pos;
        this.blockEntity = null;
        this.data = new SimpleContainerData(GeneratorBlockEntity.DATA_COUNT);
        this.addMachineAndPlayerSlots(playerInventory, new ItemStackHandler(GeneratorBlockEntity.SLOT_COUNT));
        this.addDataSlots(this.data);
    }

    /** Server-side constructor. */
    public GeneratorMenu(int containerId, Inventory playerInventory, GeneratorBlockEntity blockEntity) {
        super(ModMenus.GENERATOR.get(), containerId);
        this.pos = blockEntity.getBlockPos();
        this.blockEntity = blockEntity;
        this.data = blockEntity.getContainerData();
        this.addMachineAndPlayerSlots(playerInventory, blockEntity.getInventory());
        this.addDataSlots(this.data);
    }

    private void addMachineAndPlayerSlots(Inventory playerInventory, IItemHandler machine) {
        // 0, 1: fuel slots
        this.addSlot(new FuelSlot(machine, GeneratorBlockEntity.SLOT_FUEL_0, 70, 29));
        this.addSlot(new FuelSlot(machine, GeneratorBlockEntity.SLOT_FUEL_1, 88, 29));
        // 2: residue / byproduct output
        this.addSlot(new ResidueSlot(machine, GeneratorBlockEntity.SLOT_RESIDUE, 128, 29));
        // 3..34: 32 upgrade slots (2 rows x 16 columns), stackable up to 32 upgrades in total
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 16; col++) {
                int machineSlot = GeneratorBlockEntity.UPGRADE_START + row * 16 + col;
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
    public boolean stillValid(Player player) {
        if (blockEntity != null) {
            return blockEntity.stillValid(player);
        }
        return player.level().getBlockEntity(pos) instanceof GeneratorBlockEntity generator && generator.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < GeneratorBlockEntity.SLOT_COUNT) {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof UpgradeItem) {
            if (!this.moveItemStackTo(stack, GeneratorBlockEntity.UPGRADE_START, GeneratorBlockEntity.SLOT_COUNT, false)) {
                return ItemStack.EMPTY;
            }
        } else if (GeneratorFuels.isFuel(stack)) {
            if (!this.moveItemStackTo(stack, GeneratorBlockEntity.SLOT_FUEL_0, GeneratorBlockEntity.SLOT_RESIDUE, false)) {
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
        if (buttonId == 0 && blockEntity != null) {
            blockEntity.toggleAutoIO();
            return true;
        }
        if (SideConfig.isSideButton(buttonId) && blockEntity != null) {
            return blockEntity.handleSideButton(buttonId);
        }
        return false;
    }

    // ---------------------------------------------------------------------
    // Synchronized data accessors
    // ---------------------------------------------------------------------

    public long getEnergy() {
        return GuiData.join(data.get(GeneratorBlockEntity.DATA_ENERGY_LOW), data.get(GeneratorBlockEntity.DATA_ENERGY_HIGH));
    }

    public long getCapacity() {
        return GuiData.join(data.get(GeneratorBlockEntity.DATA_CAPACITY_LOW), data.get(GeneratorBlockEntity.DATA_CAPACITY_HIGH));
    }

    public int getBurnTicksRemaining() {
        return data.get(GeneratorBlockEntity.DATA_BURN_REMAINING);
    }

    public int getBurnTicksTotal() {
        return data.get(GeneratorBlockEntity.DATA_BURN_TOTAL);
    }

    public int getGenerationRate() {
        return data.get(GeneratorBlockEntity.DATA_GENERATION_RATE);
    }

    public long getEnergyPerSecond() {
        return (long) getGenerationRate() * 20L;
    }

    public int getItemTransferLimit() {
        return data.get(GeneratorBlockEntity.DATA_ITEM_TRANSFER_LIMIT);
    }

    public int getFluidAmount() {
        return data.get(GeneratorBlockEntity.DATA_FLUID_AMOUNT);
    }

    public int getFluidCapacity() {
        return data.get(GeneratorBlockEntity.DATA_FLUID_CAPACITY);
    }

    public int getFluidId() {
        return data.get(GeneratorBlockEntity.DATA_FLUID_ID);
    }

    public int getFluidColor() {
        return data.get(GeneratorBlockEntity.DATA_FLUID_COLOR);
    }

    public boolean isAutoIO() {
        return data.get(GeneratorBlockEntity.DATA_AUTO_IO) != 0;
    }

    public int getTier() {
        return Math.max(1, data.get(GeneratorBlockEntity.DATA_TIER));
    }

    public int getCapacityUpgrades() {
        return data.get(GeneratorBlockEntity.DATA_CAPACITY_UPGRADES);
    }

    public int getEfficiencyUpgrades() {
        return data.get(GeneratorBlockEntity.DATA_EFFICIENCY_UPGRADES);
    }

    public int getIoUpgrades() {
        return data.get(GeneratorBlockEntity.DATA_IO_UPGRADES);
    }

    public int getSpeedUpgrades() {
        return data.get(GeneratorBlockEntity.DATA_SPEED_UPGRADES);
    }

    public int getTotalUpgrades() {
        return data.get(GeneratorBlockEntity.DATA_TOTAL_UPGRADES);
    }

    /** 0 = energy, 1 = items, 2 = fluid. */
    public int getSideMask(int channel) {
        return data.get(GeneratorBlockEntity.DATA_SIDE_ENERGY + channel);
    }

    // ---------------------------------------------------------------------
    // Slot rules
    // ---------------------------------------------------------------------

    private static final class FuelSlot extends SlotItemHandler {
        private FuelSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return GeneratorFuels.isFuel(stack);
        }
    }

    private static final class ResidueSlot extends SlotItemHandler {
        private ResidueSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    private static final class UpgradeSlot extends SlotItemHandler {
        private UpgradeSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.getItem() instanceof UpgradeItem;
        }
    }
}