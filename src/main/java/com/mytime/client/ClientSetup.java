package com.mytime.client;

import com.mytime.ModBlockEntities;
import com.mytime.ModMenus;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class ClientSetup {
    private ClientSetup() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(ClientSetup::registerScreens);
        modEventBus.addListener(ClientSetup::registerRenderers);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.GENERATOR.get(), GeneratorScreen::new);
        event.register(ModMenus.WIND_TURBINE.get(), WindTurbineScreen::new);
        event.register(ModMenus.SOLAR_PANEL.get(), SolarPanelScreen::new);
        event.register(ModMenus.ENERGY_STORAGE.get(), EnergyStorageScreen::new);
        event.register(ModMenus.PIPE.get(), PipeScreen::new);
        event.register(ModMenus.FILTER_CARD.get(), FilterCardScreen::new);
        event.register(ModMenus.DISTRIBUTION_CARD.get(), DistributionCardScreen::new);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.WIND_TURBINE.get(), WindTurbineRenderer::new);
    }
}