package com.mytime.block;

import com.mytime.Config;
import com.mytime.ModBlockEntities;
import com.mytime.ModCapabilities;
import com.mytime.energy.ILongEnergyStorage;
import com.mytime.ModBlocks;
import com.mytime.item.UpgradeItem;
import com.mytime.item.UpgradeType;
import com.mytime.menu.WindTurbineMenu;
import com.mytime.util.GuiData;
import com.mytime.util.SafeMath;
import com.mytime.util.SkyCheck;
import com.mytime.util.SideConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Wind turbine block entity.
 *
 * <p>Output = tier base wind rate x wind factor x efficiency x speed. The wind factor
 * depends on the height of the turbine, the weather and whether the single block directly
 * above the turbine is free/sky-transparent (only one space above the head is required;
 * higher blocks/roofs are ignored). Blocked directly above = no wind at all.</p>
 */
public class WindTurbineBlockEntity extends SideConfigurableBlockEntity implements Dismantlable {
    public static final int UPGRADE_SLOTS = 32;
    public static final int SLOT_COUNT = UPGRADE_SLOTS;
    /** Maximum number of upgrade items that fit in one upgrade slot (32 slots x 32 = 1024 per machine). */
    public static final int UPGRADE_STACK_LIMIT = 32;
    /** Exponent cap for the 2^N speed multiplier (2^60 is huge but still finite in doubles). */
    public static final int MAX_SPEED_EXPONENT = 60;

    public static final int DATA_ENERGY_LOW = 0;
    public static final int DATA_ENERGY_HIGH = 1;
    public static final int DATA_CAPACITY_LOW = 2;
    public static final int DATA_CAPACITY_HIGH = 3;
    public static final int DATA_RATE = 4;
    public static final int DATA_WIND_PERCENT = 5;
    public static final int DATA_SKY_OK = 6;
    public static final int DATA_TIER = 7;
    public static final int DATA_CAPACITY_UPGRADES = 8;
    public static final int DATA_EFFICIENCY_UPGRADES = 9;
    public static final int DATA_SPEED_UPGRADES = 10;
    public static final int DATA_TOTAL_UPGRADES = 11;
    public static final int DATA_SIDE_ENERGY = 12;
    public static final int DATA_COUNT = 13;

    private long energy;
    private double fractionalEnergy;
    private boolean upgrading;
    private int outputCursor;
    private double windFactor;
    private boolean skyVisible;
    private int altitudeLayer;
    private boolean skyCacheValid;
    private boolean skyCacheValue;
    private int skyCheckCooldown;

    /** Cached upgrade counts, refreshed whenever the inventory changes (never scanned per tick). */
    private final int[] upgradeCountsCache = new int[UpgradeType.values().length];
    private int totalUpgradeCountCache;
    private double speedMultiplierCache = 1.0D;
    /** Client-only rotor animation state (not saved). */
    public float clientRotorAngle;
    public float clientRotorLastTime = Float.NaN;

