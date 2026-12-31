package com.mytime.block;

import com.mytime.Config;
import com.mytime.ModBlockEntities;
import com.mytime.ModCapabilities;
import com.mytime.energy.ILongEnergyStorage;
import com.mytime.ModBlocks;
import com.mytime.item.UpgradeItem;
import com.mytime.item.UpgradeType;
import com.mytime.menu.EnergyStorageMenu;
import com.mytime.util.GuiData;
import com.mytime.util.SafeMath;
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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Energy storage block entity.
 *
 * <p>Features: five tiers, stackable upgrades (capacity &amp; speed up to 1024 total),
 * per-face input/output config, six charging slots, and AE-style linking: adjacent
 * storage blocks of any tier join into one energy pool whose capacity is the sum of all
 * connected blocks (up to the configured 256 blocks; extra blocks stay independent).
 * Network topology and totals are cached per version and only rebuilt when a storage
 * block is placed/removed/loaded/upgraded or its upgrades change. Only the network's
 * representative block (lowest position) runs the pooled charging and pushing each tick,
 * so a 256-block network costs one pass per tick instead of 256.</p>
 */
public class EnergyStorageBlockEntity extends SideConfigurableBlockEntity implements Dismantlable {
    public static final int CHARGE_SLOTS = 6;
    public static final int UPGRADE_START = CHARGE_SLOTS;
    public static final int UPGRADE_SLOTS = 32;
    public static final int SLOT_COUNT = UPGRADE_START + UPGRADE_SLOTS;
    /** Maximum number of upgrade items that fit in one upgrade slot (32 slots x 32 = 1024 per machine). */
    public static final int UPGRADE_STACK_LIMIT = 32;
    /** Exponent cap for the 2^N speed multiplier (2^60 is huge but still finite in doubles). */
    public static final int MAX_SPEED_EXPONENT = 60;
    public static final int MAX_LINKED = 256;

    /** Tier 1 compatibility constants. */
    public static final long CAPACITY = 1_000_000_000L;
    public static final long TRANSFER_LIMIT = 1_000_000L;
    public static final long CHARGE_RATE_PER_SLOT = 100_000L;

    public static final int DATA_ENERGY_LOW = 0;
    public static final int DATA_ENERGY_HIGH = 1;
    public static final int DATA_CAPACITY_LOW = 2;
    public static final int DATA_CAPACITY_HIGH = 3;
    public static final int DATA_TRANSFER_LIMIT = 4;
    public static final int DATA_CHARGE_RATE = 5;
    public static final int DATA_ACTIVE = 6;
    public static final int DATA_TIER = 7;
    public static final int DATA_CAPACITY_UPGRADES = 8;
    public static final int DATA_SPEED_UPGRADES = 9;
    public static final int DATA_TOTAL_UPGRADES = 10;
    public static final int DATA_LINKED = 11;
    public static final int DATA_SIDE_ENERGY = 12;
    public static final int DATA_SIDE_ITEM = 13;
    public static final int DATA_OWN_ENERGY_LOW = 14;
    public static final int DATA_OWN_ENERGY_HIGH = 15;
    public static final int DATA_OWN_CAPACITY_LOW = 16;
    public static final int DATA_OWN_CAPACITY_HIGH = 17;
    public static final int DATA_COUNT = 18;

    private static final Map<Level, Long> NETWORK_VERSIONS = new WeakHashMap<>();

    private long energy;
    private boolean upgrading;
    private boolean recoveringDismantle;
    private int outputCursor;

    /** Cached upgrade counts, refreshed whenever the inventory changes (never scanned per tick). */
    private final int[] upgradeCountsCache = new int[UpgradeType.values().length];
    private int totalUpgradeCountCache;
    private double speedMultiplierCache = 1.0D;

    private final ChargeItemHandler inventory = new ChargeItemHandler();
    private final StorageEnergyStorage energyStorage = new StorageEnergyStorage();
    private final LongStorageEnergyStorage longEnergyStorage = new LongStorageEnergyStorage(null);
    private final IEnergyStorage[] sidedEnergy = new IEnergyStorage[6];
    private final ILongEnergyStorage[] sidedLongEnergy = new ILongEnergyStorage[6];
    private final SidedChargeItemHandler[] sidedItems = new SidedChargeItemHandler[6];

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

