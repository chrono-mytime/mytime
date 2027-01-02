package com.mytime;

import com.mytime.menu.DistributionCardMenu;
import com.mytime.menu.EnergyStorageMenu;
import com.mytime.menu.FilterCardMenu;
import com.mytime.menu.PipeMenu;
import com.mytime.menu.GeneratorMenu;
import com.mytime.menu.SolarPanelMenu;
import com.mytime.menu.WindTurbineMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MyTimeMod.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<GeneratorMenu>> GENERATOR =
            MENUS.register("generator", () -> IMenuTypeExtension.create(GeneratorMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<WindTurbineMenu>> WIND_TURBINE =
            MENUS.register("wind_turbine", () -> IMenuTypeExtension.create(WindTurbineMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<SolarPanelMenu>> SOLAR_PANEL =
            MENUS.register("solar_panel", () -> IMenuTypeExtension.create(SolarPanelMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<EnergyStorageMenu>> ENERGY_STORAGE =
            MENUS.register("energy_storage", () -> IMenuTypeExtension.create(EnergyStorageMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<PipeMenu>> PIPE =
            MENUS.register("pipe", () -> IMenuTypeExtension.create(PipeMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<FilterCardMenu>> FILTER_CARD =
            MENUS.register("filter_card", () -> IMenuTypeExtension.create(FilterCardMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<DistributionCardMenu>> DISTRIBUTION_CARD =
            MENUS.register("distribution_card", () -> IMenuTypeExtension.create(DistributionCardMenu::new));

    private ModMenus() {
    }
}