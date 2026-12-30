package com.mytime.util;

import com.mytime.Config;
import com.mytime.MyTimeMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

public final class GeneratorFuels {
    /** Default burn ticks per 1 mB of liquid fuel (configurable via common config). */
    public static final double LIQUID_FUEL_TICKS_PER_MB = 20.0;

    /** Current burn ticks per 1 mB of liquid fuel from the common config. */
    public static double liquidTicksPerMb() {
        return Config.LIQUID_FUEL_TICKS_PER_MB.get();
    }

    public static final TagKey<Fluid> LIQUID_FUEL_TAG =
            TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath(MyTimeMod.MOD_ID, "liquid_fuel"));
    public static final TagKey<Fluid> COMMON_FUEL_TAG =
            TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "fuels"));

    private GeneratorFuels() {
    }

    /**
     * Uses the same burn-time lookup as the vanilla furnace. In NeoForge 1.21.1 this queries
     * Item#getBurnTime and the NeoForge fuel event hook, so vanilla fuels and fuels added by other
     * mods (for example via getBurnTime overrides or the fuel event) both work.
     */
    public static boolean isFuel(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.getBurnTime(null) > 0;
    }

    public static int burnTime(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        return Math.max(0, stack.getBurnTime(null));
    }

    /**
     * Liquid fuel lookup: vanilla lava (and flowing lava), anything in
     * {@code #mytime:liquid_fuel}, and anything in the common {@code #c:fuels} fluid tag.
     */
    public static boolean isLiquidFuel(FluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(FluidTags.LAVA) || stack.is(LIQUID_FUEL_TAG) || stack.is(COMMON_FUEL_TAG);
    }
}