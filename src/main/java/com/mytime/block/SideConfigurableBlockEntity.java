package com.mytime.block;

import com.mytime.util.SideConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Base class for every machine that has per-face input/output settings.
 *
 * <p>The mask array always has {@link SideConfig#CHANNEL_COUNT} entries. Machines that
 * do not expose a channel simply never show a tab for it.</p>
 */
public abstract class SideConfigurableBlockEntity extends BlockEntity implements MenuProvider {
    protected final int[] sideMasks = new int[SideConfig.CHANNEL_COUNT];

    protected SideConfigurableBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        resetSideMasks();
    }

    protected void resetSideMasks() {
        for (int i = 0; i < sideMasks.length; i++) {
            sideMasks[i] = defaultSideMask(i);
        }
    }

    /**
     * Default mode mask for a channel before any player configuration or saved NBT.
     * Pure generators override this so energy defaults to output-only.
     */
    protected int defaultSideMask(int channel) {
        return SideConfig.ALL_BOTH_MASK;
    }

    /** Whether this machine actually exposes a channel (rejects forged side-config packets for unused channels). */
    public boolean supportsChannel(int channel) {
        return channel >= 0 && channel < SideConfig.CHANNEL_COUNT;
    }

    public int getSideMask(int channel) {
        return sideMasks[channel];
    }

    public int getSideMode(int channel, @Nullable Direction side) {
        if (side == null) {
            return SideConfig.MODE_BOTH;
        }
        return SideConfig.getMode(sideMasks[channel], side);
    }

    public boolean canInput(int channel, @Nullable Direction side) {
        return SideConfig.canInput(getSideMode(channel, side));
    }

    public boolean canOutput(int channel, @Nullable Direction side) {
        return SideConfig.canOutput(getSideMode(channel, side));
    }

    /** Handles a side-config button id sent from the screen. */
    public boolean handleSideButton(int buttonId) {
        if (!SideConfig.isSideButton(buttonId)) {
            return false;
        }
        int channel = SideConfig.buttonChannel(buttonId);
        Direction side = SideConfig.buttonSide(buttonId);
        if (!supportsChannel(channel)) {
            return false;
        }
        int next = SideConfig.cycle(SideConfig.getMode(sideMasks[channel], side));
        sideMasks[channel] = SideConfig.withMode(sideMasks[channel], side, next);
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
        onSideConfigChanged(channel, side);
        return true;
    }

    protected void onSideConfigChanged(int channel, Direction side) {
    }

    protected void saveSideConfig(CompoundTag tag) {
        tag.putIntArray("SideMasks", sideMasks.clone());
    }

    protected void loadSideConfig(CompoundTag tag) {
        resetSideMasks();
        if (tag.contains("SideMasks")) {
            int[] stored = tag.getIntArray("SideMasks");
            for (int i = 0; i < sideMasks.length && i < stored.length; i++) {
                sideMasks[i] = stored[i] & SideConfig.ALL_BOTH_MASK;
            }
        }
    }
}