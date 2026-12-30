package com.mytime.block;

/**
 * Five generator tiers shared by the fuel generators and the wind turbines.
 *
 * <p>Fuel generators: Tier 1 produces 1,000,000 FE per 20 ticks (50,000 FE/t); every
 * following tier doubles generation and base capacity.</p>
 *
 * <p>Wind turbines: Tier 1 produces up to 25,000 FE/t at a wind factor of 1.0 (half of
 * the fuel generator of the same tier); every following tier doubles it. The actual
 * output is multiplied by the wind factor (height + weather + open sky).</p>
 */
public enum GeneratorTier {
    T1(1, 1_000_000, 5_000_000),
    T2(2, 2_000_000, 10_000_000),
    T3(3, 4_000_000, 20_000_000),
    T4(4, 8_000_000, 40_000_000),
    T5(5, 16_000_000, 80_000_000);

    private final int tier;
    private final int energyPerSecond;
    private final int baseCapacity;

    GeneratorTier(int tier, int energyPerSecond, int baseCapacity) {
        this.tier = tier;
        this.energyPerSecond = energyPerSecond;
        this.baseCapacity = baseCapacity;
    }

    public int tier() {
        return tier;
    }

    /** FE produced each tick at this tier (fuel generator). Always an integer. */
    public int generationPerTick() {
        return energyPerSecond / 20;
    }

    /** Base wind turbine output each tick at wind factor 1.0 (half of the fuel generator). */
    public int windBasePerTick() {
        return energyPerSecond / 40;
    }

    /** Base solar panel output each tick at full sun (clear noon): one fifth of the fuel generator. */
    public int solarBasePerTick() {
        return energyPerSecond / 100;
    }

    /** FE produced each 20 ticks (one second) at this tier. */
    public int energyPerSecond() {
        return energyPerSecond;
    }

    public int baseCapacity() {
        return baseCapacity;
    }

    public static GeneratorTier byTier(int tier) {
        return switch (tier) {
            case 1 -> T1;
            case 2 -> T2;
            case 3 -> T3;
            case 4 -> T4;
            case 5 -> T5;
            default -> throw new IllegalArgumentException("Generator tier must be 1..5, got " + tier);
        };
    }
}