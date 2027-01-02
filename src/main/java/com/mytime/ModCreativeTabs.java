package com.mytime;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MyTimeMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.mytime.main"))
            .icon(() -> new ItemStack(ModItems.GENERATOR_T1.get()))
            .displayItems((parameters, output) -> {
                output.accept(ModItems.GENERATOR_T1.get());
                output.accept(ModItems.GENERATOR_T2.get());
                output.accept(ModItems.GENERATOR_T3.get());
                output.accept(ModItems.GENERATOR_T4.get());
                output.accept(ModItems.GENERATOR_T5.get());
                output.accept(ModItems.WIND_TURBINE_T1.get());
                output.accept(ModItems.WIND_TURBINE_T2.get());
                output.accept(ModItems.WIND_TURBINE_T3.get());
                output.accept(ModItems.WIND_TURBINE_T4.get());
                output.accept(ModItems.WIND_TURBINE_T5.get());
                output.accept(ModItems.SOLAR_PANEL_T1.get());
                output.accept(ModItems.SOLAR_PANEL_T2.get());
                output.accept(ModItems.SOLAR_PANEL_T3.get());
                output.accept(ModItems.SOLAR_PANEL_T4.get());
                output.accept(ModItems.SOLAR_PANEL_T5.get());
                output.accept(ModItems.ENERGY_STORAGE.get());
                output.accept(ModItems.ENERGY_STORAGE_T2.get());
                output.accept(ModItems.ENERGY_STORAGE_T3.get());
                output.accept(ModItems.ENERGY_STORAGE_T4.get());
                output.accept(ModItems.ENERGY_STORAGE_T5.get());
                output.accept(ModItems.TIER_UPGRADE_2.get());
                output.accept(ModItems.TIER_UPGRADE_3.get());
                output.accept(ModItems.TIER_UPGRADE_4.get());
                output.accept(ModItems.TIER_UPGRADE_5.get());
                output.accept(ModItems.CAPACITY_UPGRADE.get());
                output.accept(ModItems.EFFICIENCY_UPGRADE.get());
                output.accept(ModItems.IO_UPGRADE.get());
                output.accept(ModItems.SPEED_UPGRADE.get());
                output.accept(ModItems.WRENCH.get());
                output.accept(ModItems.PIPE_T1.get());
                output.accept(ModItems.PIPE_T2.get());
                output.accept(ModItems.PIPE_T3.get());
                output.accept(ModItems.PIPE_T4.get());
                output.accept(ModItems.PIPE_T5.get());
                output.accept(ModItems.FILTER_CARD.get());
                output.accept(ModItems.DISTRIBUTION_CARD.get());
            })
            .build());

    private ModCreativeTabs() {
    }
}