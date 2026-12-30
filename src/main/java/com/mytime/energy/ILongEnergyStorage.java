package com.mytime.energy;

/**
 * Internal 64-bit energy capability used between My Time machines so capacities and
 * transfer limits above {@link Integer#MAX_VALUE} work without truncation. External FE
 * consumers still use the standard NeoForge {@code IEnergyStorage} capability, which is
 * clamped to the int range by design.
 */
public interface ILongEnergyStorage {
    long getEnergyStored();

    long getMaxEnergyStored();

    long receiveEnergy(long maxReceive, boolean simulate);

    long extractEnergy(long maxExtract, boolean simulate);

    boolean canExtract();

    boolean canReceive();
}