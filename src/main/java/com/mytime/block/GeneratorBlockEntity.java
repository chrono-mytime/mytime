package com.mytime.block;

import com.mytime.Config;
import com.mytime.ModBlockEntities;
import com.mytime.ModBlocks;
import com.mytime.ModCapabilities;
import com.mytime.energy.ILongEnergyStorage;
import com.mytime.item.UpgradeItem;
import com.mytime.item.UpgradeType;
import com.mytime.menu.GeneratorMenu;
import com.mytime.util.GeneratorFuels;
import com.mytime.util.GuiData;
import com.mytime.util.SafeMath;
import com.mytime.util.SideConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.tags.FluidTags;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Fuel generator block entity.
 *
 * <p>Upgrades stack up to 32 items per slot in the 32 upgrade slots (1024 max).
 * Speed rule: every installed upgrade (any type) doubles the machine's speed up to the
 * configured exponent cap; capacity adds +25% of the tier's base capacity per upgrade;
 * efficiency adds +25% total FE per fuel unit per upgrade; I/O adds +1 item (and
 * +1000 mB liquid) per auto-I/O cycle, clamped by the config limits.</p>
 */
public class GeneratorBlockEntity extends SideConfigurableBlockEntity implements Dismantlable {
    public static final int SLOT_FUEL_0 = 0;
    public static final int SLOT_FUEL_1 = 1;
    public static final int SLOT_RESIDUE = 2;
    public static final int UPGRADE_START = 3;
    public static final int UPGRADE_SLOTS = 32;
    public static final int SLOT_COUNT = UPGRADE_START + UPGRADE_SLOTS;
    /** Maximum number of upgrade items that fit in one upgrade slot (32 slots x 32 = 1024 per machine). */
    public static final int UPGRADE_STACK_LIMIT = 32;
    /** Exponent cap for the 2^N speed multiplier (2^60 is huge but still finite in doubles). */
    public static final int MAX_SPEED_EXPONENT = 60;
    public static final int AUTO_IO_INTERVAL = 8;
    public static final int FLUID_TANK_CAPACITY = 10_000;

    public static final int DATA_ENERGY_LOW = 0;
    public static final int DATA_ENERGY_HIGH = 1;
    public static final int DATA_CAPACITY_LOW = 2;
    public static final int DATA_CAPACITY_HIGH = 3;
    public static final int DATA_BURN_REMAINING = 4;
    public static final int DATA_BURN_TOTAL = 5;
    public static final int DATA_GENERATION_RATE = 6;
    public static final int DATA_AUTO_IO = 7;
    public static final int DATA_TIER = 8;
    public static final int DATA_CAPACITY_UPGRADES = 9;
    public static final int DATA_EFFICIENCY_UPGRADES = 10;
    public static final int DATA_IO_UPGRADES = 11;
    public static final int DATA_SPEED_UPGRADES = 12;
    public static final int DATA_TOTAL_UPGRADES = 13;
    public static final int DATA_ITEM_TRANSFER_LIMIT = 14;
    public static final int DATA_FLUID_AMOUNT = 15;
    public static final int DATA_FLUID_CAPACITY = 16;
    public static final int DATA_FLUID_ID = 17;
    public static final int DATA_FLUID_COLOR = 18;
    public static final int DATA_SIDE_ENERGY = 19;
    public static final int DATA_SIDE_ITEM = 20;
    public static final int DATA_SIDE_FLUID = 21;
    public static final int DATA_COUNT = 22;

    private long energy;
    /** Raw (un-upgraded) burn ticks left and total of the current fuel unit. */
    private double fuelTicksRemaining;
    private double fuelTicksTotalRaw;
    private boolean autoIO = true;
    private boolean upgrading;
    private int autoIOCountdown;
    private int outputCursor;
    private int ioCursor;

    /** Cached upgrade counts, refreshed whenever the inventory changes (never scanned per tick). */
    private final int[] upgradeCountsCache = new int[UpgradeType.values().length];
    private int totalUpgradeCountCache;
    private double speedMultiplierCache = 1.0D;

