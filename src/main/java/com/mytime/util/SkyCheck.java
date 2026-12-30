package com.mytime.util;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Shared open-sky check for wind turbines and solar panels.
 *
 * <p>A column is "open" when every block above the machine is sky-transparent.
 * Sky-transparent blocks are: air, barriers, glass / stained glass ({@code #minecraft:impermeable}),
 * leaves ({@code #minecraft:leaves}), and any block containing a fluid. Everything else
 * (stone, dirt, planks, slabs, ...) blocks wind and sunlight.</p>
 *
 * <p>Performance: the heightmap gives an O(1) fast path when nothing is above the machine
 * (the normal case for a rooftop/surface placement). Only when something is above do we
 * walk the column, and callers cache the result (re-checked on neighbor changes and on a
 * periodic timer).</p>
 */
public final class SkyCheck {
    private SkyCheck() {
    }

    public static boolean isSkyTransparent(BlockState state) {
        if (state.isAir()) {
            return true;
        }
        if (state.is(Blocks.BARRIER)) {
            return true;
        }
        if (state.is(BlockTags.IMPERMEABLE)) {
            return true;
        }
        if (state.is(BlockTags.LEAVES)) {
            return true;
        }
        return !state.getFluidState().isEmpty();
    }

    public static boolean hasOpenSky(Level level, BlockPos pos) {
        int x = pos.getX();
        int z = pos.getZ();
        int firstFreeY = pos.getY() + 1;
        // Fast path: nothing motion-blocking above the machine at all.
        if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) <= firstFreeY) {
            return true;
        }
        int top = level.getMaxBuildHeight();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = firstFreeY; y < top; y++) {
            cursor.set(x, y, z);
            BlockState state = level.getBlockState(cursor);
            if (!isSkyTransparent(state)) {
                return false;
            }
        }
        return true;
    }
}