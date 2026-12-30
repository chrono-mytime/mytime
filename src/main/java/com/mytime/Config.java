package com.mytime;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common (server-side) configuration for balance and performance tuning.
 *
 * <p>All values are read dynamically, so editing {@code config/mytime-common.toml}
 * (and reloading the server) changes behavior without recompiling the mod.</p>
 */
public final class Config {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.DoubleValue GENERATOR_OUTPUT_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue WIND_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue SOLAR_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue LIQUID_FUEL_TICKS_PER_MB;
    public static final ModConfigSpec.IntValue SPEED_EXPONENT_CAP;
    public static final ModConfigSpec.IntValue AUTO_IO_MAX_ITEMS_PER_CYCLE;
    public static final ModConfigSpec.IntValue AUTO_IO_MAX_FLUID_PER_CYCLE;
    public static final ModConfigSpec.IntValue SKY_CHECK_INTERVAL_TICKS;
    public static final ModConfigSpec.IntValue STORAGE_NETWORK_MAX_UNITS;
    public static final ModConfigSpec.IntValue NETWORK_TICK_INTERVAL;
    public static final ModConfigSpec.LongValue MAX_GENERATED_FE_PER_TICK;
    public static final ModConfigSpec.BooleanValue WRENCH_REQUIRE_SNEAK;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("Balance settings for My Time machines").push("balance");
        GENERATOR_OUTPUT_MULTIPLIER = builder
                .comment("Multiplier applied to fuel generator output (default 1.0)")
                .defineInRange("generatorOutputMultiplier", 1.0D, 0.0D, 1000.0D);
        WIND_MULTIPLIER = builder
                .comment("Multiplier applied to wind turbine output (default 1.0)")
                .defineInRange("windMultiplier", 1.0D, 0.0D, 1000.0D);
        SOLAR_MULTIPLIER = builder
                .comment("Multiplier applied to solar panel output (default 1.0)")
                .defineInRange("solarMultiplier", 1.0D, 0.0D, 1000.0D);
        LIQUID_FUEL_TICKS_PER_MB = builder
                .comment("Base burn ticks per 1 mB of liquid fuel before efficiency upgrades (default 20, lava bucket = 20,000 ticks)")
                .defineInRange("liquidFuelTicksPerMb", 20.0D, 0.01D, 100000.0D);
        SPEED_EXPONENT_CAP = builder
                .comment("Maximum exponent N of the 2^N speed multiplier (0..60; 60 keeps doubles finite)")
                .defineInRange("upgradeSpeedExponentCap", 60, 0, 60);
        MAX_GENERATED_FE_PER_TICK = builder
                .comment("Hard upper bound for FE generated per tick by any My Time generator (saturating, default Long.MAX_VALUE = effectively unlimited)")
                .defineInRange("maxGeneratedFePerTick", Long.MAX_VALUE, 0L, Long.MAX_VALUE);
        builder.pop();
        builder.comment("Performance / safety limits").push("performance");
        AUTO_IO_MAX_ITEMS_PER_CYCLE = builder
                .comment("Maximum number of items moved per auto I/O cycle (even with many I/O upgrades)")
                .defineInRange("autoIoMaxItemsPerCycle", 64, 1, 10000);
        AUTO_IO_MAX_FLUID_PER_CYCLE = builder
                .comment("Maximum mB of liquid fuel pulled per auto I/O cycle (even with many I/O upgrades)")
                .defineInRange("autoIoMaxFluidPerCycle", 8000, 1, 1000000);
        SKY_CHECK_INTERVAL_TICKS = builder
                .comment("Fallback re-check interval (ticks) for wind/solar open-sky cache; neighbor changes invalidate immediately")
                .defineInRange("skyCheckIntervalTicks", 40, 1, 1200);
        STORAGE_NETWORK_MAX_UNITS = builder
                .comment("Maximum number of adjacent energy storages pooled into one network (extras stay independent)")
                .defineInRange("storageNetworkMaxUnits", 256, 1, 4096);
        NETWORK_TICK_INTERVAL = builder
                .comment("Ticks between pooled charge/push passes run by a storage network representative (default 1; higher values reduce load)")
                .defineInRange("networkTickInterval", 1, 1, 20);
        builder.pop();
        builder.comment("Wrench dismantling behaviour").push("wrench");
        WRENCH_REQUIRE_SNEAK = builder
                .comment("If true, wrench dismantling only happens while sneaking (normal right-click then opens the machine GUI)")
                .define("requireSneak", false);
        builder.pop();
        SPEC = builder.build();
    }

    private Config() {
    }
}