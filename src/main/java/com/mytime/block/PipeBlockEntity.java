package com.mytime.block;

import com.mytime.ModBlockEntities;
import com.mytime.ModCapabilities;
import com.mytime.ModBlocks;
import com.mytime.energy.ILongEnergyStorage;
import com.mytime.item.FilterCardItem;
import com.mytime.item.UpgradeItem;
import com.mytime.item.UpgradeType;
import com.mytime.menu.PipeMenu;
import com.mytime.util.ChemicalCompat;
import com.mytime.util.FilterCardData;
import com.mytime.util.SafeMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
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
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Multi-channel duct block entity.
 *
 * <p>One duct transports energy, items, fluids and (when a compatible chemical mod is
 * present) chemicals at the same time. Faces default to INPUT (pull from the adjacent
 * block); shift + right-click with a wrench on an arm cycles INPUT -> OUTPUT -> NONE.
 * Connected ducts form a network: all loaded ducts of the network share the minimum tier
 * throughput and pool the speed upgrades installed in any member duct.</p>
 */
public class PipeBlockEntity extends BlockEntity implements Dismantlable, MenuProvider {
    public static final int UPGRADE_SLOTS = 4;
    public static final int FILTER_SLOT = UPGRADE_SLOTS;
    public static final int SLOT_COUNT = UPGRADE_SLOTS + 1;
    public static final int UPGRADE_STACK_LIMIT = 32;
    public static final int MAX_SPEED_EXPONENT = 20;

    public static final int MODE_NONE = 0;
    public static final int MODE_INPUT = 1;
    public static final int MODE_OUTPUT = 2;
    public static final int DEFAULT_MODE = MODE_OUTPUT;

    public static final int DATA_TIER = 0;
    public static final int DATA_SPEED_UPGRADES = 1;
    public static final int DATA_SIDE_MODES = 2;
    public static final int DATA_FILTER_ACTIVE = 3;
    public static final int DATA_COUNT = 4;

    private static final int MAX_NETWORK_PIPES = 512;
    private static final Map<Level, Long> NETWORK_VERSIONS = new WeakHashMap<>();
    private static final Map<Level, NetworkCache> NETWORK_CACHE = new WeakHashMap<>();