    public EnergyStorageBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENERGY_STORAGE.get(), pos, state);
        for (Direction dir : Direction.values()) {
            sidedEnergy[dir.ordinal()] = new StorageEnergyStorage(dir);
            sidedLongEnergy[dir.ordinal()] = new LongStorageEnergyStorage(dir);
            sidedItems[dir.ordinal()] = new SidedChargeItemHandler(dir);
        }
    }

    @Override
    public boolean supportsChannel(int channel) {
        return channel == SideConfig.CHANNEL_ENERGY || channel == SideConfig.CHANNEL_ITEM;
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
    // Tier, upgrades and stats
    // ---------------------------------------------------------------------

    public int getTier() {
        return getBlockState().getBlock() instanceof EnergyStorageBlock block ? block.getTier() : 1;
    }

    public EnergyStorageTier getStorageTier() {
        return EnergyStorageTier.byTier(getTier());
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

    /** Energy this block alone can hold: tier base + 25% per capacity upgrade. */
    public long ownCapacity() {
        long base = getStorageTier().baseCapacity();
        return base + (base / 4L) * upgradeCount(UpgradeType.CAPACITY);
    }

    /** Same speed rule as every machine: each installed upgrade doubles speed. */
    public double getSpeedMultiplier() {
        return speedMultiplierCache;
    }

    /** Per-call input/output limit after speed upgrades (long, kept below Long.MAX_VALUE for safe arithmetic). */
    public long getTransferLimit() {
        double limit = getStorageTier().baseTransferLimit() * getSpeedMultiplier();
        // 2^60 is exactly representable as a double and leaves plenty of headroom below Long.MAX_VALUE.
        double maxLimit = 1.152921504606847E18D; // 2^60
        if (!(limit > 0.0D)) {
            return 0L;
        }
        return limit >= maxLimit ? 1_152_921_504_606_846_976L : (long) limit;
    }

    /** Per-slot item charging rate after speed upgrades. */
    public long getChargeRatePerSlot() {
        double rate = getStorageTier().baseChargeRatePerSlot() * getSpeedMultiplier();
        return (long) Math.min(Integer.MAX_VALUE, rate);
    }

    public static boolean isStorageUpgrade(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof UpgradeItem upgrade)) {
            return false;
        }
        UpgradeType type = upgrade.getUpgradeType();
        return type == UpgradeType.CAPACITY || type == UpgradeType.SPEED;
    }

    // ---------------------------------------------------------------------
    // Linked network (AE-style adjacent pooling)
    // ---------------------------------------------------------------------

    private static final class LevelNetworkCache {
        long version = Long.MIN_VALUE;
        final Map<BlockPos, NetworkState> byMember = new HashMap<>();
    }

    /**
     * Cached view of one pooled network: its deterministic representative (lowest
     * position), member list, summed capacity and summed energy. Every member shares
     * the same NetworkState object until the network version changes.
     */
    public static final class NetworkState {
        public final BlockPos representative;
        public final List<EnergyStorageBlockEntity> members;
        public final long capacity;
        public long energy;

        private NetworkState(BlockPos representative, List<EnergyStorageBlockEntity> members) {
            this.representative = representative;
            this.members = List.copyOf(members);
            long cap = 0L;
            long stored = 0L;
            for (EnergyStorageBlockEntity member : members) {
                cap += member.ownCapacity();
                stored += member.energy;
            }
            this.capacity = cap;
            this.energy = stored;
        }

        public int size() {
            return members.size();
        }

        public boolean isRepresentative(EnergyStorageBlockEntity blockEntity) {
            return representative.equals(blockEntity.worldPosition);
        }
    }

    private static final Map<Level, LevelNetworkCache> NETWORK_CACHE = new WeakHashMap<>();

    private static long versionOf(Level level) {
        synchronized (NETWORK_VERSIONS) {
            return NETWORK_VERSIONS.getOrDefault(level, 0L);
        }
    }

    public static void invalidateNetwork(@Nullable Level level) {
        if (level == null || level.isClientSide) {
            return;
        }
        synchronized (NETWORK_VERSIONS) {
            NETWORK_VERSIONS.merge(level, 1L, Long::sum);
        }
    }

    private static LevelNetworkCache cacheOf(Level level) {
        synchronized (NETWORK_CACHE) {
            return NETWORK_CACHE.computeIfAbsent(level, key -> new LevelNetworkCache());
        }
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

    /** Breadth-first search over loaded storage blocks in a deterministic direction order. */
    private List<EnergyStorageBlockEntity> collectConnected(BlockPos startPos, int limit) {
        List<EnergyStorageBlockEntity> found = new ArrayList<>();
        if (level == null || limit <= 0) {
            return found;
        }
        if (!(level.getBlockEntity(startPos) instanceof EnergyStorageBlockEntity)) {
            return found;
        }
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        visited.add(startPos);
        queue.add(startPos);
        while (!queue.isEmpty() && found.size() < limit) {
            BlockPos pos = queue.poll();
            if (!(level.getBlockEntity(pos) instanceof EnergyStorageBlockEntity storage)) {
                continue;
            }
            found.add(storage);
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (!visited.add(next)) {
                    continue;
                }
                if (level.getBlockEntity(next) instanceof EnergyStorageBlockEntity) {
                    queue.add(next);
                }
            }
        }
        return found;
    }

    private NetworkState buildNetworkState() {
        if (level == null || level.isClientSide) {
            return new NetworkState(worldPosition.immutable(), List.of(this));
        }
        int maxUnits = Math.max(1, Config.STORAGE_NETWORK_MAX_UNITS.get());
        int scanLimit = Math.max(maxUnits * 8, 1024);
        List<EnergyStorageBlockEntity> component = collectConnected(worldPosition.immutable(), scanLimit);
        boolean truncatedScan = component.size() >= scanLimit;
        BlockPos repPos = worldPosition.immutable();
        for (EnergyStorageBlockEntity storage : component) {
            if (comparePos(storage.worldPosition, repPos) < 0) {
                repPos = storage.worldPosition.immutable();
            }
        }
        if (component.size() <= maxUnits && !truncatedScan) {
            return new NetworkState(repPos, component);
        }
        // More blocks than the configured limit: only the first maxUnits blocks reached from the
        // deterministic representative form the pooled network; every other block stays independent.
        List<EnergyStorageBlockEntity> limited = collectConnected(repPos, maxUnits);
        for (EnergyStorageBlockEntity storage : limited) {
            if (storage == this) {
                return new NetworkState(repPos, limited);
            }
        }
        return new NetworkState(worldPosition.immutable(), List.of(this));
    }

    /** Returns the shared cached network state for this block (rebuilding only when the version changes). */
    public NetworkState getNetworkState() {
        if (level == null || level.isClientSide) {
            return new NetworkState(worldPosition.immutable(), List.of(this));
        }
        LevelNetworkCache cache = cacheOf(level);
        long version = versionOf(level);
        if (cache.version != version) {
            cache.version = version;
            cache.byMember.clear();
        }
        BlockPos key = worldPosition.immutable();
        NetworkState cached = cache.byMember.get(key);
        if (cached != null) {
            return cached;
        }
        NetworkState built = buildNetworkState();
        for (EnergyStorageBlockEntity member : built.members) {
            cache.byMember.put(member.worldPosition.immutable(), built);
        }
        cache.byMember.put(key, built);
        return built;
    }

    /** All storage blocks in this block's pooled network (including this one). */
    public List<EnergyStorageBlockEntity> getNetwork() {
        return getNetworkState().members;
    }

    public int getLinkedCount() {
        return getNetworkState().size();
    }

    public long networkEnergy() {
        return getNetworkState().energy;
    }

    public long networkCapacity() {
        return getNetworkState().capacity;
    }

    private long receiveState(NetworkState state, long maxReceive, boolean simulate) {
        if (maxReceive <= 0) {
            return 0;
        }
        long remaining = maxReceive;
        long accepted = 0;
        for (EnergyStorageBlockEntity storage : state.members) {
            if (remaining <= 0) {
                break;
            }
            long room = storage.ownCapacity() - storage.energy;
            if (room <= 0) {
                continue;
            }
            long add = Math.min(room, remaining);
            if (add <= 0) {
                continue;
            }
            accepted += add;
            remaining -= add;
            if (!simulate) {
                storage.energy += add;
                storage.setChanged();
            }
        }
        if (!simulate && accepted > 0) {
            state.energy = SafeMath.saturatingAdd(state.energy, accepted);
        }
        return accepted;
    }

    private long receiveNetwork(long maxReceive, boolean simulate) {
        return receiveState(getNetworkState(), maxReceive, simulate);
    }

    private long extractState(NetworkState state, long maxExtract, boolean simulate) {
        if (maxExtract <= 0) {
            return 0;
        }
        long remaining = maxExtract;
        long drained = 0;
        for (EnergyStorageBlockEntity storage : state.members) {
            if (remaining <= 0) {
                break;
            }
            if (storage.energy <= 0) {
                continue;
            }
            long take = Math.min(storage.energy, remaining);
            if (take <= 0) {
                continue;
            }
            drained += take;
            remaining -= take;
            if (!simulate) {
                storage.energy -= take;
                storage.setChanged();
            }
        }
        if (!simulate && drained > 0) {
            state.energy = Math.max(0L, state.energy - drained);
        }
        return drained;
    }

    private long extractNetwork(long maxExtract, boolean simulate) {
        return extractState(getNetworkState(), maxExtract, simulate);
    }

    /** Puts energy back into the shared pool after a failed/partial push (distributes by room). */
    private long addToPoolState(NetworkState state, long amount) {
        if (amount <= 0) {
            return 0;
        }
        long remaining = amount;
        long added = 0;
        for (EnergyStorageBlockEntity storage : state.members) {
            long room = storage.ownCapacity() - storage.energy;
            if (room <= 0) {
                continue;
            }
            long put = Math.min(room, remaining);
            storage.energy += put;
            storage.setChanged();
            remaining -= put;
            added += put;
            if (remaining <= 0) {
                break;
            }
        }
        state.energy += added;
        return added;
    }

    private void clampNetworkToCapacity() {
        NetworkState state = getNetworkState();
        long total = 0;
        for (EnergyStorageBlockEntity storage : state.members) {
            long cap = storage.ownCapacity();
            if (storage.energy > cap) {
                storage.energy = cap;
                storage.setChanged();
            }
            if (storage.energy < 0) {
                storage.energy = 0;
            }
            total += storage.energy;
        }
        state.energy = total;
    }

    /** Total energy of this block's network (the GUI and capability view). */
    public long getEnergyStored() {
        return networkEnergy();
    }

    /** Energy currently held by this single block. */
    public long getOwnEnergy() {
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

    /** All six sides expose the charging slots (respecting the item channel mode per face). */
    public IItemHandler getItemHandler(@Nullable Direction side) {
        return side == null ? inventory : sidedItems[side.ordinal()];
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    private int getData(int index) {
        return switch (index) {
            case DATA_ENERGY_LOW -> GuiData.low(getEnergyStored());
            case DATA_ENERGY_HIGH -> GuiData.high(getEnergyStored());
            case DATA_CAPACITY_LOW -> GuiData.low(networkCapacity());
            case DATA_CAPACITY_HIGH -> GuiData.high(networkCapacity());
            case DATA_TRANSFER_LIMIT -> GuiData.clampInt(getTransferLimit());
            case DATA_CHARGE_RATE -> GuiData.clampInt(getChargeRatePerSlot());
            case DATA_ACTIVE -> getEnergyStored() > 0 ? 1 : 0;
            case DATA_TIER -> getTier();
            case DATA_CAPACITY_UPGRADES -> upgradeCount(UpgradeType.CAPACITY);
            case DATA_SPEED_UPGRADES -> upgradeCount(UpgradeType.SPEED);
            case DATA_TOTAL_UPGRADES -> totalUpgrades();
            case DATA_LINKED -> getLinkedCount();
            case DATA_SIDE_ENERGY -> getSideMask(SideConfig.CHANNEL_ENERGY);
            case DATA_SIDE_ITEM -> getSideMask(SideConfig.CHANNEL_ITEM);
            case DATA_OWN_ENERGY_LOW -> GuiData.low(getOwnEnergy());
            case DATA_OWN_ENERGY_HIGH -> GuiData.high(getOwnEnergy());
            case DATA_OWN_CAPACITY_LOW -> GuiData.low(ownCapacity());
            case DATA_OWN_CAPACITY_HIGH -> GuiData.high(ownCapacity());
            default -> 0;
        };
    }

    // ---------------------------------------------------------------------
    // Server tick
    // ---------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, EnergyStorageBlockEntity cell) {
        NetworkState network = cell.getNetworkState();
        boolean changed = false;
        int interval = Math.max(1, Config.NETWORK_TICK_INTERVAL.get());
        if (network.isRepresentative(cell) && (interval == 1 || Math.floorMod(level.getGameTime(), interval) == 0)) {
            // Only the deterministic representative drives pooled charging/pushing,
            // so a 256-block network does one pass per interval instead of 256 passes per tick.
            changed |= cell.chargeItems(network);
            changed |= cell.pushEnergy(level, network);
        }

        boolean active = network.energy > 0;
        if (state.getValue(EnergyStorageBlock.LIT) != active) {
            level.setBlock(pos, state.setValue(EnergyStorageBlock.LIT, active), Block.UPDATE_ALL);
        }
        if (changed) {
            for (EnergyStorageBlockEntity member : network.members) {
                member.setChanged();
            }
        }
    }

    /** Charges every rechargeable item in every network member's six slots using FE from the shared pool. */
    private boolean chargeItems(NetworkState state) {
        boolean changed = false;
        for (EnergyStorageBlockEntity storage : state.members) {
            long rate = storage.getChargeRatePerSlot();
            for (int slot = 0; slot < CHARGE_SLOTS && state.energy > 0; slot++) {
                ItemStack stack = storage.inventory.getStackInSlot(slot);
                if (stack.isEmpty()) {
                    continue;
                }
                IEnergyStorage itemStorage = stack.getCapability(Capabilities.EnergyStorage.ITEM);
                if (itemStorage == null || !itemStorage.canReceive()) {
                    continue;
                }
                int maxStored = itemStorage.getMaxEnergyStored();
                if (maxStored <= 0 || itemStorage.getEnergyStored() >= maxStored) {
                    continue;
                }
                long available = Math.min(rate, state.energy);
                if (available <= 0) {
                    break;
                }
                int offer = GuiData.clampInt(available);
                int accepted = itemStorage.receiveEnergy(offer, false);
                accepted = Math.max(0, Math.min(accepted, offer));
                if (accepted > 0) {
                    extractState(state, accepted, false);
                    // Re-set the (mutated) stack so the handler marks itself changed and clients sync.
                    storage.inventory.setStackInSlot(slot, stack);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private boolean pushEnergy(Level level, NetworkState state) {
        boolean moved = false;
        for (EnergyStorageBlockEntity storage : state.members) {
            if (state.energy <= 0) {
                break;
            }
            moved |= storage.pushOwnEnergy(level, state);
        }
        return moved;
    }

    /** This member pushes from the shared pool on its own output faces using its own transfer limit. */
    private boolean pushOwnEnergy(Level level, NetworkState state) {
        if (state.energy <= 0) {
            return false;
        }
        long budget = getTransferLimit();
        boolean moved = false;
        for (int i = 0; i < 6 && budget > 0 && state.energy > 0; i++) {
            Direction dir = Direction.from3DDataValue((outputCursor + i) % 6);
            if (!canOutput(SideConfig.CHANNEL_ENERGY, dir)) {
                continue;
            }
            BlockPos targetPos = worldPosition.relative(dir);
            BlockEntity neighbor = level.getBlockEntity(targetPos);
            if (neighbor instanceof GeneratorBlockEntity
                    || neighbor instanceof WindTurbineBlockEntity
                    || neighbor instanceof SolarPanelBlockEntity
                    || neighbor instanceof EnergyStorageBlockEntity) {
                continue; // storages link together instead of pushing into each other
            }
            long available = Math.min(budget, state.energy);

            ILongEnergyStorage longTarget = level.getCapability(ModCapabilities.LONG_ENERGY, targetPos, dir.getOpposite());
            if (longTarget != null && longTarget.canReceive()) {
                long accepted = longTarget.receiveEnergy(available, true);
                if (accepted <= 0) {
                    continue;
                }
                accepted = Math.min(accepted, available);
                long extracted = extractState(state, accepted, false);
                if (extracted <= 0) {
                    continue;
                }
                long sent = longTarget.receiveEnergy(extracted, false);
                if (sent < extracted) {
                    addToPoolState(state, extracted - sent);
                }
                if (sent > 0) {
                    budget -= sent;
                    moved = true;
                }
                continue;
            }

            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, targetPos, dir.getOpposite());
            if (target == null || !target.canReceive()) {
                continue;
            }
            int offer = GuiData.clampInt(available);
            int accepted = target.receiveEnergy(offer, true);
            if (accepted <= 0) {
                continue;
            }
            accepted = (int) Math.min((long) accepted, available);
            long extracted = extractState(state, accepted, false);
            if (extracted <= 0) {
                continue;
            }
            int sent = target.receiveEnergy(GuiData.clampInt(extracted), false);
            if (sent < extracted) {
                addToPoolState(state, extracted - sent);
            }
            if (sent > 0) {
                budget -= sent;
                moved = true;
            }
        }
        outputCursor = (outputCursor + 1) % 6;
        return moved;
    }

    // ---------------------------------------------------------------------
    // Tier upgrade, removal and drops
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
        BlockState newState = ModBlocks.energyStorage(targetTier).get().defaultBlockState()
                .setValue(EnergyStorageBlock.LIT, oldState.getValue(EnergyStorageBlock.LIT));
        CompoundTag snapshot = saveWithoutMetadata(level.registryAccess());

        upgrading = true;
        boolean placed = level.setBlock(worldPosition, newState, Block.UPDATE_ALL);
        if (!placed) {
            upgrading = false;
            return false;
        }
        BlockEntity blockEntity = level.getBlockEntity(worldPosition);
        if (blockEntity instanceof EnergyStorageBlockEntity upgraded) {
            if (upgraded != this) {
                upgraded.loadWithComponents(snapshot, level.registryAccess());
                upgraded.upgrading = false;
            } else {
                this.upgrading = false;
            }
            upgraded.setChanged();
            invalidateNetwork(level);
            level.sendBlockUpdated(worldPosition, oldState, newState, Block.UPDATE_ALL);
            level.invalidateCapabilities(worldPosition);
            return true;
        }
        return false;
    }

    /**
     * Called before this block is removed: hands this block's energy (and the whole
     * linked pool) to the remaining linked blocks so splitting a network never loses
     * charge while any block stays.
     */
    public void redistributeBeforeRemoval() {
        if (upgrading || level == null || level.isClientSide) {
            return;
        }
        List<EnergyStorageBlockEntity> network = getNetwork();
        long removedEnergy = this.energy;
        this.energy = 0;
        long left = removedEnergy;
        for (EnergyStorageBlockEntity storage : network) {
            if (storage == this) {
                continue;
            }
            long room = storage.ownCapacity() - storage.energy;
            if (room <= 0) {
                continue;
            }
            long add = Math.min(room, left);
            storage.energy += add;
            left -= add;
            storage.setChanged();
        }
        invalidateNetwork(level);
    }

    @Override
    public void recoverDismantleContents(ServerPlayer player) {
        if (level == null || level.isClientSide) {
            return;
        }
        recoveringDismantle = true;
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
        recoveringDismantle = false;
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
        tag.put("Inventory", inventory.serializeNBT(registries));
        saveSideConfig(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy = Math.max(0L, tag.getLong("Energy"));
        if (tag.contains("Inventory", Tag.TAG_COMPOUND)) {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        } else {
            inventory.deserializeNBT(registries, new CompoundTag());
        }
        loadSideConfig(tag);
        if (inventory.getSlots() != SLOT_COUNT) {
            // Old saves had only the 6 charge slots: rebuild the handler with the full size.
            ItemStackHandler resized = new ItemStackHandler(SLOT_COUNT);
            int copy = Math.min(inventory.getSlots(), CHARGE_SLOTS);
            for (int i = 0; i < copy; i++) {
                resized.setStackInSlot(i, inventory.getStackInSlot(i));
            }
            inventory.deserializeNBT(registries, resized.serializeNBT(registries));
        }
        sanitizeLoadedInventory();
        refreshUpgradeCache();
        energy = Math.max(0L, Math.min(energy, ownCapacity()));
        invalidateNetwork(level);
    }

    /** Defensive validation for charge/upgrade stacks from saves or forged BLOCK_ENTITY_DATA. */
    private void sanitizeLoadedInventory() {
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (slot < CHARGE_SLOTS) {
                if (!isChargeable(stack)) {
                    inventory.setStackInSlot(slot, ItemStack.EMPTY);
                } else if (stack.getCount() > 1) {
                    inventory.setStackInSlot(slot, stack.copyWithCount(1));
                }
            } else {
                if (!isStorageUpgrade(stack)) {
                    inventory.setStackInSlot(slot, ItemStack.EMPTY);
                } else if (stack.getCount() > UPGRADE_STACK_LIMIT) {
                    inventory.setStackInSlot(slot, stack.copyWithCount(UPGRADE_STACK_LIMIT));
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Menu provider
    // ---------------------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.translatable(getTier() == 1 ? "block.mytime.energy_storage" : "block.mytime.energy_storage_tier" + getTier());
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new EnergyStorageMenu(containerId, playerInventory, this);
    }

    public boolean stillValid(Player player) {
        if (level == null || level.getBlockEntity(worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 64.0;
    }

    // ---------------------------------------------------------------------
    // Capabilities
    // ---------------------------------------------------------------------

    public ILongEnergyStorage getLongEnergyStorage(@Nullable Direction side) {
        return side == null ? longEnergyStorage : sidedLongEnergy[side.ordinal()];
    }

    private final class LongStorageEnergyStorage implements ILongEnergyStorage {
        @Nullable
        private final Direction side;

        private LongStorageEnergyStorage(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public long getEnergyStored() {
            return networkEnergy();
        }

        @Override
        public long getMaxEnergyStored() {
            return networkCapacity();
        }

        @Override
        public long receiveEnergy(long maxReceive, boolean simulate) {
            if (!canReceive()) {
                return 0;
            }
            return receiveNetwork(Math.min(maxReceive, getTransferLimit()), simulate);
        }

        @Override
        public long extractEnergy(long maxExtract, boolean simulate) {
            if (!canExtract()) {
                return 0;
            }
            return extractNetwork(Math.min(maxExtract, getTransferLimit()), simulate);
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

    private final class StorageEnergyStorage implements IEnergyStorage {
        @Nullable
        private final Direction side;

        private StorageEnergyStorage() {
            this.side = null;
        }

        private StorageEnergyStorage(Direction side) {
            this.side = side;
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            if (!canReceive()) {
                return 0;
            }
            long limit = Math.min((long) Math.max(0, maxReceive), getTransferLimit());
            return GuiData.clampInt(receiveNetwork(limit, simulate));
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            if (!canExtract()) {
                return 0;
            }
            long limit = Math.min((long) Math.max(0, maxExtract), getTransferLimit());
            return GuiData.clampInt(extractNetwork(limit, simulate));
        }

        @Override
        public int getEnergyStored() {
            return GuiData.clampInt(EnergyStorageBlockEntity.this.getEnergyStored());
        }

        @Override
        public int getMaxEnergyStored() {
            return GuiData.clampInt(EnergyStorageBlockEntity.this.networkCapacity());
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

    private final class SidedChargeItemHandler implements IItemHandler {
        private final Direction side;

        private SidedChargeItemHandler(Direction side) {
            this.side = side;
        }

        @Override
        public int getSlots() {
            return CHARGE_SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!canInput(SideConfig.CHANNEL_ITEM, side)) {
                return stack;
            }
            return inventory.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!canOutput(SideConfig.CHANNEL_ITEM, side)) {
                return ItemStack.EMPTY;
            }
            return inventory.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return canInput(SideConfig.CHANNEL_ITEM, side) && inventory.isItemValid(slot, stack);
        }
    }

    private final class ChargeItemHandler extends ItemStackHandler {
        private ChargeItemHandler() {
            super(SLOT_COUNT);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot < CHARGE_SLOTS) {
                return isChargeable(stack);
            }
            return isStorageUpgrade(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot < CHARGE_SLOTS ? 1 : UPGRADE_STACK_LIMIT;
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
            if (recoveringDismantle) {
                return;
            }
            if (slot >= UPGRADE_START) {
                refreshUpgradeCache();
                if (level != null && !level.isClientSide) {
                    invalidateNetwork(level);
                }
                clampNetworkToCapacity();
            }
            if (level != null && !level.isClientSide) {
                setChanged();
            }
        }
    }

    public static boolean isChargeable(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        IEnergyStorage storage = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        return storage != null && storage.canReceive() && storage.getMaxEnergyStored() > 0;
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
