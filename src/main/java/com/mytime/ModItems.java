package com.mytime;

import com.mytime.block.EnergyStorageTier;
import com.mytime.block.GeneratorTier;
import com.mytime.item.DistributionCardItem;
import com.mytime.item.EnergyStorageBlockItem;
import com.mytime.item.FilterCardItem;
import com.mytime.item.PipeBlockItem;
import com.mytime.block.PipeTier;
import com.mytime.item.GeneratorBlockItem;
import com.mytime.item.TierUpgradeItem;
import com.mytime.item.UpgradeItem;
import com.mytime.item.UpgradeType;
import com.mytime.item.SolarPanelBlockItem;
import com.mytime.item.WindTurbineBlockItem;
import com.mytime.item.WrenchItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MyTimeMod.MOD_ID);

    public static final DeferredItem<GeneratorBlockItem> GENERATOR_T1 = ITEMS.register("generator_tier1",
            () -> new GeneratorBlockItem(ModBlocks.GENERATOR_T1.get(), GeneratorTier.T1, new Item.Properties()));
    public static final DeferredItem<GeneratorBlockItem> GENERATOR_T2 = ITEMS.register("generator_tier2",
            () -> new GeneratorBlockItem(ModBlocks.GENERATOR_T2.get(), GeneratorTier.T2, new Item.Properties()));
    public static final DeferredItem<GeneratorBlockItem> GENERATOR_T3 = ITEMS.register("generator_tier3",
            () -> new GeneratorBlockItem(ModBlocks.GENERATOR_T3.get(), GeneratorTier.T3, new Item.Properties()));
    public static final DeferredItem<GeneratorBlockItem> GENERATOR_T4 = ITEMS.register("generator_tier4",
            () -> new GeneratorBlockItem(ModBlocks.GENERATOR_T4.get(), GeneratorTier.T4, new Item.Properties()));
    public static final DeferredItem<GeneratorBlockItem> GENERATOR_T5 = ITEMS.register("generator_tier5",
            () -> new GeneratorBlockItem(ModBlocks.GENERATOR_T5.get(), GeneratorTier.T5, new Item.Properties()));

    public static final DeferredItem<WindTurbineBlockItem> WIND_TURBINE_T1 = ITEMS.register("wind_turbine_tier1",
            () -> new WindTurbineBlockItem(ModBlocks.WIND_TURBINE_T1.get(), GeneratorTier.T1, new Item.Properties()));
    public static final DeferredItem<WindTurbineBlockItem> WIND_TURBINE_T2 = ITEMS.register("wind_turbine_tier2",
            () -> new WindTurbineBlockItem(ModBlocks.WIND_TURBINE_T2.get(), GeneratorTier.T2, new Item.Properties()));
    public static final DeferredItem<WindTurbineBlockItem> WIND_TURBINE_T3 = ITEMS.register("wind_turbine_tier3",
            () -> new WindTurbineBlockItem(ModBlocks.WIND_TURBINE_T3.get(), GeneratorTier.T3, new Item.Properties()));
    public static final DeferredItem<WindTurbineBlockItem> WIND_TURBINE_T4 = ITEMS.register("wind_turbine_tier4",
            () -> new WindTurbineBlockItem(ModBlocks.WIND_TURBINE_T4.get(), GeneratorTier.T4, new Item.Properties()));
    public static final DeferredItem<WindTurbineBlockItem> WIND_TURBINE_T5 = ITEMS.register("wind_turbine_tier5",
            () -> new WindTurbineBlockItem(ModBlocks.WIND_TURBINE_T5.get(), GeneratorTier.T5, new Item.Properties()));

    public static final DeferredItem<SolarPanelBlockItem> SOLAR_PANEL_T1 = ITEMS.register("solar_panel_tier1",
            () -> new SolarPanelBlockItem(ModBlocks.SOLAR_PANEL_T1.get(), GeneratorTier.T1, new Item.Properties()));
    public static final DeferredItem<SolarPanelBlockItem> SOLAR_PANEL_T2 = ITEMS.register("solar_panel_tier2",
            () -> new SolarPanelBlockItem(ModBlocks.SOLAR_PANEL_T2.get(), GeneratorTier.T2, new Item.Properties()));
    public static final DeferredItem<SolarPanelBlockItem> SOLAR_PANEL_T3 = ITEMS.register("solar_panel_tier3",
            () -> new SolarPanelBlockItem(ModBlocks.SOLAR_PANEL_T3.get(), GeneratorTier.T3, new Item.Properties()));
    public static final DeferredItem<SolarPanelBlockItem> SOLAR_PANEL_T4 = ITEMS.register("solar_panel_tier4",
            () -> new SolarPanelBlockItem(ModBlocks.SOLAR_PANEL_T4.get(), GeneratorTier.T4, new Item.Properties()));
    public static final DeferredItem<SolarPanelBlockItem> SOLAR_PANEL_T5 = ITEMS.register("solar_panel_tier5",
            () -> new SolarPanelBlockItem(ModBlocks.SOLAR_PANEL_T5.get(), GeneratorTier.T5, new Item.Properties()));

    public static final DeferredItem<EnergyStorageBlockItem> ENERGY_STORAGE = ITEMS.register("energy_storage",
            () -> new EnergyStorageBlockItem(ModBlocks.ENERGY_STORAGE.get(), EnergyStorageTier.T1, new Item.Properties()));
    public static final DeferredItem<EnergyStorageBlockItem> ENERGY_STORAGE_T2 = ITEMS.register("energy_storage_tier2",
            () -> new EnergyStorageBlockItem(ModBlocks.ENERGY_STORAGE_T2.get(), EnergyStorageTier.T2, new Item.Properties()));
    public static final DeferredItem<EnergyStorageBlockItem> ENERGY_STORAGE_T3 = ITEMS.register("energy_storage_tier3",
            () -> new EnergyStorageBlockItem(ModBlocks.ENERGY_STORAGE_T3.get(), EnergyStorageTier.T3, new Item.Properties()));
    public static final DeferredItem<EnergyStorageBlockItem> ENERGY_STORAGE_T4 = ITEMS.register("energy_storage_tier4",
            () -> new EnergyStorageBlockItem(ModBlocks.ENERGY_STORAGE_T4.get(), EnergyStorageTier.T4, new Item.Properties()));
    public static final DeferredItem<EnergyStorageBlockItem> ENERGY_STORAGE_T5 = ITEMS.register("energy_storage_tier5",
            () -> new EnergyStorageBlockItem(ModBlocks.ENERGY_STORAGE_T5.get(), EnergyStorageTier.T5, new Item.Properties()));

    public static final DeferredItem<TierUpgradeItem> TIER_UPGRADE_2 = ITEMS.register("tier_upgrade_2",
            () -> new TierUpgradeItem(2, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<TierUpgradeItem> TIER_UPGRADE_3 = ITEMS.register("tier_upgrade_3",
            () -> new TierUpgradeItem(3, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<TierUpgradeItem> TIER_UPGRADE_4 = ITEMS.register("tier_upgrade_4",
            () -> new TierUpgradeItem(4, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<TierUpgradeItem> TIER_UPGRADE_5 = ITEMS.register("tier_upgrade_5",
            () -> new TierUpgradeItem(5, new Item.Properties().stacksTo(64)));

    public static final DeferredItem<UpgradeItem> CAPACITY_UPGRADE = ITEMS.register("capacity_upgrade",
            () -> new UpgradeItem(UpgradeType.CAPACITY, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<UpgradeItem> EFFICIENCY_UPGRADE = ITEMS.register("efficiency_upgrade",
            () -> new UpgradeItem(UpgradeType.EFFICIENCY, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<UpgradeItem> IO_UPGRADE = ITEMS.register("io_upgrade",
            () -> new UpgradeItem(UpgradeType.IO, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<UpgradeItem> SPEED_UPGRADE = ITEMS.register("speed_upgrade",
            () -> new UpgradeItem(UpgradeType.SPEED, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<WrenchItem> WRENCH = ITEMS.register("wrench",
            () -> new WrenchItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<PipeBlockItem> PIPE_T1 = ITEMS.register("pipe_tier1",
            () -> new PipeBlockItem(ModBlocks.PIPE_T1.get(), PipeTier.T1, new Item.Properties()));
    public static final DeferredItem<PipeBlockItem> PIPE_T2 = ITEMS.register("pipe_tier2",
            () -> new PipeBlockItem(ModBlocks.PIPE_T2.get(), PipeTier.T2, new Item.Properties()));
    public static final DeferredItem<PipeBlockItem> PIPE_T3 = ITEMS.register("pipe_tier3",
            () -> new PipeBlockItem(ModBlocks.PIPE_T3.get(), PipeTier.T3, new Item.Properties()));
    public static final DeferredItem<PipeBlockItem> PIPE_T4 = ITEMS.register("pipe_tier4",
            () -> new PipeBlockItem(ModBlocks.PIPE_T4.get(), PipeTier.T4, new Item.Properties()));
    public static final DeferredItem<PipeBlockItem> PIPE_T5 = ITEMS.register("pipe_tier5",
            () -> new PipeBlockItem(ModBlocks.PIPE_T5.get(), PipeTier.T5, new Item.Properties()));
    public static final DeferredItem<FilterCardItem> FILTER_CARD = ITEMS.register("filter_card",
            () -> new FilterCardItem(new Item.Properties()));
    public static final DeferredItem<DistributionCardItem> DISTRIBUTION_CARD = ITEMS.register("distribution_card",
            () -> new DistributionCardItem(new Item.Properties()));

    private ModItems() {
    }
}