package com.mytime;

import com.mytime.energy.ILongEnergyStorage;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

public final class ModCapabilities {
    /**
     * Internal 64-bit energy capability (My Time machines prefer it when pushing energy),
     * so multi-billion FE pools and transfers are not truncated to int.
     */
    public static final BlockCapability<ILongEnergyStorage, Direction> LONG_ENERGY =
            BlockCapability.createSided(ResourceLocation.fromNamespaceAndPath(MyTimeMod.MOD_ID, "long_energy"),
                    ILongEnergyStorage.class);

    private ModCapabilities() {
    }

    public static void register(RegisterCapabilitiesEvent event) {
        // Fuel generators: per-face energy/item/fluid capabilities (each face obeys the GUI side config).
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.GENERATOR.get(),
                (blockEntity, side) -> blockEntity.getEnergyStorage(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.GENERATOR.get(),
                (blockEntity, side) -> blockEntity.getAutomationItemHandler(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.GENERATOR.get(),
                (blockEntity, side) -> blockEntity.getFluidHandler(side));
        event.registerBlockEntity(LONG_ENERGY, ModBlockEntities.GENERATOR.get(),
                (blockEntity, side) -> blockEntity.getLongEnergyStorage(side));

        // Wind turbines: per-face energy capability.
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.WIND_TURBINE.get(),
                (blockEntity, side) -> blockEntity.getEnergyStorage(side));
        event.registerBlockEntity(LONG_ENERGY, ModBlockEntities.WIND_TURBINE.get(),
                (blockEntity, side) -> blockEntity.getLongEnergyStorage(side));

        // Solar panels: per-face energy capability.
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.SOLAR_PANEL.get(),
                (blockEntity, side) -> blockEntity.getEnergyStorage(side));
        event.registerBlockEntity(LONG_ENERGY, ModBlockEntities.SOLAR_PANEL.get(),
                (blockEntity, side) -> blockEntity.getLongEnergyStorage(side));

        // Energy storage: per-face energy and charging-slot item capability.
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.ENERGY_STORAGE.get(),
                (blockEntity, side) -> blockEntity.getEnergyStorage(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.ENERGY_STORAGE.get(),
                (blockEntity, side) -> blockEntity.getItemHandler(side));
        event.registerBlockEntity(LONG_ENERGY, ModBlockEntities.ENERGY_STORAGE.get(),
                (blockEntity, side) -> blockEntity.getLongEnergyStorage(side));
    }
}