    private final MachineItemHandler inventory = new MachineItemHandler();
    private final GeneratorEnergyStorage energyStorage = new GeneratorEnergyStorage();
    private final IEnergyStorage[] sidedEnergy = new IEnergyStorage[6];
    private final LongEnergyStorage longEnergyStorage = new LongEnergyStorage(null);
    private final ILongEnergyStorage[] sidedLongEnergy = new ILongEnergyStorage[6];
    private final AutomationItemHandler[] sidedAutomation = new AutomationItemHandler[6];
    private final AutomationItemHandler unsidedAutomation = new AutomationItemHandler(null);
    private final SidedFluidHandler[] sidedFluid = new SidedFluidHandler[6];

    private final FluidTank fluidTank = new FluidTank(FLUID_TANK_CAPACITY, GeneratorFuels::isLiquidFuel) {
        @Override
        protected void onContentsChanged() {
            if (level != null && !level.isClientSide) {
                setChanged();
            }
        }
    };

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return getData(index);
        }

        @Override
        public void set(int index, int value) {
            // Server-side view reads live values; client menus use SimpleContainerData.
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public GeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GENERATOR.get(), pos, state);
        for (Direction dir : Direction.values()) {
            sidedEnergy[dir.ordinal()] = new GeneratorEnergyStorage(dir);
            sidedLongEnergy[dir.ordinal()] = new LongEnergyStorage(dir);
            sidedAutomation[dir.ordinal()] = new AutomationItemHandler(dir);
            sidedFluid[dir.ordinal()] = new SidedFluidHandler(dir);
        }
    }

    @Override
    protected int defaultSideMask(int channel) {
        // Pure generators default to output-only energy faces; item/fluid default to BOTH.
        return channel == SideConfig.CHANNEL_ENERGY ? SideConfig.ALL_OUT_MASK : SideConfig.ALL_BOTH_MASK;
    }

    // ---------------------------------------------------------------------
    // Tier, upgrades and derived stats
    // ---------------------------------------------------------------------

    public int getTier() {
        return getBlockState().getBlock() instanceof GeneratorBlock generator ? generator.getTier() : 1;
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
        for (int slot = UPGRADE_START; slot < SLOT_COUNT; slot++) {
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
        for (int slot = UPGRADE_START; slot < SLOT_COUNT; slot++) {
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

    public double getFuelEfficiencyMultiplier() {
        return 1.0D + 0.25D * upgradeCount(UpgradeType.EFFICIENCY);
    }

    /**
     * Speed rule requested for every machine: each installed upgrade (no matter which
     * type) doubles speed. The exponent is capped by Config.SPEED_EXPONENT_CAP (default 60,
     * hard ceiling MAX_SPEED_EXPONENT = 60) so doubles stay finite.
     */
    public double getSpeedMultiplier() {
        return speedMultiplierCache;
    }

    /** Exact FE/t; may exceed the int range with many upgrades. */
    public double getGenerationRateExact() {
        double raw = getGeneratorTier().generationPerTick() * Config.GENERATOR_OUTPUT_MULTIPLIER.get() * getSpeedMultiplier();
        return SafeMath.capGenerationRate(raw, Config.MAX_GENERATED_FE_PER_TICK.get());
    }

    /** FE/t clamped to the int range for display and sync. */
    public int getGenerationRate() {
        return GuiData.clampInt(SafeMath.saturatingFloor(getGenerationRateExact()));
    }

    /** Items moved per automatic I/O cycle (clamped by config to keep huge I/O stacks safe). */
    public int getAutoItemTransferLimit() {
        return Math.min(1 + upgradeCount(UpgradeType.IO), Config.AUTO_IO_MAX_ITEMS_PER_CYCLE.get());
    }

    /** Milli-buckets of liquid fuel pulled per automatic I/O cycle (clamped by config). */
    public int getAutoFluidTransferLimit() {
        long byUpgrades = (long) (1 + upgradeCount(UpgradeType.IO)) * 1000L;
        return (int) Math.min(byUpgrades, Config.AUTO_IO_MAX_FLUID_PER_CYCLE.get());
    }

    public long getEnergyStored() {
        return energy;
    }

    /** Remaining burn time of the current fuel in game ticks (after efficiency and speed). */
    public double getBurnTicksRemaining() {
        double speed = getSpeedMultiplier();
        if (speed <= 0.0D) {
            return 0.0D;
        }
        return fuelTicksRemaining * getFuelEfficiencyMultiplier() / speed;
    }

    /** Total burn time of the current fuel in game ticks (after efficiency and speed). */
    public double getBurnTicksTotal() {
        double speed = getSpeedMultiplier();
        if (speed <= 0.0D) {
            return 0.0D;
        }
        return fuelTicksTotalRaw * getFuelEfficiencyMultiplier() / speed;
    }

    public boolean isBurning() {
        return fuelTicksRemaining > 0.0D;
    }

    public boolean isAutoIO() {
        return autoIO;
    }

    public void setAutoIO(boolean enabled) {
        if (this.autoIO != enabled) {
            this.autoIO = enabled;
            this.autoIOCountdown = 0;
            setChanged();
        }
    }

    public void toggleAutoIO() {
        setAutoIO(!autoIO);
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public IEnergyStorage getEnergyStorage() {
        return energyStorage;
    }

    /** Side-aware energy capability: respects the per-face input/output mask. */
    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return side == null ? energyStorage : sidedEnergy[side.ordinal()];
    }

    public IFluidHandler getFluidHandler() {
        return fluidTank;
    }

    /** Side-aware fluid capability. */
    public IFluidHandler getFluidHandler(@Nullable Direction side) {
        return side == null ? fluidTank : sidedFluid[side.ordinal()];
    }

    /** Side-aware automation item view: fuel goes in, residue comes out. Upgrades stay hidden. */
    public IItemHandler getAutomationItemHandler(@Nullable Direction side) {
        return side == null ? unsidedAutomation : sidedAutomation[side.ordinal()];
    }

    public FluidTank getFluidTank() {
        return fluidTank;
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
            case DATA_BURN_REMAINING -> GuiData.clampInt((long) Math.ceil(getBurnTicksRemaining()));
            case DATA_BURN_TOTAL -> GuiData.clampInt((long) Math.ceil(getBurnTicksTotal()));
            case DATA_GENERATION_RATE -> getGenerationRate();
            case DATA_AUTO_IO -> autoIO ? 1 : 0;
            case DATA_TIER -> getTier();
            case DATA_CAPACITY_UPGRADES -> upgradeCount(UpgradeType.CAPACITY);
            case DATA_EFFICIENCY_UPGRADES -> upgradeCount(UpgradeType.EFFICIENCY);
            case DATA_IO_UPGRADES -> upgradeCount(UpgradeType.IO);
            case DATA_SPEED_UPGRADES -> upgradeCount(UpgradeType.SPEED);
            case DATA_TOTAL_UPGRADES -> totalUpgrades();
            case DATA_ITEM_TRANSFER_LIMIT -> getAutoItemTransferLimit();
            case DATA_FLUID_AMOUNT -> fluidTank.getFluidAmount();
            case DATA_FLUID_CAPACITY -> fluidTank.getCapacity();
            case DATA_FLUID_ID -> fluidTank.isEmpty() ? 0 : BuiltInRegistries.FLUID.getId(fluidTank.getFluid().getFluid());
            case DATA_FLUID_COLOR -> fluidColor(fluidTank.getFluid());
            case DATA_SIDE_ENERGY -> getSideMask(SideConfig.CHANNEL_ENERGY);
            case DATA_SIDE_ITEM -> getSideMask(SideConfig.CHANNEL_ITEM);
            case DATA_SIDE_FLUID -> getSideMask(SideConfig.CHANNEL_FLUID);
            default -> 0;
        };
    }

    private static int fluidColor(FluidStack stack) {
        if (stack.isEmpty()) {
            return 0xFF263447;
        }
        if (stack.is(FluidTags.LAVA)) {
            return 0xFFFF6B1A;
        }
        int hash = BuiltInRegistries.FLUID.getKey(stack.getFluid()).hashCode();
        int red = 80 + Math.floorMod(hash, 176);
        int green = 100 + Math.floorMod(hash >> 8, 156);
        int blue = 120 + Math.floorMod(hash >> 16, 136);
        return 0xFF000000 | (red << 16) | (green << 8) | blue;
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

    public static void serverTick(Level level, BlockPos pos, BlockState state, GeneratorBlockEntity generator) {
        boolean changed = false;

        if (generator.energy > generator.getCapacity()) {
            generator.energy = generator.getCapacity();
            changed = true;
        }

        if (generator.autoIO) {
            generator.autoIOCountdown--;
            if (generator.autoIOCountdown <= 0) {
                generator.autoIOCountdown = AUTO_IO_INTERVAL;
                changed |= generator.runAutoItemIO(level, pos);
            }
        }

        if (generator.fuelTicksRemaining <= 0.0D) {
            changed |= generator.tryStartFuel();
        }

        long room = generator.getCapacity() - generator.energy;
        if (generator.fuelTicksRemaining > 0.0D && room > 0) {
            double efficiency = generator.getFuelEfficiencyMultiplier();
            double baseRate = generator.getGeneratorTier().generationPerTick();
            double outputMultiplier = Config.GENERATOR_OUTPUT_MULTIPLIER.get();
            // getGenerationRateExact() includes generatorOutputMultiplier, speed and MAX_GENERATED_FE_PER_TICK,
            // so the configured multiplier and the hard cap affect the real output, not just the GUI number.
            double rate = generator.getGenerationRateExact();
            double fePerRawTick = baseRate * efficiency * outputMultiplier;
            if (rate > 0.0D && fePerRawTick > 0.0D) {
                double wantedFe = Math.min(rate, (double) room);
                double rawUsed = Math.min(generator.fuelTicksRemaining, wantedFe / fePerRawTick);
                long produced = Math.min(room, SafeMath.saturatingFloor(rawUsed * fePerRawTick));
                if (produced > 0) {
                    rawUsed = Math.min(rawUsed, produced / fePerRawTick);
                    generator.energy += produced;
                    generator.fuelTicksRemaining = Math.max(0.0D, generator.fuelTicksRemaining - rawUsed);
                    changed = true;
                }
            }
            if (generator.fuelTicksRemaining <= 1.0E-9D) {
                generator.fuelTicksRemaining = 0.0D;
                generator.fuelTicksTotalRaw = 0.0D;
            }
        }

        if (generator.pushEnergy(level, pos)) {
            changed = true;
        }

        boolean burning = generator.fuelTicksRemaining > 0.0D;
        if (state.getValue(GeneratorBlock.LIT) != burning) {
            level.setBlock(pos, state.setValue(GeneratorBlock.LIT, burning), Block.UPDATE_ALL);
        }

        if (changed) {
            generator.setChanged();
        }
    }

    private boolean tryStartFuel() {
        for (int slot = SLOT_FUEL_0; slot <= SLOT_FUEL_1; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            int burnTime = GeneratorFuels.burnTime(stack);
            if (burnTime <= 0) {
                continue;
            }

            ItemStack single = stack.copyWithCount(1);
            ItemStack remainder = single.getCraftingRemainingItem();
            if (!remainder.isEmpty() && !canStoreResidue(remainder)) {
                continue;
            }

            ItemStack remainingFuel = stack.copy();
            remainingFuel.shrink(1);
            inventory.setStackInSlot(slot, remainingFuel.isEmpty() ? ItemStack.EMPTY : remainingFuel);
            if (!remainder.isEmpty()) {
                storeResidueOrDrop(remainder);
            }

            fuelTicksRemaining = burnTime;
            fuelTicksTotalRaw = burnTime;
            return true;
        }

        // Liquid fuel: consume 1 mB and convert it into raw burn ticks.
        if (!fluidTank.isEmpty() && GeneratorFuels.isLiquidFuel(fluidTank.getFluid())) {
            FluidStack drained = fluidTank.drain(1, FluidAction.EXECUTE);
            if (!drained.isEmpty()) {
                double ticks = drained.getAmount() * GeneratorFuels.liquidTicksPerMb();
                fuelTicksRemaining = ticks;
                fuelTicksTotalRaw = ticks;
                return true;
            }
        }
        return false;
    }

    /** Pushes stored energy to neighbors on faces configured as energy output; no artificial cap. */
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
    // Automatic item and fluid input/output
    // ---------------------------------------------------------------------

    private boolean runAutoItemIO(Level level, BlockPos pos) {
        boolean changed = false;
        changed |= pullFuel(level, pos, getAutoItemTransferLimit());
        changed |= pushResidue(level, pos, getAutoItemTransferLimit());
        changed |= pullFluid(level, pos, getAutoFluidTransferLimit());
        ioCursor = (ioCursor + 1) % 6;
        return changed;
    }

    private boolean pullFuel(Level level, BlockPos pos, int limit) {
        int remaining = limit;
        boolean moved = false;

        for (int i = 0; i < 6 && remaining > 0; i++) {
            Direction dir = Direction.from3DDataValue((ioCursor + i) % 6);
            if (!canInput(SideConfig.CHANNEL_ITEM, dir)) {
                continue;
            }
            BlockPos neighborPos = pos.relative(dir);
            if (level.getBlockEntity(neighborPos) instanceof GeneratorBlockEntity
                    || level.getBlockEntity(neighborPos) instanceof WindTurbineBlockEntity
                    || level.getBlockEntity(neighborPos) instanceof SolarPanelBlockEntity) {
                continue;
            }
            IItemHandler source = level.getCapability(Capabilities.ItemHandler.BLOCK, neighborPos, dir.getOpposite());
            if (source == null) {
                continue;
            }

            for (int slot = 0; slot < source.getSlots() && remaining > 0; slot++) {
                ItemStack stack = source.getStackInSlot(slot);
                if (!GeneratorFuels.isFuel(stack)) {
                    continue;
                }
                int want = Math.min(remaining, Math.min(stack.getCount(), 64));
                ItemStack simulated = source.extractItem(slot, want, true);
                if (simulated.isEmpty() || !GeneratorFuels.isFuel(simulated)) {
                    continue;
                }

                ItemStack notAccepted = insertFuel(simulated, true);
                int canAccept = simulated.getCount() - notAccepted.getCount();
                if (canAccept <= 0) {
                    continue;
                }

                ItemStack extracted = source.extractItem(slot, canAccept, false);
                if (extracted.isEmpty()) {
                    continue;
                }
                ItemStack leftover = insertFuel(extracted, false);
                int count = extracted.getCount() - leftover.getCount();
                if (!leftover.isEmpty()) {
                    for (int refundSlot = 0; refundSlot < source.getSlots() && !leftover.isEmpty(); refundSlot++) {
                        leftover = source.insertItem(refundSlot, leftover, false);
                    }
                    if (!leftover.isEmpty()) {
                        Block.popResource(level, pos, leftover);
                    }
                }
                if (count > 0) {
                    remaining -= count;
                    moved = true;
                }
            }
        }
        return moved;
    }

    private boolean pushResidue(Level level, BlockPos pos, int limit) {
        if (inventory.getStackInSlot(SLOT_RESIDUE).isEmpty()) {
            return false;
        }

        int remaining = limit;
        boolean moved = false;
        for (int i = 0; i < 6 && remaining > 0; i++) {
            Direction dir = Direction.from3DDataValue((ioCursor + i) % 6);
            if (!canOutput(SideConfig.CHANNEL_ITEM, dir)) {
                continue;
            }
            BlockPos neighborPos = pos.relative(dir);
            if (level.getBlockEntity(neighborPos) instanceof GeneratorBlockEntity
                    || level.getBlockEntity(neighborPos) instanceof WindTurbineBlockEntity
                    || level.getBlockEntity(neighborPos) instanceof SolarPanelBlockEntity) {
                continue;
            }
            IItemHandler destination = level.getCapability(Capabilities.ItemHandler.BLOCK, neighborPos, dir.getOpposite());
            if (destination == null) {
                continue;
            }

            for (int slot = 0; slot < destination.getSlots() && remaining > 0; slot++) {
                ItemStack offer = inventory.extractItem(SLOT_RESIDUE, remaining, true);
                if (offer.isEmpty()) {
                    break;
                }
                ItemStack leftover = destination.insertItem(slot, offer, true);
                int accepted = offer.getCount() - leftover.getCount();
                if (accepted <= 0) {
                    continue;
                }

                ItemStack extracted = inventory.extractItem(SLOT_RESIDUE, accepted, false);
                if (extracted.isEmpty()) {
                    continue;
                }
                ItemStack refund = destination.insertItem(slot, extracted, false);
                int count = extracted.getCount() - refund.getCount();
                if (!refund.isEmpty()) {
                    storeResidueOrDrop(refund);
                }
                if (count > 0) {
                    remaining -= count;
                    moved = true;
                }
            }
        }
        return moved;
    }

    private boolean pullFluid(Level level, BlockPos pos, int limitMb) {
        if (fluidTank.getFluidAmount() >= fluidTank.getCapacity()) {
            return false;
        }
        int remaining = limitMb;
        boolean moved = false;
        for (int i = 0; i < 6 && remaining > 0; i++) {
            Direction dir = Direction.from3DDataValue((ioCursor + i) % 6);
            if (!canInput(SideConfig.CHANNEL_FLUID, dir)) {
                continue;
            }
            BlockPos neighborPos = pos.relative(dir);
            if (level.getBlockEntity(neighborPos) instanceof GeneratorBlockEntity
                    || level.getBlockEntity(neighborPos) instanceof WindTurbineBlockEntity
                    || level.getBlockEntity(neighborPos) instanceof SolarPanelBlockEntity) {
                continue;
            }
            IFluidHandler source = level.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, dir.getOpposite());
            if (source == null) {
                continue;
            }
            FluidStack simulatedDrain = source.drain(remaining, FluidAction.SIMULATE);
            if (!GeneratorFuels.isLiquidFuel(simulatedDrain)) {
                continue;
            }
            int canFill = fluidTank.fill(simulatedDrain, FluidAction.SIMULATE);
            if (canFill <= 0) {
                continue;
            }
            FluidStack drained = source.drain(canFill, FluidAction.EXECUTE);
            if (drained.isEmpty()) {
                continue;
            }
            int filled = fluidTank.fill(drained, FluidAction.EXECUTE);
            if (filled > 0) {
                remaining -= filled;
                moved = true;
            }
        }
        return moved;
    }

    private ItemStack insertFuel(ItemStack stack, boolean simulate) {
        ItemStack remaining = stack;
        for (int slot = SLOT_FUEL_0; slot <= SLOT_FUEL_1 && !remaining.isEmpty(); slot++) {
            remaining = inventory.insertItem(slot, remaining, simulate);
        }
        return remaining;
    }

    private boolean canStoreResidue(ItemStack stack) {
        ItemStack current = inventory.getStackInSlot(SLOT_RESIDUE);
        if (current.isEmpty()) {
            return stack.getCount() <= Math.min(stack.getMaxStackSize(), inventory.getSlotLimit(SLOT_RESIDUE));
        }
        return ItemStack.isSameItemSameComponents(current, stack)
                && current.getCount() + stack.getCount() <= Math.min(current.getMaxStackSize(), inventory.getSlotLimit(SLOT_RESIDUE));
    }

    /** Stores residue in the output slot; any overflow is dropped at the generator instead of being lost. */
    private void storeResidueOrDrop(ItemStack stack) {
        ItemStack leftover = addResidue(stack);
        if (!leftover.isEmpty() && level != null && !level.isClientSide) {
            Block.popResource(level, worldPosition, leftover);
        }
    }

    /** Adds residue (for example an empty bucket) to the output slot; returns whatever did not fit. */
    private ItemStack addResidue(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack current = inventory.getStackInSlot(SLOT_RESIDUE);
        if (current.isEmpty()) {
            inventory.setStackInSlot(SLOT_RESIDUE, stack.copy());
            return ItemStack.EMPTY;
        }
        if (ItemStack.isSameItemSameComponents(current, stack)) {
            int limit = Math.min(current.getMaxStackSize(), inventory.getSlotLimit(SLOT_RESIDUE));
            int space = limit - current.getCount();
            if (space > 0) {
                int moved = Math.min(space, stack.getCount());
                ItemStack merged = current.copy();
                merged.grow(moved);
                inventory.setStackInSlot(SLOT_RESIDUE, merged);
                ItemStack rest = stack.copy();
                rest.shrink(moved);
                return rest;
            }
        }
        return stack.copy();
    }

    // ---------------------------------------------------------------------
    // Tier upgrade and drops
    // ---------------------------------------------------------------------

    /**
     * Upgrades this generator in place by exactly one tier, preserving energy, fuel, tank contents,
     * upgrades and all other block-entity state. The caller consumes the upgrade item.
     */
    public boolean upgradeToTier(int targetTier) {
        if (level == null || level.isClientSide) {
            return false;
        }
        int currentTier = getTier();
        if (targetTier != currentTier + 1 || targetTier > 5) {
            return false;
        }

        BlockState oldState = getBlockState();
        BlockState newState = ModBlocks.generator(targetTier).get().defaultBlockState()
                .setValue(GeneratorBlock.LIT, oldState.getValue(GeneratorBlock.LIT));
        CompoundTag snapshot = saveWithoutMetadata(level.registryAccess());

        upgrading = true;
        boolean placed = level.setBlock(worldPosition, newState, Block.UPDATE_ALL);
        if (!placed) {
            upgrading = false;
            return false;
        }

        BlockEntity blockEntity = level.getBlockEntity(worldPosition);
        if (blockEntity instanceof GeneratorBlockEntity upgraded) {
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

    /** Drops inventory contents when the block is removed normally (not during a tier upgrade). */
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
        tag.putDouble("FuelTicksRemaining", fuelTicksRemaining);
        tag.putDouble("FuelTicksTotalRaw", fuelTicksTotalRaw);
        tag.putBoolean("AutoIO", autoIO);
        tag.put("Inventory", inventory.serializeNBT(registries));
        tag.put("FluidTank", fluidTank.writeToNBT(registries, new CompoundTag()));
        saveSideConfig(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy = tag.getLong("Energy");
        double maxBurnTicks = 1.0E9D;
        if (tag.contains("FuelTicksRemaining")) {
            fuelTicksRemaining = sanitizeBurnTicks(tag.getDouble("FuelTicksRemaining"), maxBurnTicks);
            fuelTicksTotalRaw = sanitizeBurnTicks(tag.getDouble("FuelTicksTotalRaw"), maxBurnTicks);
        } else {
            // Older saves stored already-modified burn ticks; carry them over.
            fuelTicksRemaining = sanitizeBurnTicks(tag.getDouble("BurnTicksRemaining"), maxBurnTicks);
            fuelTicksTotalRaw = sanitizeBurnTicks(tag.getDouble("BurnTicksTotal"), maxBurnTicks);
        }
        autoIO = !tag.contains("AutoIO") || tag.getBoolean("AutoIO");
        if (tag.contains("Inventory", Tag.TAG_COMPOUND)) {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        } else {
            inventory.deserializeNBT(registries, new CompoundTag());
        }
        sanitizeLoadedInventory();
        refreshUpgradeCache();
        if (tag.contains("FluidTank", Tag.TAG_COMPOUND)) {
            fluidTank.readFromNBT(registries, tag.getCompound("FluidTank"));
        } else {
            fluidTank.setFluid(FluidStack.EMPTY);
        }
        sanitizeLoadedTank();
        loadSideConfig(tag);
        clampEnergyToCapacity();
        autoIOCountdown = 0;
    }

    /** Defensive validation for inventory data coming from saves or a forged BLOCK_ENTITY_DATA component. */
    private void sanitizeLoadedInventory() {
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (slot == SLOT_FUEL_0 || slot == SLOT_FUEL_1) {
                if (!GeneratorFuels.isFuel(stack)) {
                    inventory.setStackInSlot(slot, ItemStack.EMPTY);
                    continue;
                }
            } else if (slot >= UPGRADE_START) {
                if (!(stack.getItem() instanceof UpgradeItem)) {
                    inventory.setStackInSlot(slot, ItemStack.EMPTY);
                    continue;
                }
            }
            int limit = Math.min(inventory.getSlotLimit(slot), Math.max(1, stack.getMaxStackSize()));
            if (stack.getCount() > limit) {
                inventory.setStackInSlot(slot, stack.copyWithCount(limit));
            }
        }
    }

    private void sanitizeLoadedTank() {
        FluidStack fluid = fluidTank.getFluid();
        if (fluid.isEmpty()) {
            return;
        }
        if (!GeneratorFuels.isLiquidFuel(fluid) || fluid.getAmount() <= 0) {
            fluidTank.setFluid(FluidStack.EMPTY);
        } else if (fluid.getAmount() > fluidTank.getCapacity()) {
            fluidTank.setFluid(fluid.copyWithAmount(fluidTank.getCapacity()));
        }
    }

    private static double sanitizeBurnTicks(double value, double max) {
        if (!Double.isFinite(value) || value <= 0.0D) {
            return 0.0D;
        }
        return Math.min(value, max);
    }

    // ---------------------------------------------------------------------
    // Menu provider
    // ---------------------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.mytime.generator_tier" + getTier());
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new GeneratorMenu(containerId, playerInventory, this);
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

    private final class LongEnergyStorage implements ILongEnergyStorage {
        @Nullable
        private final Direction side;

        private LongEnergyStorage(@Nullable Direction side) {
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

    private final class GeneratorEnergyStorage implements IEnergyStorage {
        @Nullable
        private final Direction side;

        private GeneratorEnergyStorage() {
            this.side = null;
        }

        private GeneratorEnergyStorage(Direction side) {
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

    private final class SidedFluidHandler implements IFluidHandler {
        private final Direction side;

        private SidedFluidHandler(Direction side) {
            this.side = side;
        }

        @Override
        public int getTanks() {
            return fluidTank.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return fluidTank.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return fluidTank.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return fluidTank.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!canInput(SideConfig.CHANNEL_FLUID, side)) {
                return 0;
            }
            return fluidTank.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!canOutput(SideConfig.CHANNEL_FLUID, side)) {
                return FluidStack.EMPTY;
            }
            return fluidTank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (!canOutput(SideConfig.CHANNEL_FLUID, side)) {
                return FluidStack.EMPTY;
            }
            return fluidTank.drain(maxDrain, action);
        }
    }

    private final class MachineItemHandler extends ItemStackHandler {
        private MachineItemHandler() {
            super(SLOT_COUNT);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == SLOT_FUEL_0 || slot == SLOT_FUEL_1) {
                return GeneratorFuels.isFuel(stack);
            }
            if (slot >= UPGRADE_START) {
                return stack.getItem() instanceof UpgradeItem;
            }
            return false;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot >= UPGRADE_START ? UPGRADE_STACK_LIMIT : 64;
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            if (slot >= UPGRADE_START && !stack.isEmpty() && stack.getCount() > getSlotLimit(slot)) {
                // GUI clicks (Slot#setByPlayer) bypass insertItem, so clamp to the per-slot stack limit here too.
                stack = stack.copyWithCount(getSlotLimit(slot));
            }
            super.setStackInSlot(slot, stack);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot >= UPGRADE_START && !isItemValid(slot, stack)) {
                return stack;
            }
            return super.insertItem(slot, stack, simulate);
        }

        @Override
        protected void onContentsChanged(int slot) {
            if (slot >= UPGRADE_START) {
                refreshUpgradeCache();
                clampEnergyToCapacity();
            }
            if (level != null && !level.isClientSide) {
                setChanged();
            }
        }
    }

    /**
     * Exposed item automation view for one face: obeys the item channel mode
     * (IN: fuel can be inserted, OUT: residue can be extracted, NONE: nothing).
     */
    private final class AutomationItemHandler implements IItemHandler {
        @Nullable
        private final Direction side;

        private AutomationItemHandler(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int getSlots() {
            return 3;
        }

        private int map(int index) {
            return switch (index) {
                case 0 -> SLOT_FUEL_0;
                case 1 -> SLOT_FUEL_1;
                case 2 -> SLOT_RESIDUE;
                default -> throw new IndexOutOfBoundsException("Slot " + index);
            };
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(map(slot));
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!canInput(SideConfig.CHANNEL_ITEM, side)) {
                return stack;
            }
            int actual = map(slot);
            if (actual != SLOT_FUEL_0 && actual != SLOT_FUEL_1) {
                return stack;
            }
            return inventory.insertItem(actual, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!canOutput(SideConfig.CHANNEL_ITEM, side)) {
                return ItemStack.EMPTY;
            }
            int actual = map(slot);
            if (actual != SLOT_RESIDUE) {
                return ItemStack.EMPTY;
            }
            return inventory.extractItem(actual, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(map(slot));
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            int actual = map(slot);
            return canInput(SideConfig.CHANNEL_ITEM, side)
                    && (actual == SLOT_FUEL_0 || actual == SLOT_FUEL_1)
                    && inventory.isItemValid(actual, stack);
        }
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
