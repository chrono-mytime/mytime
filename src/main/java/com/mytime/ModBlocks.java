package com.mytime;

import com.mytime.block.EnergyStorageBlock;
import com.mytime.block.GeneratorBlock;
import com.mytime.block.PipeBlock;
import com.mytime.block.SolarPanelBlock;
import com.mytime.block.WindTurbineBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MyTimeMod.MOD_ID);

    public static final DeferredBlock<GeneratorBlock> GENERATOR_T1 = registerGenerator(1);
    public static final DeferredBlock<GeneratorBlock> GENERATOR_T2 = registerGenerator(2);
    public static final DeferredBlock<GeneratorBlock> GENERATOR_T3 = registerGenerator(3);
    public static final DeferredBlock<GeneratorBlock> GENERATOR_T4 = registerGenerator(4);
    public static final DeferredBlock<GeneratorBlock> GENERATOR_T5 = registerGenerator(5);

    public static final DeferredBlock<WindTurbineBlock> WIND_TURBINE_T1 = registerWindTurbine(1);
    public static final DeferredBlock<WindTurbineBlock> WIND_TURBINE_T2 = registerWindTurbine(2);
    public static final DeferredBlock<WindTurbineBlock> WIND_TURBINE_T3 = registerWindTurbine(3);
    public static final DeferredBlock<WindTurbineBlock> WIND_TURBINE_T4 = registerWindTurbine(4);
    public static final DeferredBlock<WindTurbineBlock> WIND_TURBINE_T5 = registerWindTurbine(5);

    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL_T1 = registerSolarPanel(1);
    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL_T2 = registerSolarPanel(2);
    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL_T3 = registerSolarPanel(3);
    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL_T4 = registerSolarPanel(4);
    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL_T5 = registerSolarPanel(5);

    /** Tier 1 keeps the original block id so existing worlds keep working. */
    public static final DeferredBlock<EnergyStorageBlock> ENERGY_STORAGE = registerEnergyStorage(1, "energy_storage");
    public static final DeferredBlock<EnergyStorageBlock> ENERGY_STORAGE_T2 = registerEnergyStorage(2, "energy_storage_tier2");
    public static final DeferredBlock<EnergyStorageBlock> ENERGY_STORAGE_T3 = registerEnergyStorage(3, "energy_storage_tier3");
    public static final DeferredBlock<EnergyStorageBlock> ENERGY_STORAGE_T4 = registerEnergyStorage(4, "energy_storage_tier4");
    public static final DeferredBlock<EnergyStorageBlock> ENERGY_STORAGE_T5 = registerEnergyStorage(5, "energy_storage_tier5");

    public static final DeferredBlock<PipeBlock> PIPE_T1 = registerPipe(1);
    public static final DeferredBlock<PipeBlock> PIPE_T2 = registerPipe(2);
    public static final DeferredBlock<PipeBlock> PIPE_T3 = registerPipe(3);
    public static final DeferredBlock<PipeBlock> PIPE_T4 = registerPipe(4);
    public static final DeferredBlock<PipeBlock> PIPE_T5 = registerPipe(5);

    private ModBlocks() {
    }

    private static DeferredBlock<PipeBlock> registerPipe(int tier) {
        return BLOCKS.register("pipe_tier" + tier, () -> new PipeBlock(tier, BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(2.0F, 6.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .noOcclusion()));
    }

    public static DeferredBlock<PipeBlock> pipe(int tier) {
        return switch (tier) {
            case 1 -> PIPE_T1;
            case 2 -> PIPE_T2;
            case 3 -> PIPE_T3;
            case 4 -> PIPE_T4;
            case 5 -> PIPE_T5;
            default -> throw new IllegalArgumentException("Pipe tier must be 1..5, got " + tier);
        };
    }

    private static DeferredBlock<GeneratorBlock> registerGenerator(int tier) {
        return BLOCKS.register("generator_tier" + tier, () -> new GeneratorBlock(tier, generatorProperties()));
    }

    private static DeferredBlock<WindTurbineBlock> registerWindTurbine(int tier) {
        return BLOCKS.register("wind_turbine_tier" + tier, () -> new WindTurbineBlock(tier, windTurbineProperties()));
    }

    /**
     * Wind turbines use a small non-cube model (tower + nacelle + outside rotor), so the block
     * must not occlude: otherwise faces of adjacent blocks touching it get culled, creating
     * see-through holes around the turbine.
     */
    private static BlockBehaviour.Properties windTurbineProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.5F, 8.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .noOcclusion()
                .lightLevel(state -> state.getValue(WindTurbineBlock.LIT) ? 13 : 0);
    }

    private static DeferredBlock<SolarPanelBlock> registerSolarPanel(int tier) {
        return BLOCKS.register("solar_panel_tier" + tier, () -> new SolarPanelBlock(tier, generatorProperties()));
    }

    private static DeferredBlock<EnergyStorageBlock> registerEnergyStorage(int tier, String name) {
        return BLOCKS.register(name, () -> new EnergyStorageBlock(tier, BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.5F, 8.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .lightLevel(state -> state.getValue(EnergyStorageBlock.LIT) ? 11 : 0)));
    }

    private static BlockBehaviour.Properties generatorProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.5F, 8.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .lightLevel(state -> state.getValue(GeneratorBlock.LIT) ? 13 : 0);
    }

    public static DeferredBlock<GeneratorBlock> generator(int tier) {
        return switch (tier) {
            case 1 -> GENERATOR_T1;
            case 2 -> GENERATOR_T2;
            case 3 -> GENERATOR_T3;
            case 4 -> GENERATOR_T4;
            case 5 -> GENERATOR_T5;
            default -> throw new IllegalArgumentException("Generator tier must be 1..5, got " + tier);
        };
    }

    public static DeferredBlock<WindTurbineBlock> windTurbine(int tier) {
        return switch (tier) {
            case 1 -> WIND_TURBINE_T1;
            case 2 -> WIND_TURBINE_T2;
            case 3 -> WIND_TURBINE_T3;
            case 4 -> WIND_TURBINE_T4;
            case 5 -> WIND_TURBINE_T5;
            default -> throw new IllegalArgumentException("Wind turbine tier must be 1..5, got " + tier);
        };
    }

    public static DeferredBlock<SolarPanelBlock> solarPanel(int tier) {
        return switch (tier) {
            case 1 -> SOLAR_PANEL_T1;
            case 2 -> SOLAR_PANEL_T2;
            case 3 -> SOLAR_PANEL_T3;
            case 4 -> SOLAR_PANEL_T4;
            case 5 -> SOLAR_PANEL_T5;
            default -> throw new IllegalArgumentException("Solar panel tier must be 1..5, got " + tier);
        };
    }

    public static DeferredBlock<EnergyStorageBlock> energyStorage(int tier) {
        return switch (tier) {
            case 1 -> ENERGY_STORAGE;
            case 2 -> ENERGY_STORAGE_T2;
            case 3 -> ENERGY_STORAGE_T3;
            case 4 -> ENERGY_STORAGE_T4;
            case 5 -> ENERGY_STORAGE_T5;
            default -> throw new IllegalArgumentException("Energy storage tier must be 1..5, got " + tier);
        };
    }
}