    private final byte[] sideModes = new byte[]{
            (byte) DEFAULT_MODE, (byte) DEFAULT_MODE, (byte) DEFAULT_MODE,
            (byte) DEFAULT_MODE, (byte) DEFAULT_MODE, (byte) DEFAULT_MODE
    };
    private int speedUpgradeCountCache;
    private double speedMultiplierCache = 1.0D;
    private boolean dismantled;
    private boolean visualDirty = true;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == FILTER_SLOT) {
                return stack.getItem() instanceof FilterCardItem;
            }
            return stack.getItem() instanceof UpgradeItem upgrade && upgrade.getUpgradeType() == UpgradeType.SPEED;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == FILTER_SLOT ? 1 : UPGRADE_STACK_LIMIT;
        }

        @Override
        protected void onContentsChanged(int slot) {
            refreshUpgradeCache();
            if (level != null && !level.isClientSide) {
                setChanged();
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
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
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public PipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PIPE.get(), pos, state);
        refreshUpgradeCache();
    }

    // ---------------------------------------------------------------------
    // Network cache
    // ---------------------------------------------------------------------

    public static final class Endpoint {
        private final BlockPos pos;
        private final Direction context;

        public Endpoint(BlockPos pos, Direction context) {
            this.pos = pos;
            this.context = context;
        }

        public BlockPos pos() {
            return pos;
        }

        public Direction context() {
            return context;
        }
    }

    public static final class NetworkInfo {
        private final BlockPos representative;
        private final List<BlockPos> members;
        private final int minTier;

        private NetworkInfo(BlockPos representative, List<BlockPos> members, int minTier) {
            this.representative = representative;
            this.members = members;
            this.minTier = minTier;
        }

        public boolean isRepresentative(BlockPos pos) {
            return representative.equals(pos);
        }

        public List<BlockPos> members() {
            return members;
        }

        public int minTier() {
            return minTier;
        }
    }

    private static final class NetworkCache {
        long version;
        final Map<BlockPos, NetworkInfo> byMember = new HashMap<>();
    }

    public static void invalidateNetwork(@Nullable Level level) {
        if (level == null) {
            return;
        }
        NETWORK_VERSIONS.put(level, NETWORK_VERSIONS.getOrDefault(level, 0L) + 1L);
        NETWORK_CACHE.remove(level);
    }

    public static NetworkInfo getNetworkInfo(Level level, BlockPos pos) {
        if (level.isClientSide) {
            return new NetworkInfo(pos, List.of(pos), 1);
        }
        long version = NETWORK_VERSIONS.getOrDefault(level, 0L);
        NetworkCache cache = NETWORK_CACHE.get(level);
        if (cache == null || cache.version != version) {
            cache = new NetworkCache();
            cache.version = version;
            NETWORK_CACHE.put(level, cache);
        }
        NetworkInfo cached = cache.byMember.get(pos);
        if (cached != null) {
            return cached;
        }
        BlockPos key = pos.immutable();
        BlockEntity be = level.getBlockEntity(key);
        if (!(be instanceof PipeBlockEntity pipe)) {
            return new NetworkInfo(key, List.of(key), 1);
        }
        NetworkInfo built = pipe.buildNetworkInfo(level, key);
        for (BlockPos member : built.members) {
            cache.byMember.put(member, built);
        }
        return built;
    }

    private NetworkInfo buildNetworkInfo(Level level, BlockPos start) {
        List<BlockPos> members = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(start);
        int minTier = 5;
        BlockPos representative = start;
        while (!queue.isEmpty() && members.size() < MAX_NETWORK_PIPES) {
            BlockPos current = queue.poll();
            members.add(current);
            if (comparePos(current, representative) < 0) {
                representative = current;
            }
            if (level.getBlockEntity(current) instanceof PipeBlockEntity pipe) {
                minTier = Math.min(minTier, pipe.getTier());
            }
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (!visited.contains(next) && level.isLoaded(next)
                        && level.getBlockEntity(next) instanceof PipeBlockEntity) {
                    visited.add(next);
                    queue.add(next);
                }
            }
        }
        return new NetworkInfo(representative.immutable(), List.copyOf(members), minTier);
    }

    private static int comparePos(BlockPos a, BlockPos b) {
        if (a.getX() != b.getX()) {
            return Integer.compare(a.getX(), b.getX());
        }
        if (a.getY() != b.getY()) {
            return Integer.compare(a.getY(), b.getY());
        }
        return Integer.compare(a.getZ(), b.getZ());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) {
            invalidateNetwork(level);
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide) {
            invalidateNetwork(level);
        }
        super.setRemoved();
    }

    // ---------------------------------------------------------------------
    // State accessors
    // ---------------------------------------------------------------------

    public int getTier() {
        return getBlockState().getBlock() instanceof PipeBlock block ? block.getTier() : 1;
    }

    public PipeTier getPipeTier() {
        return PipeTier.byTier(getTier());
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public int getSpeedUpgradeCount() {
        return speedUpgradeCountCache;
    }

    public double getSpeedMultiplier() {
        return speedMultiplierCache;
    }

    public int getSideMode(Direction dir) {
        return sideModes[dir.ordinal()] & 3;
    }

    public void setSideMode(Direction dir, int mode) {
        sideModes[dir.ordinal()] = (byte) (mode & 3);
        setChanged();
        if (level != null && !level.isClientSide) {
            visualDirty = false;
            PipeBlock.refreshVisualState(level, worldPosition);
        }
    }

    public int cycleSideMode(Direction dir) {
        int current = getSideMode(dir);
        int next = current == MODE_OUTPUT ? MODE_INPUT : current == MODE_INPUT ? MODE_NONE : MODE_OUTPUT;
        setSideMode(dir, next);
        return next;
    }

    public int getSideModeMask() {
        int mask = 0;
        for (Direction dir : Direction.values()) {
            mask |= (getSideMode(dir) & 3) << (dir.ordinal() * 2);
        }
        return mask;
    }

    public void refreshUpgradeCache() {
        int count = 0;
        for (int slot = 0; slot < UPGRADE_SLOTS; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.getItem() instanceof UpgradeItem upgrade && upgrade.getUpgradeType() == UpgradeType.SPEED) {
                count += stack.getCount();
            }
        }
        speedUpgradeCountCache = count;
        speedMultiplierCache = Math.pow(2.0D, Math.min(count, MAX_SPEED_EXPONENT));
    }

    private int getData(int index) {
        return switch (index) {
            case DATA_TIER -> getTier();
            case DATA_SPEED_UPGRADES -> speedUpgradeCountCache;
            case DATA_SIDE_MODES -> getSideModeMask();
            case DATA_FILTER_ACTIVE -> FilterCardData.hasFilter(inventory.getStackInSlot(FILTER_SLOT)) ? 1 : 0;
            default -> 0;
        };
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    public boolean stillValid(Player player) {
        return level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.mytime.pipe_tier" + getTier());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new PipeMenu(containerId, playerInventory, this);
    }

    // ---------------------------------------------------------------------
    // Dismantle / drops / NBT
    // ---------------------------------------------------------------------

    /** Upgrades this duct to the next tier, keeping face modes, speed upgrades and filter card. */
    public boolean upgradeToTier(int targetTier) {
        if (level == null || level.isClientSide) {
            return false;
        }
        BlockState oldState = getBlockState();
        if (!(oldState.getBlock() instanceof PipeBlock oldPipe)) {
            return false;
        }
        int currentTier = oldPipe.getTier();
        if (currentTier >= 5 || targetTier != currentTier + 1) {
            return false;
        }
        BlockState newState = ModBlocks.pipe(targetTier).get().defaultBlockState();
        for (Direction dir : Direction.values()) {
            newState = newState.setValue(PipeBlock.stateProperty(dir), oldState.getValue(PipeBlock.stateProperty(dir)));
        }
        byte[] modesCopy = sideModes.clone();
        CompoundTag inventoryCopy = inventory.serializeNBT(level.registryAccess());
        boolean wasDismantled = dismantled;
        dismantled = true; // suppress dropContents in PipeBlock.onRemove
        if (!level.setBlock(worldPosition, newState, Block.UPDATE_ALL)) {
            dismantled = wasDismantled;
            return false;
        }
        if (level.getBlockEntity(worldPosition) instanceof PipeBlockEntity upgraded) {
            System.arraycopy(modesCopy, 0, upgraded.sideModes, 0, modesCopy.length);
            upgraded.inventory.deserializeNBT(level.registryAccess(), inventoryCopy);
            upgraded.sanitizeLoadedInventory();
            upgraded.refreshUpgradeCache();
            upgraded.setChanged();
            upgraded.visualDirty = false;
            PipeBlock.refreshVisualState(level, worldPosition);
            invalidateNetwork(level);
            return true;
        }
        return false;
    }

    /**
     * Upgrades up to 8 connected ducts of the same tier as {@code start} to targetTier.
     * Returns the number of upgraded ducts.
     */
    public static int upgradeNetwork(Level level, BlockPos start, int targetTier) {
        if (level.isClientSide || !(level.getBlockEntity(start) instanceof PipeBlockEntity startPipe)) {
            return 0;
        }
        int currentTier = startPipe.getTier();
        if (currentTier >= 5 || targetTier != currentTier + 1) {
            return 0;
        }
        List<BlockPos> targets = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos startKey = start.immutable();
        queue.add(startKey);
        visited.add(startKey);
        while (!queue.isEmpty() && targets.size() < 8) {
            BlockPos current = queue.poll();
            if (level.getBlockEntity(current) instanceof PipeBlockEntity pipe && pipe.getTier() == currentTier) {
                targets.add(current);
            }
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (!visited.contains(next) && level.isLoaded(next)
                        && level.getBlockEntity(next) instanceof PipeBlockEntity neighbor
                        && neighbor.getTier() == currentTier) {
                    visited.add(next);
                    queue.add(next);
                }
            }
        }
        int upgraded = 0;
        for (BlockPos target : targets) {
            if (level.getBlockEntity(target) instanceof PipeBlockEntity pipe && pipe.getTier() == currentTier
                    && pipe.upgradeToTier(targetTier)) {
                upgraded++;
            }
        }
        return upgraded;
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
        dismantled = true;
    }

    public boolean isDismantled() {
        return dismantled;
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                Block.popResource(level, pos, stack.copy());
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        int[] modes = new int[sideModes.length];
        for (int i = 0; i < sideModes.length; i++) {
            modes[i] = sideModes[i];
        }
        tag.putIntArray("SideModes", modes);
        tag.put("Inventory", inventory.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (int i = 0; i < sideModes.length; i++) {
            sideModes[i] = (byte) DEFAULT_MODE;
        }
        if (tag.contains("SideModes", Tag.TAG_INT_ARRAY)) {
            int[] modes = tag.getIntArray("SideModes");
            for (int i = 0; i < sideModes.length && i < modes.length; i++) {
                int mode = modes[i];
                sideModes[i] = (byte) (mode == MODE_NONE || mode == MODE_INPUT || mode == MODE_OUTPUT ? mode : DEFAULT_MODE);
            }
        }
        inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        sanitizeLoadedInventory();
        refreshUpgradeCache();
        visualDirty = true;
    }

    private void sanitizeLoadedInventory() {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (slot == FILTER_SLOT) {
                if (!(stack.getItem() instanceof FilterCardItem)) {
                    inventory.setStackInSlot(slot, ItemStack.EMPTY);
                }
            } else {
                if (!(stack.getItem() instanceof UpgradeItem upgrade) || upgrade.getUpgradeType() != UpgradeType.SPEED) {
                    inventory.setStackInSlot(slot, ItemStack.EMPTY);
                } else {
                    int limit = Math.min(UPGRADE_STACK_LIMIT, Math.max(1, stack.getMaxStackSize()));
                    if (stack.getCount() > limit) {
                        stack.setCount(limit);
                    }
                }
            }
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

    // ---------------------------------------------------------------------
    // Tick
    // ---------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, PipeBlockEntity pipe) {
        if (level.isClientSide) {
            return;
        }
        if (pipe.visualDirty) {
            pipe.visualDirty = false;
            PipeBlock.refreshVisualState(level, pos);
        }
        NetworkInfo info = getNetworkInfo(level, pos);
        if (!info.isRepresentative(pos)) {
            return;
        }
        pipe.tickNetwork(level, info);
    }

    private void tickNetwork(Level level, NetworkInfo info) {
        List<PipeBlockEntity> pipes = new ArrayList<>();
        int speedUpgrades = 0;
        int minTier = 5;
        ItemStack filterCard = ItemStack.EMPTY;
        for (BlockPos memberPos : info.members) {
            if (level.getBlockEntity(memberPos) instanceof PipeBlockEntity pipe) {
                pipes.add(pipe);
                speedUpgrades += pipe.speedUpgradeCountCache;
                minTier = Math.min(minTier, pipe.getTier());
                if (filterCard.isEmpty()) {
                    ItemStack card = pipe.inventory.getStackInSlot(FILTER_SLOT);
                    if (card.getItem() instanceof FilterCardItem && FilterCardData.hasFilter(card)) {
                        filterCard = card;
                    }
                }
            }
        }
        if (pipes.isEmpty()) {
            return;
        }
        PipeTier tier = PipeTier.byTier(Math.max(1, Math.min(5, minTier)));
        double multiplier = Math.pow(2.0D, Math.min(speedUpgrades, MAX_SPEED_EXPONENT));
        long energyLimit = scaleLong(tier.energyPerTick(), multiplier);
        long itemLimit = scaleLong(tier.itemsPerTick(), multiplier);
        long fluidLimit = scaleLong(tier.fluidPerTick(), multiplier);
        long chemicalLimit = scaleLong(tier.chemicalPerTick(), multiplier);

        List<Endpoint> inputs = new ArrayList<>();
        List<Endpoint> outputs = new ArrayList<>();
        for (PipeBlockEntity pipe : pipes) {
            for (Direction dir : Direction.values()) {
                int mode = pipe.getSideMode(dir);
                if (mode == MODE_NONE) {
                    continue;
                }
                BlockPos target = pipe.worldPosition.relative(dir);
                if (level.isLoaded(target) && level.getBlockEntity(target) instanceof PipeBlockEntity) {
                    continue;
                }
                Endpoint endpoint = new Endpoint(target.immutable(), dir.getOpposite());
                if (mode == MODE_INPUT) {
                    inputs.add(endpoint);
                } else if (mode == MODE_OUTPUT) {
                    outputs.add(endpoint);
                }
            }
        }
        if (inputs.isEmpty() || outputs.isEmpty()) {
            return;
        }
        if (energyLimit > 0) {
            transferEnergy(level, inputs, outputs, energyLimit);
        }
        if (itemLimit > 0) {
            transferItems(level, inputs, outputs, itemLimit, filterCard, worldPosition);
        }
        if (fluidLimit > 0) {
            transferFluids(level, inputs, outputs, fluidLimit);
        }
        if (chemicalLimit > 0) {
            ChemicalCompat.transfer(level, inputs, outputs, chemicalLimit);
        }
    }

    private static long scaleLong(long base, double multiplier) {
        if (base <= 0) {
            return 0L;
        }
        if (base == Long.MAX_VALUE) {
            return Long.MAX_VALUE;
        }
        return SafeMath.saturatingFloor((double) base * multiplier);
    }

    // ---------------------------------------------------------------------
    // Energy channel
    // ---------------------------------------------------------------------

    private static long peekExtractEnergy(Level level, Endpoint in, long max) {
        ILongEnergyStorage longStorage = level.getCapability(ModCapabilities.LONG_ENERGY, in.pos, in.context);
        if (longStorage != null) {
            return Math.max(0L, longStorage.extractEnergy(max, true));
        }
        IEnergyStorage storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, in.pos, in.context);
        if (storage != null) {
            int ask = (int) Math.min(max, Integer.MAX_VALUE);
            return Math.max(0L, storage.extractEnergy(ask, true));
        }
        return 0L;
    }

    private static long extractEnergy(Level level, Endpoint in, long amount) {
        ILongEnergyStorage longStorage = level.getCapability(ModCapabilities.LONG_ENERGY, in.pos, in.context);
        if (longStorage != null) {
            return Math.max(0L, longStorage.extractEnergy(amount, false));
        }
        IEnergyStorage storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, in.pos, in.context);
        if (storage != null) {
            return Math.max(0L, storage.extractEnergy((int) Math.min(amount, Integer.MAX_VALUE), false));
        }
        return 0L;
    }

    private static long simulateInsertEnergy(Level level, Endpoint out, long max) {
        ILongEnergyStorage longStorage = level.getCapability(ModCapabilities.LONG_ENERGY, out.pos, out.context);
        if (longStorage != null) {
            return Math.max(0L, longStorage.receiveEnergy(max, true));
        }
        IEnergyStorage storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, out.pos, out.context);
        if (storage != null) {
            int ask = (int) Math.min(max, Integer.MAX_VALUE);
            return Math.max(0L, storage.receiveEnergy(ask, true));
        }
        return 0L;
    }

    private static long insertEnergy(Level level, Endpoint out, long amount) {
        ILongEnergyStorage longStorage = level.getCapability(ModCapabilities.LONG_ENERGY, out.pos, out.context);
        if (longStorage != null) {
            return Math.max(0L, longStorage.receiveEnergy(amount, false));
        }
        IEnergyStorage storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, out.pos, out.context);
        if (storage != null) {
            return Math.max(0L, storage.receiveEnergy((int) Math.min(amount, Integer.MAX_VALUE), false));
        }
        return 0L;
    }

    private static void transferEnergy(Level level, List<Endpoint> inputs, List<Endpoint> outputs, long limit) {
        long moved = 0L;
        for (Endpoint in : inputs) {
            if (moved >= limit) {
                break;
            }
            for (Endpoint out : outputs) {
                if (moved >= limit) {
                    break;
                }
                long budget = limit - moved;
                long available = peekExtractEnergy(level, in, budget);
                if (available <= 0) {
                    break;
                }
                long acceptable = simulateInsertEnergy(level, out, available);
                long amount = Math.min(available, acceptable);
                if (amount <= 0) {
                    continue;
                }
                long extracted = extractEnergy(level, in, amount);
                if (extracted <= 0) {
                    continue;
                }
                long inserted = insertEnergy(level, out, extracted);
                if (inserted < extracted) {
                    insertEnergy(level, in, extracted - inserted);
                }
                moved += inserted;
                if (inserted < amount) {
                    break;
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Item channel
    // ---------------------------------------------------------------------

    private static void transferItems(Level level, List<Endpoint> inputs, List<Endpoint> outputs,
                                      long limit, ItemStack filterCard, BlockPos dropPos) {
        long moved = 0L;
        boolean filterActive = !filterCard.isEmpty() && FilterCardData.hasFilter(filterCard);
        for (Endpoint out : outputs) {
            if (moved >= limit) {
                break;
            }
            IItemHandler outHandler = level.getCapability(Capabilities.ItemHandler.BLOCK, out.pos, out.context);
            if (outHandler == null) {
                continue;
            }
            for (Endpoint in : inputs) {
                if (moved >= limit) {
                    break;
                }
                IItemHandler inHandler = level.getCapability(Capabilities.ItemHandler.BLOCK, in.pos, in.context);
                if (inHandler == null) {
                    continue;
                }
                moved += moveItems(level, inHandler, outHandler, limit - moved, filterCard, filterActive, dropPos);
            }
        }
    }

    private static long moveItems(Level level, IItemHandler inHandler, IItemHandler outHandler,
                                  long limit, ItemStack filterCard, boolean filterActive, BlockPos dropPos) {
        long moved = 0L;
        for (int slot = 0; slot < inHandler.getSlots() && moved < limit; slot++) {
            ItemStack stack = inHandler.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (filterActive && !FilterCardData.matches(filterCard, stack, level.registryAccess())) {
                continue;
            }
            int ask = (int) Math.min(limit - moved, stack.getCount());
            if (ask <= 0) {
                break;
            }
            ItemStack simulatedExtract = inHandler.extractItem(slot, ask, true);
            if (simulatedExtract.isEmpty()) {
                continue;
            }
            ItemStack remainder = insertInto(outHandler, simulatedExtract.copy(), true);
            int accepted = simulatedExtract.getCount() - remainder.getCount();
            if (accepted <= 0) {
                continue;
            }
            ItemStack extracted = inHandler.extractItem(slot, accepted, false);
            if (extracted.isEmpty()) {
                continue;
            }
            ItemStack leftover = insertInto(outHandler, extracted.copy(), false);
            int inserted = extracted.getCount() - leftover.getCount();
            if (!leftover.isEmpty()) {
                ItemStack refund = inHandler.insertItem(slot, leftover, false);
                if (!refund.isEmpty()) {
                    // Extremely unusual (handler changed between simulate and execute): keep the item safe.
                    Block.popResource(level, dropPos, refund);
                }
            }
            moved += inserted;
        }
        return moved;
    }

    private static ItemStack insertInto(IItemHandler handler, ItemStack stack, boolean simulate) {
        ItemStack remaining = stack;
        for (int slot = 0; slot < handler.getSlots() && !remaining.isEmpty(); slot++) {
            remaining = handler.insertItem(slot, remaining, simulate);
        }
        return remaining;
    }

    // ---------------------------------------------------------------------
    // Fluid channel
    // ---------------------------------------------------------------------

    private static void transferFluids(Level level, List<Endpoint> inputs, List<Endpoint> outputs, long limit) {
        long moved = 0L;
        for (Endpoint out : outputs) {
            if (moved >= limit) {
                break;
            }
            IFluidHandler outHandler = level.getCapability(Capabilities.FluidHandler.BLOCK, out.pos, out.context);
            if (outHandler == null) {
                continue;
            }
            for (Endpoint in : inputs) {
                if (moved >= limit) {
                    break;
                }
                IFluidHandler inHandler = level.getCapability(Capabilities.FluidHandler.BLOCK, in.pos, in.context);
                if (inHandler == null) {
                    continue;
                }
                moved += moveFluids(inHandler, outHandler, limit - moved);
            }
        }
    }

    private static long moveFluids(IFluidHandler inHandler, IFluidHandler outHandler, long limit) {
        long moved = 0L;
        while (moved < limit) {
            int ask = (int) Math.min(limit - moved, Integer.MAX_VALUE);
            if (ask <= 0) {
                break;
            }
            FluidStack simulatedDrain = inHandler.drain(ask, IFluidHandler.FluidAction.SIMULATE);
            if (simulatedDrain.isEmpty()) {
                break;
            }
            int simulatedFill = outHandler.fill(simulatedDrain, IFluidHandler.FluidAction.SIMULATE);
            if (simulatedFill <= 0) {
                break;
            }
            int amount = Math.min(simulatedFill, simulatedDrain.getAmount());
            FluidStack drained = inHandler.drain(amount, IFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty()) {
                break;
            }
            int filled = outHandler.fill(drained, IFluidHandler.FluidAction.EXECUTE);
            if (filled < drained.getAmount()) {
                FluidStack refund = drained.copy();
                refund.setAmount(drained.getAmount() - filled);
                inHandler.fill(refund, IFluidHandler.FluidAction.EXECUTE);
            }
            if (filled <= 0) {
                break;
            }
            moved += filled;
            if (filled < amount) {
                break;
            }
        }
        return moved;
    }
}
