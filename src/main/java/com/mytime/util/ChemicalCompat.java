package com.mytime.util;

import com.mytime.block.PipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Optional, reflection-based chemical channel bridge (for Mekanism-style chemical handlers).
 * When no compatible chemical mod is loaded this is a no-op; failures are caught so the
 * duct's energy/item/fluid channels keep working. See {@link MekanismChemicalTransfer}.
 */
public final class ChemicalCompat {
    private ChemicalCompat() {
    }

    public static boolean canConnect(Level level, BlockPos neighborPos, Direction side) {
        try {
            return MekanismChemicalTransfer.hasChemicalHandler(level, neighborPos, side);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @FunctionalInterface
    public interface OutputOrderer {
        List<PipeBlockEntity.Endpoint> order(PipeBlockEntity.Endpoint input, List<PipeBlockEntity.Endpoint> outputs);
    }

    public static void transfer(Level level, List<PipeBlockEntity.Endpoint> inputs,
                                List<PipeBlockEntity.Endpoint> outputs, long limit) {
        transfer(level, inputs, outputs, limit, null);
    }

    public static void transfer(Level level, List<PipeBlockEntity.Endpoint> inputs,
                                List<PipeBlockEntity.Endpoint> outputs, long limit, OutputOrderer orderer) {
        try {
            MekanismChemicalTransfer.transfer(level, inputs, outputs, limit, orderer);
        } catch (Throwable ignored) {
            // Chemical mod absent or API changed: chemical channel stays inactive.
        }
    }
}
