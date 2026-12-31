package com.mytime;

import com.mytime.block.EnergyStorageBlockEntity;
import com.mytime.block.GeneratorBlockEntity;
import com.mytime.block.PipeBlockEntity;
import com.mytime.block.SolarPanelBlockEntity;
import com.mytime.block.WindTurbineBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MyTimeMod.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GeneratorBlockEntity>> GENERATOR =
            BLOCK_ENTITIES.register("generator", () -> BlockEntityType.Builder.of(
                    GeneratorBlockEntity::new,
                    ModBlocks.GENERATOR_T1.get(),
                    ModBlocks.GENERATOR_T2.get(),
                    ModBlocks.GENERATOR_T3.get(),
                    ModBlocks.GENERATOR_T4.get(),
                    ModBlocks.GENERATOR_T5.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WindTurbineBlockEntity>> WIND_TURBINE =
            BLOCK_ENTITIES.register("wind_turbine", () -> BlockEntityType.Builder.of(
                    WindTurbineBlockEntity::new,
                    ModBlocks.WIND_TURBINE_T1.get(),
                    ModBlocks.WIND_TURBINE_T2.get(),
                    ModBlocks.WIND_TURBINE_T3.get(),
                    ModBlocks.WIND_TURBINE_T4.get(),
                    ModBlocks.WIND_TURBINE_T5.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL =
            BLOCK_ENTITIES.register("solar_panel", () -> BlockEntityType.Builder.of(
                    SolarPanelBlockEntity::new,
                    ModBlocks.SOLAR_PANEL_T1.get(),
                    ModBlocks.SOLAR_PANEL_T2.get(),
                    ModBlocks.SOLAR_PANEL_T3.get(),
                    ModBlocks.SOLAR_PANEL_T4.get(),
                    ModBlocks.SOLAR_PANEL_T5.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnergyStorageBlockEntity>> ENERGY_STORAGE =
            BLOCK_ENTITIES.register("energy_storage", () -> BlockEntityType.Builder.of(
                    EnergyStorageBlockEntity::new,
                    ModBlocks.ENERGY_STORAGE.get(),
                    ModBlocks.ENERGY_STORAGE_T2.get(),
                    ModBlocks.ENERGY_STORAGE_T3.get(),
                    ModBlocks.ENERGY_STORAGE_T4.get(),
                    ModBlocks.ENERGY_STORAGE_T5.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PipeBlockEntity>> PIPE =
            BLOCK_ENTITIES.register("pipe", () -> BlockEntityType.Builder.of(
                    PipeBlockEntity::new,
                    ModBlocks.PIPE_T1.get(),
                    ModBlocks.PIPE_T2.get(),
                    ModBlocks.PIPE_T3.get(),
                    ModBlocks.PIPE_T4.get(),
                    ModBlocks.PIPE_T5.get()
            ).build(null));

    private ModBlockEntities() {
    }
}