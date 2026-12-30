package com.mytime.block;

/**
 * Five energy-storage tiers. Capacity, transfer limit and per-slot charge rate all
 * double per tier.
 */
public enum EnergyStorageTier {
    T1(1, 1_000_000_000L, 1_000_000L, 100_000L),
    T2(2, 2_000_000_000L, 2_000_000L, 200_000L),
    T3(3, 4_000_000_000L, 4_000_000L, 400_000L),
    T4(4, 8_000_000_000L, 8_000_000L, 800_000L),
    T5(5, 16_000_000_000L, 16_000_000L, 1_600_000L);

    private final int tier;
    private final long baseCapacity;
    private final long baseTransferLimit;
    private final long baseChargeRatePerSlot;

    EnergyStorageTier(int tier, long baseCapacity, long baseTransferLimit, long baseChargeRatePerSlot) {
        this.tier = tier;
        this.baseCapacity = baseCapacity;
        this.baseTransferLimit = baseTransferLimit;
        this.baseChargeRatePerSlot = baseChargeRatePerSlot;
    }

    public int tier() {
        return tier;
    }

    public long baseCapacity() {
        return baseCapacity;
    }

    public long baseTransferLimit() {
        return baseTransferLimit;
    }

    public long baseChargeRatePerSlot() {
        return baseChargeRatePerSlot;
    }

    public static EnergyStorageTier byTier(int tier) {
        return switch (tier) {
            case 1 -> T1;
            case 2 -> T2;
            case 3 -> T3;
            case 4 -> T4;
            case 5 -> T5;
            default -> throw new IllegalArgumentException("Storage tier must be 1..5, got " + tier);
        };
    }
}