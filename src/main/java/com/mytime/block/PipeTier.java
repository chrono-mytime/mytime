package com.mytime.block;

/** Five duct/pipe tiers; throughput is per tick and covers every channel at once. */
public enum PipeTier {
    T1(1, 20_000L, 8, 1_000, 1_000),
    T2(2, 200_000L, 16, 4_000, 4_000),
    T3(3, 2_000_000L, 64, 16_000, 16_000),
    T4(4, 20_000_000L, 256, 64_000, 64_000),
    T5(5, Long.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);

    private final int tier;
    private final long energyPerTick;
    private final int itemsPerTick;
    private final int fluidPerTick;
    private final int chemicalPerTick;

    PipeTier(int tier, long energyPerTick, int itemsPerTick, int fluidPerTick, int chemicalPerTick) {
        this.tier = tier;
        this.energyPerTick = energyPerTick;
        this.itemsPerTick = itemsPerTick;
        this.fluidPerTick = fluidPerTick;
        this.chemicalPerTick = chemicalPerTick;
    }

    public int tier() {
        return tier;
    }

    public long energyPerTick() {
        return energyPerTick;
    }

    public int itemsPerTick() {
        return itemsPerTick;
    }

    public int fluidPerTick() {
        return fluidPerTick;
    }

    public int chemicalPerTick() {
        return chemicalPerTick;
    }

    public static PipeTier byTier(int tier) {
        return switch (tier) {
            case 1 -> T1;
            case 2 -> T2;
            case 3 -> T3;
            case 4 -> T4;
            case 5 -> T5;
            default -> throw new IllegalArgumentException("Pipe tier must be 1..5, got " + tier);
        };
    }
}