    private final MachineItemHandler inventory = new MachineItemHandler();
    private final TurbineEnergyStorage energyStorage = new TurbineEnergyStorage();
    private final IEnergyStorage[] sidedEnergy = new IEnergyStorage[6];
    private final LongTurbineEnergyStorage longEnergyStorage = new LongTurbineEnergyStorage(null);
    private final ILongEnergyStorage[] sidedLongEnergy = new ILongEnergyStorage[6];

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return getData(index);
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public WindTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WIND_TURBINE.get(), pos, state);
        for (Direction dir : Direction.values()) {
            sidedEnergy[dir.ordinal()] = new TurbineEnergyStorage(dir);
            sidedLongEnergy[dir.ordinal()] = new LongTurbineEnergyStorage(dir);
        }
    }

    @Override
    public boolean supportsChannel(int channel) {
        return channel == SideConfig.CHANNEL_ENERGY;
    }

    @Override
    protected int defaultSideMask(int channel) {
        return channel == SideConfig.CHANNEL_ENERGY ? SideConfig.ALL_OUT_MASK : SideConfig.ALL_BOTH_MASK;
    }

    /** Called when an adjacent block changes; the next tick re-checks the sky column once. */
    public void invalidateSkyCache() {
        skyCacheValid = false;
    }

    // ---------------------------------------------------------------------
    // Tier, upgrades and stats
    // ---------------------------------------------------------------------

    public int getTier() {
        return getBlockState().getBlock() instanceof WindTurbineBlock turbine ? turbine.getTier() : 1;
    }

    public GeneratorTier getGeneratorTier() {
        return GeneratorTier.byTier(getTier());
    }

    public int upgradeCount(UpgradeType type) {
        return upgradeCountsCache[type.ordinal()];
    }

    /** Recomputes cached upgrade counts and the speed multiplier; called on inventory changes. */
    public void refreshUpgradeCache() {
        for (int i = 0; i < upgradeCountsCache.length; i++) {
            upgradeCountsCache[i] = 0;
        }
        int total = 0;
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                total += stack.getCount();
                if (stack.getItem() instanceof UpgradeItem upgrade) {
                    upgradeCountsCache[upgrade.getUpgradeType().ordinal()] += stack.getCount();
                }
            }
        }
        totalUpgradeCountCache = total;
        speedMultiplierCache = Math.pow(2.0D, Math.min(Math.min(Config.SPEED_EXPONENT_CAP.get(), MAX_SPEED_EXPONENT), total));
    }

    public int totalUpgrades() {
        return totalUpgradeCountCache;
    }

    public int countUpgradesExcept(int skippedSlot) {
        int count = 0;
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            if (slot == skippedSlot) {
                continue;
            }
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public long getCapacity() {
        long base = getGeneratorTier().baseCapacity();
        return base + (base / 4L) * upgradeCount(UpgradeType.CAPACITY);
    }

    public double getEfficiencyMultiplier() {
        return 1.0D + 0.25D * upgradeCount(UpgradeType.EFFICIENCY);
    }

    /** Same speed rule as every machine: each installed upgrade doubles speed. */
    public double getSpeedMultiplier() {
        return speedMultiplierCache;
    }

    public double getWindFactor() {
        return windFactor;
    }

    public boolean isSkyVisible() {
        return skyVisible;
    }

    public int getAltitudeLayer() {
        return altitudeLayer;
    }

    /** Height multiplier by Y level: 0.5 below 64, then +0.5 per 64-block band up to 2.5. */
    public static double altitudeFactor(int y) {
        if (y < 64) {
            return 0.5D;
        }
        if (y < 128) {
            return 1.0D;
        }
        if (y < 192) {
            return 1.5D;
        }
        if (y < 256) {
            return 2.0D;
        }
        return 2.5D;
    }

    /** Weather multiplier: clear 1.0, rain 1.25, thunder 1.5. */
    public static double weatherFactor(Level level, BlockPos pos) {
        if (level.isThundering() && level.isRainingAt(pos.above())) {
            return 1.5D;
        }
        if (level.isRainingAt(pos.above())) {
            return 1.25D;
        }
        return 1.0D;
    }

    /**
     * True when the single block immediately above the turbine is air/sky-transparent.
     * Blocks higher above (roofs, ceilings, etc.) are deliberately ignored.
     */
    public static boolean hasOpenSky(Level level, BlockPos pos) {
        return SkyCheck.isSkyTransparent(level.getBlockState(pos.above()));
    }

    /** Live wind factor: 0 when the sky is blocked, otherwise height multiplier x weather multiplier. */
    public static double computeWindFactor(Level level, BlockPos pos) {
        if (!hasOpenSky(level, pos)) {
            return 0.0D;
        }
        return altitudeFactor(pos.getY()) * weatherFactor(level, pos);
    }

    public double getGenerationRateExact() {
        double raw = getGeneratorTier().windBasePerTick() * Config.WIND_MULTIPLIER.get() * windFactor
                * getEfficiencyMultiplier() * getSpeedMultiplier();
        return SafeMath.capGenerationRate(raw, Config.MAX_GENERATED_FE_PER_TICK.get());
    }

    public int getGenerationRate() {
        return GuiData.clampInt(SafeMath.saturatingFloor(getGenerationRateExact()));
    }

    public long getEnergyStored() {
        return energy;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public IEnergyStorage getEnergyStorage() {
        return energyStorage;
    }

    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return side == null ? energyStorage : sidedEnergy[side.ordinal()];
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    private int getData(int index) {
        return switch (index) {
            case DATA_ENERGY_LOW -> GuiData.low(energy);
            case DATA_ENERGY_HIGH -> GuiData.high(energy);
            case DATA_CAPACITY_LOW -> GuiData.low(getCapacity());
            case DATA_CAPACITY_HIGH -> GuiData.high(getCapacity());
            case DATA_RATE -> getGenerationRate();
            case DATA_WIND_PERCENT -> (int) Math.round(windFactor * 100.0D);
            case DATA_SKY_OK -> skyVisible ? 1 : 0;
            case DATA_TIER -> getTier();
            case DATA_CAPACITY_UPGRADES -> upgradeCount(UpgradeType.CAPACITY);
            case DATA_EFFICIENCY_UPGRADES -> upgradeCount(UpgradeType.EFFICIENCY);
            case DATA_SPEED_UPGRADES -> upgradeCount(UpgradeType.SPEED);
            case DATA_TOTAL_UPGRADES -> totalUpgrades();
            case DATA_SIDE_ENERGY -> getSideMask(SideConfig.CHANNEL_ENERGY);
            default -> 0;
        };
    }

    private void clampEnergyToCapacity() {
        long capacity = getCapacity();
        if (energy > capacity) {
            energy = capacity;
        }
        if (energy < 0) {
            energy = 0;
        }
    }

    // ---------------------------------------------------------------------
    // Server tick
    // ---------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, WindTurbineBlockEntity turbine) {
        boolean changed = false;

        if (!turbine.skyCacheValid || turbine.skyCheckCooldown <= 0) {
            turbine.skyCacheValue = hasOpenSky(level, pos);
            turbine.skyCacheValid = true;
            turbine.skyCheckCooldown = Math.max(1, Config.SKY_CHECK_INTERVAL_TICKS.get());
        } else {
            turbine.skyCheckCooldown--;
        }
        turbine.skyVisible = turbine.skyCacheValue;
        turbine.altitudeLayer = (int) Math.round(altitudeFactor(pos.getY()) * 100.0D);
        turbine.windFactor = turbine.skyVisible ? altitudeFactor(pos.getY()) * weatherFactor(level, pos) : 0.0D;

        if (turbine.energy > turbine.getCapacity()) {
            turbine.energy = turbine.getCapacity();
            changed = true;
        }

        long room = turbine.getCapacity() - turbine.energy;
        if (turbine.windFactor > 0.0D && room > 0) {
            double add = turbine.getGenerationRateExact() + turbine.fractionalEnergy;
            long whole = SafeMath.saturatingFloor(add);
            turbine.fractionalEnergy = Math.max(0.0D, add - whole);
            if (whole > room) {
                whole = room;
                turbine.fractionalEnergy = 0.0D;
            }
            if (whole > 0) {
                turbine.energy += whole;
                changed = true;
            }
        } else if (room <= 0) {
            turbine.fractionalEnergy = 0.0D;
        }

        if (turbine.pushEnergy(level, pos)) {
            changed = true;
        }

        boolean active = turbine.windFactor > 0.0D;
        if (state.getValue(WindTurbineBlock.LIT) != active) {
            level.setBlock(pos, state.setValue(WindTurbineBlock.LIT, active), Block.UPDATE_ALL);
        }

        if (changed) {
            turbine.setChanged();
        }
    }

    private boolean pushEnergy(Level level, BlockPos pos) {
        if (energy <= 0) {
            return false;
        }
        boolean moved = false;
        for (int i = 0; i < 6 && energy > 0; i++) {
            Direction dir = Direction.from3DDataValue((outputCursor + i) % 6);
            if (!canOutput(SideConfig.CHANNEL_ENERGY, dir)) {
                continue;
            }
            BlockPos targetPos = pos.relative(dir);
            BlockEntity neighbor = level.getBlockEntity(targetPos);
            if (neighbor instanceof GeneratorBlockEntity || neighbor instanceof WindTurbineBlockEntity || neighbor instanceof SolarPanelBlockEntity) {
                continue;
            }
            ILongEnergyStorage longTarget = level.getCapability(ModCapabilities.LONG_ENERGY, targetPos, dir.getOpposite());
            if (longTarget != null && longTarget.canReceive()) {
                long accepted = longTarget.receiveEnergy(energy, true);
                if (accepted <= 0) {
                    continue;
                }
                accepted = Math.min(accepted, energy);
                energy -= accepted;
                long sent = longTarget.receiveEnergy(accepted, false);
                if (sent < accepted) {
                    energy += accepted - sent;
                }
                if (sent > 0) {
                    moved = true;
                }
                continue;
            }
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, targetPos, dir.getOpposite());
            if (target == null || !target.canReceive()) {
                continue;
            }
            int offer = GuiData.clampInt(energy);
            int accepted = target.receiveEnergy(offer, true);
            if (accepted <= 0) {
                continue;
            }
            accepted = (int) Math.min(Math.min((long) accepted, (long) offer), energy);
            energy -= accepted;
            int sent = target.receiveEnergy(accepted, false);
            if (sent < accepted) {
                energy += accepted - sent;
            }
            if (sent > 0) {
                moved = true;
            }
        }
        outputCursor = (outputCursor + 1) % 6;
        return moved;
    }

    // ---------------------------------------------------------------------
    // Tier upgrade and drops
    // ---------------------------------------------------------------------

    public boolean upgradeToTier(int targetTier) {
        if (level == null || level.isClientSide) {
            return false;
        }
        int currentTier = getTier();
        if (targetTier != currentTier + 1 || targetTier > 5) {
            return false;
        }
        BlockState oldState = getBlockState();
        BlockState newState = ModBlocks.windTurbine(targetTier).get().defaultBlockState()
                .setValue(WindTurbineBlock.LIT, oldState.getValue(WindTurbineBlock.LIT));
        CompoundTag snapshot = saveWithoutMetadata(level.registryAccess());

        upgrading = true;
        boolean placed = level.setBlock(worldPosition, newState, Block.UPDATE_ALL);
        if (!placed) {
            upgrading = false;
            return false;
        }
        BlockEntity blockEntity = level.getBlockEntity(worldPosition);
        if (blockEntity instanceof WindTurbineBlockEntity upgraded) {
            if (upgraded != this) {
                upgraded.loadWithComponents(snapshot, level.registryAccess());
                upgraded.upgrading = false;
            } else {
                this.upgrading = false;
            }
            upgraded.setChanged();
            level.sendBlockUpdated(worldPosition, oldState, newState, Block.UPDATE_ALL);
            level.invalidateCapabilities(worldPosition);
            return true;
        }
        return false;
    }

    @Override
    public void recoverDismantleContents(ServerPlayer player) {
        if (level == null || level.isClientSide) {
            return;
        }
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack copy = stack.copy();
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
            if (!player.getInventory().add(copy)) {
                player.drop(copy, false);
            }
        }
    }

    @Override
    public void markDismantled() {
        // Suppress normal drops/redistribution: the block entity NBT goes into the picked-up item.
        this.upgrading = true;
    }

    public void dropContents() {
        if (upgrading || level == null || level.isClientSide) {
            return;
        }
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                Block.popResource(level, worldPosition, stack.copy());
                inventory.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
    }

    // ---------------------------------------------------------------------
    // Persistence
    // ---------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("Energy", energy);
        tag.putDouble("FractionalEnergy", fractionalEnergy);
        tag.put("Inventory", inventory.serializeNBT(registries));
        saveSideConfig(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy = tag.getLong("Energy");
        double loadedFraction = tag.getDouble("FractionalEnergy");
        fractionalEnergy = Double.isFinite(loadedFraction) ? Math.max(0.0D, Math.min(1.0D, loadedFraction)) : 0.0D;
        if (tag.contains("Inventory", Tag.TAG_COMPOUND)) {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        } else {
            inventory.deserializeNBT(registries, new CompoundTag());
        }
        sanitizeLoadedInventory();
        refreshUpgradeCache();
        loadSideConfig(tag);
        clampEnergyToCapacity();
    }

    /** Defensive validation for upgrade stacks from saves or forged BLOCK_ENTITY_DATA. */
    private void sanitizeLoadedInventory() {
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (!(stack.getItem() instanceof UpgradeItem)) {
                inventory.setStackInSlot(slot, ItemStack.EMPTY);
                continue;
            }
            if (stack.getCount() > UPGRADE_STACK_LIMIT) {
                inventory.setStackInSlot(slot, stack.copyWithCount(UPGRADE_STACK_LIMIT));
            }
        }
    }

    // ---------------------------------------------------------------------
    // Menu provider
    // ---------------------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.mytime.wind_turbine_tier" + getTier());
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new WindTurbineMenu(containerId, playerInventory, this);
    }

    public boolean stillValid(Player player) {
        if (level == null || level.getBlockEntity(worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 64.0;
    }

    // ---------------------------------------------------------------------
    // Capability implementations
    // ---------------------------------------------------------------------

    private long receiveInternal(long maxReceive, boolean simulate) {
        if (maxReceive <= 0) {
            return 0;
        }
        long accepted = Math.min(maxReceive, Math.max(0L, getCapacity() - energy));
        if (accepted <= 0) {
            return 0;
        }
        if (!simulate) {
            energy += accepted;
            setChanged();
        }
        return accepted;
    }

    private long extractInternal(long maxExtract, boolean simulate) {
        if (maxExtract <= 0 || energy <= 0) {
            return 0;
        }
        long drained = Math.min(maxExtract, energy);
        if (drained <= 0) {
            return 0;
        }
        if (!simulate) {
            energy -= drained;
            setChanged();
        }
        return drained;
    }

    public ILongEnergyStorage getLongEnergyStorage(@Nullable Direction side) {
        return side == null ? longEnergyStorage : sidedLongEnergy[side.ordinal()];
    }

    private final class LongTurbineEnergyStorage implements ILongEnergyStorage {
        @Nullable
        private final Direction side;

        private LongTurbineEnergyStorage(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public long getEnergyStored() {
            return energy;
        }

        @Override
        public long getMaxEnergyStored() {
            return getCapacity();
        }

        @Override
        public long receiveEnergy(long maxReceive, boolean simulate) {
            if (!canReceive()) {
                return 0;
            }
            return receiveInternal(maxReceive, simulate);
        }

        @Override
        public long extractEnergy(long maxExtract, boolean simulate) {
            if (!canExtract()) {
                return 0;
            }
            return extractInternal(maxExtract, simulate);
        }

        @Override
        public boolean canExtract() {
            return side == null || canOutput(SideConfig.CHANNEL_ENERGY, side);
        }

        @Override
        public boolean canReceive() {
            return side == null || canInput(SideConfig.CHANNEL_ENERGY, side);
        }
    }

    private final class TurbineEnergyStorage implements IEnergyStorage {
        @Nullable
        private final Direction side;

        private TurbineEnergyStorage() {
            this.side = null;
        }

        private TurbineEnergyStorage(Direction side) {
            this.side = side;
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            if (!canReceive()) {
                return 0;
            }
            return GuiData.clampInt(receiveInternal(maxReceive, simulate));
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            if (!canExtract()) {
                return 0;
            }
            return GuiData.clampInt(extractInternal(maxExtract, simulate));
        }

        @Override
        public int getEnergyStored() {
            return GuiData.clampInt(energy);
        }

        @Override
        public int getMaxEnergyStored() {
            return GuiData.clampInt(getCapacity());
        }

        @Override
        public boolean canExtract() {
            return side == null || canOutput(SideConfig.CHANNEL_ENERGY, side);
        }

        @Override
        public boolean canReceive() {
            return side == null || canInput(SideConfig.CHANNEL_ENERGY, side);
        }
    }

    private final class MachineItemHandler extends ItemStackHandler {
        private MachineItemHandler() {
            super(SLOT_COUNT);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof UpgradeItem;
        }

        @Override
        public int getSlotLimit(int slot) {
            return UPGRADE_STACK_LIMIT;
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            if (!stack.isEmpty() && stack.getCount() > getSlotLimit(slot)) {
                // GUI clicks (Slot#setByPlayer) bypass insertItem, so clamp to the per-slot stack limit here too.
                stack = stack.copyWithCount(getSlotLimit(slot));
            }
            super.setStackInSlot(slot, stack);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack)) {
                return stack;
            }
            return super.insertItem(slot, stack, simulate);
        }

        @Override
        protected void onContentsChanged(int slot) {
            refreshUpgradeCache();
            clampEnergyToCapacity();
            if (level != null && !level.isClientSide) {
                setChanged();
            }
        }
    }

    /** Exposed automation view kept for API compatibility; wind turbines have no automatable item slots. */
    public IItemHandler getItemHandler(@Nullable Direction side) {
        return new IItemHandler() {
            @Override
            public int getSlots() {
                return 0;
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return ItemStack.EMPTY;
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return stack;
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return ItemStack.EMPTY;
            }

            @Override
            public int getSlotLimit(int slot) {
                return 0;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return false;
            }
        };
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
