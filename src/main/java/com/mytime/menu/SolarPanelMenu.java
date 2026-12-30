package com.mytime.menu;

import com.mytime.ModMenus;
import com.mytime.block.SolarPanelBlockEntity;
import com.mytime.item.UpgradeItem;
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

public class SolarPanelMenu extends AbstractContainerMenu {
    public static final int PLAYER_INV_START = SolarPanelBlockEntity.SLOT_COUNT;
    public static final int PLAYER_INV_END = PLAYER_INV_START + 36;

    @Nullable
    private final SolarPanelBlockEntity blockEntity;
    private final BlockPos pos;
    private final ContainerData data;

    public SolarPanelMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, buffer.readBlockPos());
    }

    private SolarPanelMenu(int containerId, Inventory playerInventory, BlockPos pos) {
        super(ModMenus.SOLAR_PANEL.get(), containerId);
        this.pos = pos;
        this.blockEntity = null;
        this.data = new SimpleContainerData(SolarPanelBlockEntity.DATA_COUNT);
        this.addMachineAndPlayerSlots(playerInventory, new ItemStackHandler(SolarPanelBlockEntity.SLOT_COUNT));
        this.addDataSlots(this.data);
    }

    public SolarPanelMenu(int containerId, Inventory playerInventory, SolarPanelBlockEntity blockEntity) {
        super(ModMenus.SOLAR_PANEL.get(), containerId);
        this.pos = blockEntity.getBlockPos();
        this.blockEntity = blockEntity;
        this.data = blockEntity.getContainerData();
        this.addMachineAndPlayerSlots(playerInventory, blockEntity.getInventory());
        this.addDataSlots(this.data);
    }

    private void addMachineAndPlayerSlots(Inventory playerInventory, IItemHandler machine) {
        // 0..31: 32 stackable upgrade slots (2 rows x 16 columns)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 16; col++) {
                int machineSlot = row * 16 + col;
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
        return player.level().getBlockEntity(pos) instanceof SolarPanelBlockEntity turbine && turbine.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < SolarPanelBlockEntity.SLOT_COUNT) {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof UpgradeItem) {
            if (!this.moveItemStackTo(stack, 0, SolarPanelBlockEntity.SLOT_COUNT, false)) {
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

    public long getEnergy() {
        return GuiData.join(data.get(SolarPanelBlockEntity.DATA_ENERGY_LOW), data.get(SolarPanelBlockEntity.DATA_ENERGY_HIGH));
    }

    public long getCapacity() {
        return GuiData.join(data.get(SolarPanelBlockEntity.DATA_CAPACITY_LOW), data.get(SolarPanelBlockEntity.DATA_CAPACITY_HIGH));
    }

    public int getGenerationRate() {
        return data.get(SolarPanelBlockEntity.DATA_RATE);
    }

    public int getSunPercent() {
        return data.get(SolarPanelBlockEntity.DATA_SUN_PERCENT);
    }

    public boolean isSkyOpen() {
        return data.get(SolarPanelBlockEntity.DATA_SKY_OK) != 0;
    }

    public boolean isDaytime() {
        return data.get(SolarPanelBlockEntity.DATA_IS_DAY) != 0;
    }

    public int getTier() {
        return Math.max(1, data.get(SolarPanelBlockEntity.DATA_TIER));
    }

    public int getCapacityUpgrades() {
        return data.get(SolarPanelBlockEntity.DATA_CAPACITY_UPGRADES);
    }

    public int getEfficiencyUpgrades() {
        return data.get(SolarPanelBlockEntity.DATA_EFFICIENCY_UPGRADES);
    }

    public int getSpeedUpgrades() {
        return data.get(SolarPanelBlockEntity.DATA_SPEED_UPGRADES);
    }

    public int getTotalUpgrades() {
        return data.get(SolarPanelBlockEntity.DATA_TOTAL_UPGRADES);
    }

    public int getSideMask(int channel) {
        return data.get(SolarPanelBlockEntity.DATA_SIDE_ENERGY);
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